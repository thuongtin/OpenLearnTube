# G2: chuẩn bị đủ 30 cue ngoại tuyến cho phép đo trên máy tham chiếu

**Chỉ đạt tiền kiểm đầu vào trên AVD API 36, chưa đo Pad.** Bản thử độc lập dùng package `org.openlearntube.android.fieldqa`, từ mã sản phẩm `107fd562`. Overlay chỉ đổi đóng gói và bốn asset bài mẫu; từ điển và mã tra cứu không đổi. APK local không công bố, không cập nhật bản QA cũ hoặc bản chính.

- 30 từ chốt trước, đều có mục trong từ điển gốc. Hai track tổng hợp có 30 cue × 4 giây, video H.264 và audio AAC dài 120 giây. Trong chế độ máy bay, test mở bài mẫu, kiểm thời điểm 30 cue, chạm từng nút từ và xác nhận hàng nghĩa mong đợi có hiển thị: **30/30**, JUnit **1/1**. AVD riêng đã dọn.
- Lượt tiền kiểm live khác trên đúng ứng viên QA `107fd562`: một Share tới video TED cố định, MediaSession tiến rồi dừng ở 6.190 ms. Khi bật Học, UI báo **Chưa tải được lời EN**. Không xác minh được mã HTTP, không gọi lại và không đổi ID trong lượt đó. Không xóa hay suy rộng kết quả lượt live trước.
- Bộ offline chỉ chuẩn bị đầu vào nhất quán để đo thời gian chọn từ đến frame có nghĩa trên máy tham chiếu. Chưa có bộ 30 thời gian, p95 vẫn chưa đo, ngưỡng giữ ≤300 ms. Âm thử liên tục của bộ này không dùng để chấm sai lệch biên cue; phép âm thanh thực, các mục Pad và nghiên cứu vẫn mở.
