# G4: Nút hủy và thời điểm chốt gói ngoại tuyến

Một gói đang nhận hoặc kiểm file có thể hủy; app dọn file tạm và không ghi gói sẵn sàng. Khi app bắt đầu chốt file và bản ghi Room, màn hình chuyển sang “Đang hoàn tất gói đã tải…” và bỏ nút Hủy. Sự kiện Hủy đến muộn không đổi một kết quả đã lưu thành báo lỗi giả. Việc giữ file và bản ghi nhất quán không thay đổi.

[Ca hồi quy](../../app/src/androidTest/java/org/openlearntube/DownloadFinalizationUiTest.kt) dùng media nội bộ và một gói audio riêng. Trigger chỉ trong DB của AVD kéo dài lượt ghi Room; phép thử chờ thư mục đã đổi tên và transfer chưa kết thúc. Bản cũ còn nút Hủy, sau khi bấm báo “Đã hủy tải.” dù gói đầy đủ và mở được. Bản sửa có trạng thái hoàn tất ngay ở cùng mốc; kể cả khi gửi sự kiện Hủy muộn, gói mở được và thông báo đúng. Không dùng phép này thay nghiệm thu tải gói trên Pad.

Hồi quy trên AVD tách riêng, với TLS loopback: nguồn cắt giữa lúc nhận file, hủy khi còn nhận và thử lại đều đạt. Không cài hoặc tin cậy chứng chỉ ngoài bộ test riêng.

## Chốt gói bị gián đoạn do tiến trình dừng

Cùng mã sản phẩm ở e746e61, trên AOSP arm64 API 36 không có GMS, chế độ máy bay. Instrumentation riêng tạo một gói audio có sẵn, một thẻ và một lượt ôn, rồi tải lại qua UI từ fixture đóng gói. Trigger SQLite của test giữ lượt ghi Room trong khi thư mục mới đã đổi tên. Host chỉ dừng tiến trình của app trên AVD riêng sau mốc đó và xác minh cả thư mục cũ lẫn mới còn tồn tại trước lần mở lạnh.

Sau khi mở lại, chỉ còn hàng Room và thư mục của gói cũ. Audio và manifest khớp SHA-256, thẻ/lịch ôn revision 1 và một lượt ôn còn nguyên; “Học gói” phát file cục bộ, giữ lời EN/VI. 1/1 đạt. Đây là phép trước commit Room, không phải dừng sau commit, đo loa, gói YouTube hay kết quả trên Pad.
