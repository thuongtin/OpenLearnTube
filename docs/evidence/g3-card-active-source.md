# Về câu nguồn từ sổ từ khi player đang giữ đúng video

Bề mặt: AVD API 36 ARM64, ứng dụng và Media3 thật, MP4 có track hình/tiếng từ HTTPS localhost hỗ trợ Range. Điểm gọi Extractor dùng fixture đếm và từ chối, nên không gọi YouTube. Thẻ được lưu với cue 3.200 ms. Không có gói offline cho nguồn này.

| Phép | Kết quả |
|---|---|
| Đối chứng | Đường xác nhận cũ gọi resolver một lần dù player đang giữ đúng nguồn; instrumentation fail. |
| Phiên khỏe | Hộp xác nhận cần thiết vẫn được yêu cầu. Sau xác nhận, 0 lượt resolve, về cue 3.200 ms, player tiếp tục phát. Đi đúng một GET ban đầu tới origin, không phát sinh GET trong ca đã buffer đủ. |
| Player kết thúc trong lúc lưu lượt mở | Với cùng fixture, ExoPlayer thực sự sang ENDED sau câu lệnh ghi Room. Baseline đổi timestamp lịch sử dù không mở thẻ. Sau sửa, thao tác bị từ chối, giao dịch rollback, giữ nguyên mốc lần mở trước và không nhảy sang Xem. |
| Đối chứng stream dừng | Xác nhận lại với player đã dừng gọi resolver một lần, không gửi thêm GET. Thẻ và lịch ôn vẫn còn. |

Phép này kiểm nhánh dùng lại phiên qua route xử lý của ViewModel, không phải kiểm nghe loa, hiệu năng mạng thật hay YouTube phụ đề. Media3 có thể cần tải thêm một range ở video khác. [Lượt phụ đề live af5b8ed](g1-live-captions-af5b8ed.md) vẫn báo HTTP 429.
