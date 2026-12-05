# G4: ngắt nguồn HTTPS sau khi đã ghi được media, hủy và thử lại

**Đạt trong phạm vi AVD và nguồn fixture.** Đây là ngắt một kết nối TLS thật ở phía phục vụ sau khi body đã đến file tạm, không phải ném IOException từ callback tiến độ. Chuỗi thử phát hiện và sửa một lỗi thông báo khi bấm Hủy; không phát hiện mất thẻ, thay nhầm gói cũ hoặc quảng cáo gói lỗi là sẵn sàng.

| Điều kiện trên AVD arm64/API 36 | Quan sát |
|---|---|
| Đối chứng bền vững | Qua UI tạo một gói video có tiếng và lưu một thẻ từ bài mẫu. Lấy digest thẻ, lịch ôn, row gói và từng file của gói video trước lỗi; không ghi nội dung vào log. |
| Nguồn cắt body | Nút **Tải chỉ âm thanh** gửi GET tới TLS origin loopback có Content-Length 42.554 byte. Origin gửi 8.192 byte và đợi: file staging có đúng 8.192 byte, UI hiện “Đang tải: 8 KiB”, chưa có row audio. Lúc này nguồn đóng socket, không gửi phần còn lại. UI báo “Tải bị gián đoạn hoặc hết chỗ. Chưa lưu gói.”, không còn .part hay thư mục mồ côi; Thư viện chỉ có gói video sẵn sàng. Không có GET tự thử lại. |
| Mở lạnh và hủy qua UI | Force-stop riêng app và chạy tiến trình mới. Digest đối chứng không đổi. Cũng tại URL/port ấy, nguồn gửi prefix rồi **giữ mở** socket. Bấm **Hủy tải** khi progress và file tạm đều có 8 KiB. Nguồn quan sát client ngắt; gói video và thẻ/lịch vẫn nguyên, không có row audio, file tạm được dọn. |
| Nguồn hồi phục | Nguồn trả đủ body. Người dùng bấm lại cùng nút tải; lần này có đúng một GET mới. File audio đã lưu khớp SHA-256 của toàn bộ media nguồn, Thư viện có hai gói. |
| Học sau restart offline | Bật chế độ máy bay **chỉ trên AVD**, force-stop, xác minh PID khác và app không có activeNetwork. Qua Thư viện mở đúng gói audio cục bộ, chọn cue: track audio được chọn, playhead tăng ≥200 ms trong cue, có EN/VI và tra được nghĩa. Digest thẻ, lịch và gói video cũ vẫn bằng ban đầu. Không cần chạy lại phiên một giờ. |

**Lỗi đã xác định:** ở main sau PR #3, nút Hủy đóng socket và dọn staging nhưng UI lại báo “Tải bị gián đoạn hoặc hết chỗ”. Phép kiểm thất bại với expected cancelled / actual interrupted; chốt quan sát sau lệnh 57 ms, 0 thư mục .part, phía nguồn thấy client đóng. Khi hủy coroutine đang chờ đọc body, OkHttp có thể ném IOException từ socket. Giờ nhánh bắt IOException trong thao tác HTTPS kiểm tra trạng thái cancellation của coroutine trước khi chuyển lỗi đi. Cùng phép kiểm sau sửa hiện “Đã hủy tải.” (56 ms ở lượt đối chiếu), còn khi chính nguồn cắt thì vẫn báo gián đoạn. Các số ms là thời điểm quan sát từ harness, không phải cam kết độ trễ UI.

**Phương pháp và giới hạn.** Runner kiểm thử gắn URL audio của fixture vào metadata bài mẫu; chọn gói, tải, hủy, thử lại, chọn gói để học đều qua UI thật. File m4a và lời EN/VI của dự án; media audio đi qua HTTPS, lời đã có từ asset, không nhận kết quả này là tải caption từ mạng. Server TLS là một thread của harness trên loopback của AVD, không có mock client/HTTP body và không ngắt mạng host. Client OkHttp của sản phẩm giữ kiểm hostname/certificate. Script tạo anchor ngắn hạn chỉ cho localhost trong debug manifest **của checkout tạm**, chuyển private key vào cache của AVD lab qua stdin rồi dọn. Không đổi trust store của máy; không đưa cert, key hay APK lab vào artifact CI. Không phải YouTube live, Pad, đo tiếng loa hoặc phép thử đầy đĩa. Ca thiếu chỗ vẫn là failure injection riêng ở tầng kho.

**Tái lập:** tạo Google APIs/API 36 AVD riêng, app chưa cài, chế độ máy bay tắt. Cần JDK 17, Android SDK 36, Python 3 và OpenSSL hỗ trợ -addext. Từ commit muốn thử, chạy:

```sh
OLT_DISPOSABLE_AVD=TEN_AVD_RIENG tools/partial-transfer-avd.sh emulator-PORT
```

Script dùng git archive HEAD, kiểm tên/serial/qemu, build riêng lab, chạy ba pha có assertion và khôi phục trạng thái máy bay. Nó không xóa dữ liệu app đã có. Hủy AVD lab sau khi dùng. APK debug chuẩn giao qua job build không có cấu hình trust fixture.
