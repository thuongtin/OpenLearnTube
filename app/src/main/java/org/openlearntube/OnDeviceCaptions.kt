package org.openlearntube

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.openlearntube.ui.AppIcons
import org.openlearntube.ui.Dimens
import java.io.File

/** Why a model download did not start or did not finish. */
internal enum class ModelProblem { OFFLINE, METERED, SPACE, FAILED }

/**
 * A download held to one network: [fetch] opens its connections there (null: the store's own
 * fetch), and [release] lets the network go once the download ends.
 */
internal class NetworkHold(val fetch:RangeFetch?,val release:()->Unit)

/**
 * Opt-in English captions made on the device. Nothing is downloaded until the learner asks, the
 * model comes only over an unmetered network unless they allow mobile data for that one download,
 * and after that every caption is made offline: no audio leaves the device.
 */
internal class OnDeviceCaptions(
    app:Application,
    private val scope:CoroutineScope,
    val store:ModelStore=store(app),
    val runner:CrispAsr=CrispAsr(File(app.applicationInfo.nativeLibraryDir)),
    private val network:()->NetworkKind={ networkKind(app) },
    /** Holds a download to the current unmetered network; the callback hears that it went away or became metered. */
    private val hold:(leave:(NetworkKind)->Unit)->NetworkHold?={ holdUnmetered(app,it) },
    private val totalRam:()->Long={ totalRam(app) },
) {
    private val prefs=app.getSharedPreferences("olt-asr",Context.MODE_PRIVATE)
    /** This build carries a runner for the device's CPU. */
    val supported get()=runner.available
    var enabled by mutableStateOf(prefs.getBoolean(ENABLED,false)); private set
    var installed by mutableStateOf<AsrModel?>(null); private set
    var diskBytes by mutableLongStateOf(0L); private set
    /** Bytes of an unfinished download, so the page can offer to continue it. */
    var resumable by mutableLongStateOf(0L); private set
    var transfer by mutableStateOf<Transfer?>(null); private set
    var problem by mutableStateOf<ModelProblem?>(null); private set
    /** True once the files on disk have been read, so the page does not flash "not downloaded". */
    var loaded by mutableStateOf(false); private set
    /** The running download, or the deletion: only one at a time. */
    private var job:Job?=null
    private var deletion:Job?=null

    /** The model this device downloads: the installed one, else the one its memory suits. */
    val model get()=installed ?: AsrModel.forDevice(totalRam())
    /** On, with a verified model and a runner: the only state in which captions can be made. */
    val ready get()=enabled && supported && installed!=null

    init { refresh() }

    fun refresh() { scope.launch { reload() } }

    private suspend fun reload() {
        val (model,bytes)=withContext(Dispatchers.IO) { store.installed() to store.bytesOnDisk() }
        installed=model
        diskBytes=bytes
        resumable=if(model==null) withContext(Dispatchers.IO) { store.partial(this@OnDeviceCaptions.model) } else 0L
        loaded=true
    }

    fun turn(on:Boolean) {
        enabled=on
        prefs.edit { putBoolean(ENABLED,on) }
    }

    /**
     * Starts or continues the download; mobile data only when [allowMetered] says so. Without that
     * consent the whole transfer stays on the unmetered network that passed the check, and stops,
     * keeping what it has, if that network goes away or becomes metered.
     */
    fun download(allowMetered:Boolean=false) {
        // A running deletion counts too: the download waits until the files are gone and re-read.
        if(job?.isActive==true) return
        when(network()) {
            NetworkKind.NONE -> { problem=ModelProblem.OFFLINE;return }
            NetworkKind.METERED -> if(!allowMetered) { problem=ModelProblem.METERED;return }
            NetworkKind.UNMETERED -> {}
        }
        var running:Job?=null
        var left:NetworkKind?=null
        val held=if(allowMetered) null else hold { kind ->
            scope.launch { if(left==null && running?.isActive==true) { left=kind;running?.cancel() } }
        }
        if(!allowMetered && held==null) { problem=network().problem();return }
        val model=model
        problem=null
        transfer=Transfer(resumable,model.bytes)
        running=scope.launch {
            try {
                store.download(model,held?.fetch) { bytes -> transfer=Transfer(bytes,model.bytes,finalizing=bytes>=model.bytes) }
            } catch(e:CancellationException) {
                throw e
            } catch(e:ModelFailure) {
                problem=if(e.noSpace) ModelProblem.SPACE else ModelProblem.FAILED
            } catch(e:Exception) {
                problem=ModelProblem.FAILED
            } finally {
                // All of it non-cancellable: a cancelled download still has to settle its state, and
                // a plain withContext would throw on the way back once the job is cancelled.
                withContext(NonCancellable) {
                    // Letting the network go closes its idle TLS connections, which is network I/O;
                    // this scope runs on the main thread, where Android throws for it.
                    if(held!=null) withContext(Dispatchers.IO) { held.release() }
                    left?.let { problem=it.problem() }
                    transfer=null
                    refresh()
                }
            }
        }
        job=running
    }

    /** Stops the download, keeping its part file; a deletion always runs to the end. */
    fun cancel() { job?.takeIf { it!==deletion }?.cancel() }

    /** Removes the model and any unfinished download; no download starts until this is done. */
    fun delete() {
        val running=job
        val next=scope.launch {
            running?.cancelAndJoin()
            // A caption job reads the model file; it ends before the file goes.
            CaptionJobs.job?.cancelAndJoin()
            withContext(Dispatchers.IO) { store.delete() }
            problem=null
            reload()
        }
        job=next
        deletion=next
    }

    companion object {
        private const val ENABLED="enabled"
        /** Where the model lives: filesDir/models, which the backup rules exclude. */
        fun store(ctx:Context)=ModelStore(File(ctx.filesDir,"models"))
    }
}

