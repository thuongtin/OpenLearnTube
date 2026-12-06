# F1: giới hạn và từ chối trước khi vào màn phát

Tách kết quả tìm hoặc mở nguồn khỏi lỗi media khi đã vào màn phát và khỏi lỗi chỉ ở phụ đề. Trước sửa, thông báo từ chối vẫn đưa nút **Thử lại** cho chính thao tác bị từ chối. Sau sửa, nguồn báo HTTP 429 thì app giải thích giới hạn và khuyên quay lại sau; 403 vẫn báo từ chối truy cập, không yêu cầu đăng nhập. Cả hai không gợi thử lại ngay. Lỗi mạng có thể khôi phục vẫn giữ nút thử lại chủ động. Người dùng vẫn có thể thực hiện một lượt tìm hoặc mở mới; không lập lịch retry.

| Đầu vào fixture | Thao tác và kết quả yêu cầu |
|---|---|
| Tìm kiếm trả `SourceDenied(429)` | Hiện giới hạn 429; không có nút thử lại; 1 lần gọi adapter. |
| Mở ID trả `SourceDenied(429)` | Hiện giới hạn 429; không có nút thử lại; 1 lần gọi adapter; không ghi hàng lịch sử. |
| Tìm kiếm trả `SourceDenied(403)` | Hiện từ chối, không gọi nhầm là giới hạn; không có nút thử lại; 1 lần gọi adapter. |
| Tìm kiếm lỗi DNS, sau đó fixture khả dụng | UI có nút thử lại; chỉ sau khi bấm mới có lần gọi thứ hai và kết quả hiện. |

**Bề mặt:** Android UI, AVD API 36 chế độ máy bay, dùng `App` và `Desk` của sản phẩm. Test chỉ thay hai callback của nguồn bằng fixture xác định, không tạo HTTP thật, không gọi YouTube và không đụng Pad. Không suy kết quả này thành phụ đề YouTube live, phát trên Pad hoặc thử với người học. [Lỗi tại media player](f1-player-errors.md) và [lỗi chỉ ở phụ đề](f2-caption-http429.md) là các phép riêng.

Với cùng bộ assertion, trạng thái trước sửa đạt 1/4 ca; ba ca bị từ chối đều còn nút **Thử lại**. Sau sửa đạt 4/4, giữ ca lỗi DNS làm đối chứng. Chạy ca `org.openlearntube.SourceDenialUiTest` trong bộ Android instrumentation. Bộ test dùng các nút Tìm hoặc mở và Thử lại của UI thật, đồng thời đối chiếu số lần gọi callback và hàng Room của nguồn bị từ chối.
