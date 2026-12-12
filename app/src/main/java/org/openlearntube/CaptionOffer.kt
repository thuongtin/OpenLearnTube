package org.openlearntube

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import org.openlearntube.ui.AppIcons

/** What the on-device model can do for a lesson: write its missing English captions, or time their words. */
internal enum class HeardOffer { CAPTIONS, TIMING }

internal fun heardOffer(v:Video,lines:List<Line>):HeardOffer? = when {
    v.pendingCaptions.isNotEmpty() -> null
    lines.isEmpty() -> HeardOffer.CAPTIONS
    v.en?.model==null && lines.none { it.words.isNotEmpty() } -> HeardOffer.TIMING
    else -> null
}

internal fun stageText(p:CaptionProgress)=when {
    p.cooling!=null -> ThermalGate.text(p.cooling)
    p.stage==CaptionProgress.Stage.AUDIO -> "Đang lấy âm thanh của video…"
    p.stage==CaptionProgress.Stage.DECODE -> "Đang chuẩn bị âm thanh…"
    p.stage==CaptionProgress.Stage.LISTEN -> "Model trên máy đang nghe…"
    else -> "Đang lưu…"
}

/**
 * The lesson's offer to make captions on this device, or the progress of the job doing it. It is
 * opt-in: until the learner turns the feature on and downloads the model, a lesson without
 * English captions only links to the settings page, and one with captions shows nothing.
 */
@Composable internal fun HeardCaptions(m:Desk,v:Video,lines:List<Line>) {
    val progress by CaptionJobs.progress.collectAsState()
    val p=progress
    val scheme=MaterialTheme.colorScheme
    if(p!=null && p.source==v.id) {
        Column(Modifier.fillMaxWidth().testTag("heard-progress"),verticalArrangement=Arrangement.spacedBy(6.dp)) {
            // The stage changes a few times per job; the bar itself is not announced.
            Text(stageText(p),Modifier.semantics { liveRegion=LiveRegionMode.Polite },style=MaterialTheme.typography.bodyMedium)
            LinearProgressIndicator(progress={ p.done },Modifier.fillMaxWidth())
            Actions { StudyButton("Hủy tạo phụ đề",null,Emphasis.Outlined) { m.stopHearing() } }
        }
        return
    }
    val offer=heardOffer(v,lines) ?: return
    if(!m.hearable(v) || !m.captions.supported) return
    if(!m.captions.ready) {
        if(offer==HeardOffer.CAPTIONS || m.captions.enabled) Action(
            if(m.captions.enabled) "Tải model phụ đề trên máy" else "Tạo lời EN bằng phụ đề trên máy",
        ) { m.openCaptions() }
        return
    }
    if(offer==HeardOffer.CAPTIONS && v.en==null && p==null) key(v.id) { GeminiOffer(m,v) }
    val ctx=LocalContext.current
    val start={ m.hearCaptions(); Unit }
    // The job shows its progress and a cancel action in a notification; ask once on Android 13+,
    // and start either way, since the job also runs without it.
    val ask=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { start() }
    val begin={
        if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(ctx,Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
            ask.launch(Manifest.permission.POST_NOTIFICATIONS)
        else start()
    }
    val busy=p!=null
    Column(Modifier.fillMaxWidth().testTag("heard-offer"),verticalArrangement=Arrangement.spacedBy(6.dp)) {
        Text(when {
            busy -> "Đang tạo phụ đề cho «${p?.title}». Mỗi lúc chỉ chạy một việc."
            offer==HeardOffer.CAPTIONS -> "Model trên máy có thể nghe video này và viết lời EN. Âm thanh không rời khỏi máy."
            else -> "Model trên máy có thể nghe video này để tô sáng từng từ khi phát. Âm thanh không rời khỏi máy."
        },style=MaterialTheme.typography.bodySmall,color=scheme.onSurfaceVariant)
        Actions {
            StudyButton(if(offer==HeardOffer.CAPTIONS) "Tạo phụ đề trên máy" else "Highlight từng từ",AppIcons.ClosedCaption,
                Emphasis.Tonal,enabled=!busy,onClick=begin)
        }
    }
}
