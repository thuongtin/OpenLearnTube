# G4: trạng thái hàng khi gói bị từ chối mở

Phép thử trên AOSP API 36 arm64, 320×640 dp, chế độ máy bay. Dùng gói audio mẫu cục bộ và kiểm SHA-256 của cả APK ứng dụng lẫn APK instrumentation đã cài. Không dùng YouTube, Pad hay dữ liệu người dùng.

1. Hiện nút của gói hợp lệ và giữ lại action từ cây semantics. Ghi đè file audio fixture bằng ba byte hỏng; gọi action đã thấy trên UI.
2. Bản cũ báo lỗi nguồn/gói và không phát, nhưng chính nút vừa bấm vẫn bật. Assertion thất bại: `Rejected open did not invalidate the visible ready action: enabled=1`.
3. Bản sửa báo lỗi, làm mới kết quả kiểm của đúng gói rồi vô hiệu nút ngay trên hàng đang nhìn, không cần cuộn. Đối chứng: nút vẫn tắt khi cuộn ra/vào; trả lại file gốc rồi mở được, Media3 chọn track audio và phát từ file. Gói không đổi vẫn giữ kết quả kiểm khi cuộn.
4. Phép `PackViewportUiTest` bật bằng `-e g4Viewport 1` trên AVD riêng. Đây không phải lỗi kẹt “Đang kiểm tra” của job process-loss và không thay phép tải qua UI trên Pad.