internal enum class NetworkKind { NONE, METERED, UNMETERED;
    fun problem()=if(this==NONE) ModelProblem.OFFLINE else ModelProblem.METERED
}

private fun networkKind(ctx:Context):NetworkKind {
    val cm=ctx.getSystemService(ConnectivityManager::class.java)
    return when {
        cm.activeNetwork==null -> NetworkKind.NONE
        cm.isActiveNetworkMetered -> NetworkKind.METERED
        else -> NetworkKind.UNMETERED
    }
}

/**
 * Holds a download to the active network while it is unmetered: its connections and name lookups
 * go only there, and [leave] hears when that network is lost or turns metered. Null when the
 * active network is missing or metered.
 */
private fun holdUnmetered(ctx:Context,leave:(NetworkKind)->Unit):NetworkHold? {
    val cm=ctx.getSystemService(ConnectivityManager::class.java)
    val network=cm.activeNetwork ?: return null
    val caps=cm.getNetworkCapabilities(network) ?: return null
    if(!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)) return null
    val callback=object:ConnectivityManager.NetworkCallback() {
        override fun onLost(lost:Network) { if(lost==network) leave(NetworkKind.NONE) }
        override fun onCapabilitiesChanged(changed:Network,now:NetworkCapabilities) {
            if(changed==network && !now.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)) leave(NetworkKind.METERED)
        }
    }
    // The default request leaves out VPNs; the active network may be one.
    cm.registerNetworkCallback(NetworkRequest.Builder().removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN).build(),callback)
    val fetch=NetworkRangeFetch(network)
    return NetworkHold(fetch) {
        runCatching { cm.unregisterNetworkCallback(callback) }
        fetch.close()
    }
}

private fun totalRam(ctx:Context):Long {
    val info=ActivityManager.MemoryInfo()
    ctx.getSystemService(ActivityManager::class.java).getMemoryInfo(info)
    return info.totalMem
}

