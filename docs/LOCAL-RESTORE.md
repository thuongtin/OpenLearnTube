# Nhập bản sao dữ liệu học cục bộ

Từ **Hôm nay → Khôi phục dữ liệu học**, chọn tài liệu cục bộ qua trình chọn tệp Android, sau đó xác nhận nhập. Không cấp quyền đọc cả bộ nhớ, không có endpoint hoặc component mới nhận dữ liệu từ app khác. Không bật Android Auto Backup. Sau khi mở lại app, dùng **Kiểm tra dữ liệu hiện tại** để so số hàng từng bảng và digest với biên bản chuyển đổi.

Trên máy riêng, dùng Python 3.10+ chạy `python3 tools/make-study-restore.py PRIVATE_SNAPSHOT NEW_DOCUMENT.bin`. Nguồn là bản sao thư mục app **đã dừng ghi**, gồm SQLite và WAL nếu có. Thực hiện trên volume riêng được mã hóa, không dùng cloud; tệp dẫn xuất **không được mã hóa**. Công cụ không kết nối thiết bị, không xuất dữ liệu ra stdout ngoài số lượng và digest, không ghi đè tệp. Chỉ cung cấp tài liệu tin cậy: SHA-256 phát hiện hỏng/khác dữ liệu, không xác thực tác giả.

Định dạng OLTR: magic ASCII OLTR, byte phiên bản 1 và schema 2, SHA-256 32 byte của payload. Payload big-endian chứa đúng 8 bảng theo thứ tự của converter. Mỗi bảng có số hàng int32, hàng sắp theo khóa chính. Theo thứ tự cột cố định: INTEGER là int64, REAL là float64 hữu hạn, TEXT là độ dài byte int32 + UTF-8. Giới hạn 4 MiB payload, tổng 20.000 hàng và mỗi chuỗi 64 KiB. Không nhận SQL, đường dẫn hoặc schema do tài liệu cung cấp. Không có bản ghi gói offline, tệp media hay prefs trong định dạng này.

Trong cùng transaction Room, importer kiểm **tất cả** bảng đích trống, chèn hàng, kiểm khóa/quan hệ, integrity và digest đọc lại từ DB. Tài liệu lỗi, gói không hỗ trợ, dữ liệu dư hoặc đích không trống đều không thay thế dữ liệu. Bản chuyển đổi cũng từ chối file lạ, prefs có dữ liệu hoặc gói media thay vì bỏ qua. Marker cài profile do Android/AndroidX tạo là metadata môi trường, không phải dữ liệu học. Đây không phải bản phục hồi bit-for-bit của SQLite, sandbox, quyền hệ thống hay chữ ký. Bản sao gốc cần được giữ riêng.

Cache từ điển chỉ được bỏ qua nếu cả đường dẫn phiên bản và SHA-256 khớp từ điển đóng gói có thể tái tạo. Việc phục hồi các hàng CaptionTrack/Cue không tạo gói offline: khi mở lại video trực tuyến, player vẫn lấy media/lời theo chính sách nguồn bình thường.
