package org.openlearntube

import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/** One wording for source failures, so every page reports them the same way. */
internal object SourceFailure {
    private fun causes(e:Throwable)=generateSequence(e) { it.cause }

    /** No route to the source: a missing network, a timeout or a refused connection, not a denial. */
    fun network(e:Throwable)=e !is SourceDenied && causes(e).any {
        it is UnknownHostException || it is SocketTimeoutException || it is ConnectException || it is NoRouteToHostException
    }

    fun unavailable(e:Throwable)=e is ContentNotAvailableException

    /** The banner text for [e]; [unavailable] names what could not be shown, [other] covers the rest. */
    fun text(e:Throwable,unavailable:String="Video không khả dụng.",other:String="Lỗi nguồn hoặc gói bài. Các thẻ đã lưu vẫn còn.")=when {
        e is SourceDenied && e.httpStatus==429 -> "Nguồn đang giới hạn lượt truy cập (HTTP 429). Hãy quay lại sau."
        e is SourceDenied -> "Nguồn từ chối truy cập. Không yêu cầu đăng nhập."
        causes(e).any { it is UnknownHostException || it is SocketTimeoutException } -> "Không có kết nối hoặc mạng hết thời gian chờ."
        causes(e).any { it is ConnectException || it is NoRouteToHostException } ->
            "Không kết nối được tới nguồn. Kiểm tra đường truyền rồi thử lại."
        unavailable(e) -> unavailable
        else -> other
    }
}
