# G4: tiến trình dừng đột ngột giữa lượt tải

**Đạt trên AVD API 36 ARM64 với HTTPS loopback của dự án.** Đây là kiểm bổ sung cho ca [ngắt kết nối và hủy tải](g4-partial-transfer.md), không thay phép tải hai gói qua UI trên Pad.

Bản app debug từ cây mã PR #27 tại `202e9f9`; điều chỉnh chỉ ở instrumentation, runner và trust localhost của APK thử. Máy ảo dùng dữ liệu bài mẫu riêng, không dùng dữ liệu học thật hay APK đang cài trên Pad. Không đổi mã sản phẩm.

1. Dùng UI tạo một gói video có tiếng và thẻ `ticket` có lịch ôn. Chụp SHA-256 của bản ghi thẻ, lịch, gói và nội dung các file liên quan.
2. Bấm **Tải chỉ âm thanh**. Nguồn trả HTTP 200 và giữ phần thân ở **8.192/42.554 byte**. UI hiện tiến độ 8 KiB; chưa có gói audio trong Room. ADB kiểm PID và kích thước trước khi dừng đúng app trên AVD. Sau `am force-stop`, PID đã biến mất, instrumentation báo `Process crashed.` vì bị dừng có chủ đích, còn file tạm vẫn **8.192 byte**. Điều này tách ca này khỏi hủy tải có dọn ngay.
3. Mở tiến trình mới: tự dọn staging, UI chỉ có gói video; SHA-256 của thẻ, lịch và gói cũ trùng trước khi dừng. Bấm tải lại bằng tay: một GET, đủ **42.554 byte**, SHA-256 trùng nguồn; có hai gói hợp lệ.
4. Bật chế độ máy bay và mở thêm một tiến trình mới: hệ thống không có mạng hoạt động; gói audio cục bộ có track tiếng được chọn, có cả EN/VI, playhead tiến ít nhất 200 ms và tra được từ. Dữ liệu ban đầu vẫn khớp SHA-256.

Hai pha phục hồi và học offline đều đạt JUnit 1/1. Đối chứng dùng ca cũ với ngắt TLS, nút hủy và mở offline; không có thay đổi đối với đường chạy thường. Không suy kết quả này thành nghiệm thu loa, YouTube live, phiên khóa màn hình hay dữ liệu người học.
