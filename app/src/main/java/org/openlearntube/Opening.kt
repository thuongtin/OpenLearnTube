package org.openlearntube

/** Only report work actually entered. Local packs and retained streams skip YouTube. */
internal enum class Opening(val action:String) {
    LOCAL("kiểm tra bài đã tải"),
    SAMPLE("mở bài mẫu"),
    STREAM("lấy liên kết phát từ YouTube"),
    LESSON("đọc dữ liệu bài học trên máy"),
    PLAYER("chuẩn bị trình phát"),
    SAVE("lưu phụ đề trên máy"),
    POSITION("cập nhật vị trí xem"),
    PLAY("bắt đầu phát video");

    val progress get()="Đang $action…"
    val failure get()="Không thể $action."
}
