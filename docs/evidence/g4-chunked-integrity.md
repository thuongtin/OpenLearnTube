# G4: HTTP kết thúc sạch nhưng tệp MP4 chưa đủ

Trên AVD API 36 arm64, máy chủ HTTPS loopback trả 200, không có Content-Length hoặc dung lượng từ nguồn, và kết thúc chunk theo đúng giao thức. Tệp MP4 mẫu có metadata ở đầu. Ca ngắn chỉ gửi 8.192/237.943 byte, cắt ngang box mdat sau metadata hình/tiếng.

- Baseline: bộ đọc nhận ra hai track và repository commit 8.192 byte làm gói video. Kiểm thử dừng ở assertion có gói bị commit.
- Ứng viên: đọc ranh giới các box cấp cao nhất nếu file bắt đầu bằng ftyp. Box có kích thước khai báo vượt EOF bị từ chối trước khi commit tên gói hoặc hàng Room. Mở lại một gói cũ cũng kiểm ranh giới trước khi đối chiếu hash. Phần dữ liệu trong box không bị đọc lại bởi phép kiểm này; WebM và các container khác vẫn đi qua kiểm cũ.
- Đối chứng: cùng URL trả đầy đủ 237.943 byte, SHA-256 khớp; mở gói thấy có phụ đề VI. Gói tải trước và thẻ giữ nguyên snapshot, chỉ có hai GET chủ động. Không còn staging từ ca bị từ chối.

Kiểm 3 ca JVM: box thường, box kích thước 64-bit hoặc tới EOF; header/payload thiếu; định dạng khác không áp bộ kiểm MP4. Cách xử lý size 0/1: [Apple, QuickTime File Format: Atoms](https://developer.apple.com/documentation/quicktime-file-format/atoms).

Tái lập bằng tools/partial-transfer-avd.sh với mode chunked trên AVD API 36 mới, xác nhận đúng tên bằng OLT_DISPOSABLE_AVD. CI có lane riêng. Ca tải chính chạy bằng repository thật và kiểm báo gói cũ qua UI; không phải ca bấm nút tải hai kiểu trên Pad, không gọi YouTube. Phép kiểm chỉ chứng minh ranh giới box có khai báo kích thước, không chứng minh từng frame giải mã được hoặc phát hiện thiếu byte đối với box không quảng bá kích thước.
