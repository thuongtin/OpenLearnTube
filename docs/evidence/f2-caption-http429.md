# F2/F5: HTTP 429 khi nạp lời để tải bài

Nguồn HTTPS khép kín trên AVD API 36 arm64 (chế độ máy bay) quảng bá EN/VI nhưng trả **HTTP 429** và `Retry-After: 120` khi nút **Nạp lời để tải bài** đọc EN. Phép thử dùng đường đọc phụ đề của ứng dụng và cùng bộ test trên hai Git tree, không dùng YouTube hay Pad.

| Trạng thái | Request loopback | Báo khi xem | Báo khi học | Tải gói khi chưa có lời |
|---|---:|---|---|---|
| Trước sửa (`5e0913c`) | 1 | Không | Không cụ thể | Không |
| Sau sửa (`f7feff9`) | 1 | Có | Có | Không |

Cả hai tree vẫn phát hình và tiếng sau khi nhận 429, theo track và playhead Media3. Ở bản sửa, UI báo riêng HTTP 429, không nhầm với bài không có lời EN; nút tải không hiện và vẫn đánh dấu được bài. Bốn pha `caption-states` đạt, gồm EN 404, track tự sinh/thiếu, mở lại bài đánh dấu và lỗi 429. Unit test cũng kiểm EN tiếp tục dùng được nếu chỉ VI bị 429, và phân biệt 403.

Không thay đổi chính sách dừng của nguồn, không gửi thêm request phụ đề, không thay video hoặc bỏ qua giới hạn. Kết quả kiểm UI và media trên AVD, không chứng minh phụ đề thật từ YouTube đã lấy được, không thay nghiệm thu Pad hay thử với người học.
