# F3/G5: nhận biết nghĩa đang chọn trong bảng tra

**Trước bản sửa:** AVD AOSP API 36, chế độ máy bay, bài mẫu cục bộ. Bản nền `6fcb7d3` mở đúng mục từ và thấy nghĩa mặc định nhưng nút không có trạng thái `Selected`. Cùng APK instrumentation với bản sửa: một ca thất bại ngay khi kiểm nút mặc định.

**Sau bản sửa:** nút của nghĩa đang dùng có viền rõ hơn và công bố trạng thái chọn trong semantics. Bốn ca instrumentation đạt trên AVD riêng: biết nghĩa mặc định, chỉ đánh dấu nghĩa mới khi chuyển, bỏ trạng thái chọn khi nhập nghĩa riêng. Đổi nghĩa vẫn đổi đúng nguồn và IPA, thao tác lưu giữ câu và mốc; các đối chứng quyền sở hữu truy vấn và dấu kết hợp cũng đạt. Bài kiểm xác định riêng nút, không nhầm với ô nhập có cùng nội dung. Không đổi dữ liệu từ điển, schema hoặc chấm ôn.

Đây là bằng chứng UI trên AVD qua Compose semantics, không khẳng định lời đọc của TalkBack trên Pad hoặc kết quả người học. Hai AVD của lần đối chứng cuối đã được dọn; không chạm Pad và không phát hành.
