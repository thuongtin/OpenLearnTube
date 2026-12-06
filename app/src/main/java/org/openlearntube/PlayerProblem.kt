package org.openlearntube

import android.content.Context
import android.net.ConnectivityManager
import androidx.media3.common.PlaybackException
import androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/** Evidence from an already resolved MediaSource; a stream URL is not the video catalog entry. */
internal data class PlayerProblem(val message:String,val canRetry:Boolean=true,val canRefreshLink:Boolean=false)

internal fun playerProblem(ctx:Context,video:Video,error:PlaybackException):PlayerProblem {
    val causes=generateSequence<Throwable>(error){it.cause}.toList()
    val http=causes.filterIsInstance<InvalidResponseCodeException>().firstOrNull()?.responseCode
    val urls=listOfNotNull(video.video,video.audio)
    return when {
        urls.isNotEmpty() && urls.all{it.startsWith("file:") || it.startsWith("asset:")} ->
            PlayerProblem("Không đọc được media cục bộ. Kiểm tra lại tệp trong bài.")
        http==429 -> PlayerProblem("Nguồn media giới hạn lượt phát (HTTP 429). Hãy quay lại sau.",false)
        http==401 || http==403 -> PlayerProblem("Nguồn media từ chối truy cập (HTTP $http).",false)
        http==404 || http==410 -> PlayerProblem("Liên kết media không còn khả dụng (HTTP $http).",
            canRefreshLink=video.id!=Sample.id && (video.video ?: video.audio)?.startsWith("https://")==true)
        http!=null -> PlayerProblem("Nguồn media trả về lỗi HTTP $http.")
        error.errorCode==PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT || causes.any{it is SocketTimeoutException} ->
            PlayerProblem("Hết thời gian chờ phản hồi từ nguồn media.")
        error.errorCode==PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED || causes.any{it is UnknownHostException} ->
            if(ctx.getSystemService(ConnectivityManager::class.java).activeNetwork==null)
                PlayerProblem("Thiết bị không có kết nối mạng để phát media.")
            else PlayerProblem("Không kết nối được tới nguồn media. Kiểm tra đường truyền.")
        else -> PlayerProblem("Không phát được media này. Chưa xác định được nguyên nhân.")
    }
}