/** The settings page: turn the feature on, download or delete the model, and what to expect. */
@Composable internal fun CaptionSettings(c:OnDeviceCaptions) {
    var confirmDelete by remember { mutableStateOf(false) }
    PageColumn {
        SectionCard {
            SectionTitle("Phụ đề tiếng Anh trên máy")
            Text("Tạo phụ đề tiếng Anh cho video chưa có, và tô từng từ đang được đọc trong lời thoại. " +
                "Nhận dạng chạy ngay trên máy sau khi tải model một lần: âm thanh không gửi đi đâu, không cần tài khoản.",
                style=MaterialTheme.typography.bodyMedium)
            if(!c.supported) {
                InlineBanner("Bản cài này chưa hỗ trợ phụ đề trên máy cho bộ xử lý của thiết bị.",AppIcons.WarningAmber)
                return@SectionCard
            }
            Row(Modifier.fillMaxWidth().heightIn(min=Dimens.touch).clip(MaterialTheme.shapes.medium)
                .toggleable(c.enabled,role=Role.Switch,onValueChange=c::turn).padding(horizontal=4.dp).testTag("asr-enabled"),
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                Text("Bật phụ đề trên máy",Modifier.weight(1f),style=MaterialTheme.typography.bodyLarge)
                Switch(c.enabled,onCheckedChange=null)
            }
        }
        if(c.supported && c.loaded && (c.enabled || c.installed!=null || c.resumable>0 || c.transfer!=null)) ModelCard(c) { confirmDelete=true }
        SectionCard {
            SectionTitle("Cần biết")
            Text("Phụ đề tạo trên máy có thể nghe nhầm tên riêng hoặc từ hiếm và luôn được gắn nhãn \"Phụ đề tạo trên máy\". " +
                "Model luôn viết theo chính tả Mỹ, ví dụ color, center, program, kể cả khi người nói dùng giọng Anh.",
                style=MaterialTheme.typography.bodyMedium)
            Text("Model: Cohere Transcribe 2 Nano (Apache-2.0), chạy bằng CrispASR và ggml (MIT).",
                style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if(confirmDelete) ConfirmDialog("Xóa model?","Phụ đề đã tạo vẫn được giữ. Muốn tạo thêm thì tải lại model.","Xóa",true,
        onConfirm=c::delete,onDismiss={ confirmDelete=false },detail="Giải phóng ${byteSize(c.diskBytes)}.")
}

@Composable private fun ModelCard(c:OnDeviceCaptions,delete:()->Unit) {
    val scheme=MaterialTheme.colorScheme
    val model=c.model
    val label=if(model.file==AsrModel.Q4K.file) "Q4_K, bản nhỏ cho máy ít RAM" else "Q8_0"
    SectionCard(Modifier.testTag("asr-model")) {
        SectionTitle("Model nhận dạng")
        val installed=c.installed
        val transfer=c.transfer
        when {
            transfer!=null -> {
                Text(if(transfer.finalizing) "Đang kiểm tra tệp đã tải…"
                    else "Đang tải: ${byteSize(transfer.bytes)} / ${byteSize(model.bytes)}",style=MaterialTheme.typography.bodyMedium)
                val total=transfer.total?.takeIf { it>0 }
                if(total!=null && !transfer.finalizing) LinearProgressIndicator(progress={ (transfer.bytes.toFloat()/total).coerceIn(0f,1f) },Modifier.fillMaxWidth())
                else LinearProgressIndicator(Modifier.fillMaxWidth())
                if(!transfer.finalizing) StudyButton("Hủy tải",null,Emphasis.Text,onClick=c::cancel)
            }
            installed!=null -> {
                Text("Đã tải ($label). Dùng ${byteSize(c.diskBytes)} bộ nhớ máy.",style=MaterialTheme.typography.bodyMedium)
                StudyButton("Xóa model",AppIcons.DeleteOutline,Emphasis.Outlined,danger=true,onClick=delete)
            }
            else -> {
                Text("Cần tải ${byteSize(model.bytes,roundUp=true)} một lần ($label). Mặc định chỉ tải qua Wi-Fi hoặc mạng không tính phí.",
                    style=MaterialTheme.typography.bodyMedium)
                if(c.resumable>0) Text("Đã có ${byteSize(c.resumable)}; lần tải sau tiếp tục từ đó.",
                    style=MaterialTheme.typography.bodySmall,color=scheme.onSurfaceVariant)
                when(c.problem) {
                    ModelProblem.OFFLINE -> InlineBanner("Chưa có mạng. Kết nối Wi-Fi rồi thử lại.",AppIcons.WifiOff,error=true)
                    ModelProblem.METERED -> InlineBanner("Mạng hiện tại tính phí theo dung lượng. Chờ Wi-Fi, hoặc chọn tải bằng dữ liệu di động.",AppIcons.WarningAmber)
                    ModelProblem.SPACE -> InlineBanner("Máy không đủ chỗ trống cho model.",error=true)
                    ModelProblem.FAILED -> InlineBanner("Tải chưa xong hoặc tệp không khớp. Thử lại sẽ tiếp tục phần đã tải nếu còn dùng được.",error=true)
                    null -> {}
                }
                Actions {
                    StudyButton(if(c.resumable>0) "Tải tiếp" else "Tải model",AppIcons.Download,Emphasis.Filled) { c.download() }
                    if(c.problem==ModelProblem.METERED)
                        StudyButton("Tải bằng dữ liệu di động",null,Emphasis.Outlined) { c.download(allowMetered=true) }
                    if(c.resumable>0) StudyButton("Bỏ phần đã tải",AppIcons.DeleteOutline,Emphasis.Text,danger=true,onClick=c::delete)
                }
            }
        }
    }
}
