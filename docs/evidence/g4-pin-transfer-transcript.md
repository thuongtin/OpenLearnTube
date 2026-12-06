# G4: vẫn hủy được khi cuộn sâu trong lời bài khác

Một lượt tải gói âm thanh đang ghi 8.192/42.554 byte có thể tiếp tục khi
chuyển sang Thư viện hoặc sang bài khác. Trước bản sửa, trang Xem đặt
nút Hủy trong danh sách lời. Cuộn tới đoạn 50 của bài thứ hai làm nút
biến mất dù lượt tải vẫn đang chờ. Bản sửa đặt một thanh duy nhất ngoài
vùng cuộn, dùng chung cho các trang và vẫn giữ đúng tên gói ban đầu.

## Đối chứng trên AVD AOSP API 36 arm64

Dùng cỡ chữ Android 200%, AVD 1.080 × 2.400 px, HTTPS loopback và dữ liệu
mẫu của dự án. Cùng test kiểm nút ở Thư viện, bài không có lời, rồi cuộn
tới đoạn 50 của bài thứ ba có 60 cue. Mã trước sửa không thấy Hủy, test
fail đúng assertion. Mã sửa `fc31b27` thấy nút mà không cuộn ngược và
chạm trực tiếp để hủy. Server xác nhận đóng kết nối, còn 0 staging và
bản đối chiếu thẻ/lịch/gói video cũ không đổi. Tải lại đủ 42.554 byte
đúng SHA; cả gói audio và video học được qua mở lạnh, không có mạng,
vẫn tra được nghĩa. Ba pha JUnit đều đạt.

Một lượt riêng trên cùng mã sản phẩm, không chèn cấu hình TLS, dùng
gói mẫu cục bộ trong chế độ máy bay. Pha hoàn tất hiển thị đúng thông
báo, không có nút Hủy, rồi gói chuyển sang sẵn sàng (JUnit 1/1).
Không dùng YouTube hay Pad; không thay nghiệm thu với người học.
