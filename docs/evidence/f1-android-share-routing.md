# F1: Android Share sở hữu trạng thái của liên kết đang mở

Trên bản `ec36925`, trước hết mở lời nhắc xác nhận nguồn trực tuyến cho một câu chưa có gói offline. Gửi Android ACTION_SEND text/plain thật tới Activity đang chạy, với liên kết cố định không phải YouTube. UI đã cập nhật lỗi liên kết nhưng vẫn để một lời nhắc "Mở nguồn trực tuyến?" của yêu cầu trước. Probe offline thất bại ở assertion lời nhắc phải biến mất, không bấm xác nhận hay gọi nguồn.

Bản sửa chuyển xử lý Share về cùng ViewModel với yêu cầu nguồn: bỏ prompt và kết quả cũ, kết thúc bảng tra theo đúng đường điều hướng, và khi liên kết không hợp lệ hủy request cũ cùng quyền ghi tiến độ/lỗi hoặc thử lại. Liên kết hợp lệ vẫn dùng đường `open` hiện có. Không đổi parser nguồn, không thử lại tự động, không ảnh hưởng phiên phát đang giữ.

AVD API 36 riêng, chế độ máy bay: **5/5 instrumentation** gồm lời nhắc cũ, đóng bảng tra để trở về đúng phiên phát, lỗi của request cũ hoàn tất muộn, cùng hai ca cạnh tranh request đã có. Không thay bằng chứng YouTube live hoặc Pad.

## Bảo toàn lịch sử trong lúc hủy mở bài

Review tìm thấy ranh giới hủy giữa hai lần ghi: lượt mở bị hủy lúc ghi phụ đề vẫn có thể lưu mốc câu 3.000 ms đè lên mốc cũ 6.700 ms, dù player vẫn ở bài khác. [Ca hồi quy](../../app/src/androidTest/java/org/openlearntube/OpenCheckpointOwnershipTest.kt) cố định điểm chờ ghi phụ đề và đối chiếu cả mốc, player, thông báo. Bản cũ và bản hoàn tác tái hiện; bản sửa đạt. Cache phụ đề ghi trước khi chấp nhận chuyển bài; phần đã chấp nhận cập nhật Room và chuyển nguồn dưới khóa checkpoint, chỉ request hiện hành được đổi trang. Không cần gọi YouTube để tái hiện.

[Snapshot b6a4192](release-snapshot-b6a4192.md) là đúng APK CI đã kiểm lại 6/6 trên AOSP.
