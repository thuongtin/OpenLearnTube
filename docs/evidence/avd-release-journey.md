# Tải và học sau khi mở lại: AVD API 36, 05/12/2026

Ứng dụng debug cài trên AVD mới, user 0, arm64/API 36, APK SHA-256 `93fc6b465d70e9a816f6bbe54b21133da9b49f0c57769fdde2ace3a076985885` (đối chiếu base.apk). Mã app từ main `06aaf9ff4c8da1def18b2170b33032d2391248b2`; không sửa mã sản phẩm. AVD không xuất loa; không đo máy thật. Không gọi YouTube, không dùng tài khoản, seed DB/file, tải trước hoặc sửa pack để pass.

| Pha | Thao tác và quan sát | Ranh giới |
|---|---|---|
| Mẫu cục bộ riêng | Hôm nay → Học thử bài mẫu cục bộ → Tải chỉ âm thanh → Tải video có tiếng. DB ban đầu 0 gói, sau có 2 gói đã kiểm. Mỗi gói có EN 3 + VI 3. RX/TX UID 0/0 byte. | UX có sẵn trong app, media và lời nguồn ở assets; không phải tải HTTPS. |
| Tải khi có mạng | Một pha riêng, DB bắt đầu rỗng. Instrumentation cấp metadata nguồn trỏ tới [bốn file dự án có quyền phân phối](https://github.com/thuongtin/OpenLearnTube/tree/90b14b2d4d58ad7d7b7c7fb4917075afe0062a8f/app/src/main/assets/sample); không cung cấp cue đã parse hoặc pack. Qua UI bấm **Nạp lời để tải bài**, rồi hai nút tải. Adapter thật lấy TTML qua HTTPS; kho tải thực kiểm và tạo 2 gói file riêng có 3 cue EN + 3 VI mỗi gói. | Fixture ở đầu vào nguồn, các thao tác lưu/tải đi qua UI thật. Không phải người dùng tìm và tải video trên YouTube. |
| Tắt mạng, tiến trình mới | Bật chế độ máy bay, force-stop riêng app; xác minh cờ bằng 1. Qua Thư viện mở lần lượt 2 nút Học gói. URI file cục bộ. Audio chỉ chọn audio; MP4 chọn audio và video. Chạm câu 3 s, có chữ EN/VI đúng và đang phát với vị trí tăng ≥200 ms trong cue cho cả hai. Chạm ticket, có nghĩa. Lưu ở gói video; Hôm nay → lật → Nhớ: 1 thẻ, 1 lượt. Quiz sai rồi đúng, lịch không đổi. | Không giả lập tiếng nghe được. Không gán một lượt chấm cho cả hai gói. |
| Mở lạnh khi có mạng | Bật lại mạng, đợi mạng validated, force-stop rồi khởi động riêng pha mới. Lặp mở hai gói, tua, tra/đóng và quiz với thẻ đã lưu. | Đếm ở lớp IP và UID; không phải giải mã TLS hoặc thu traffic các app khác. |
| Đối chứng privacy | Hai chain chỉ đếm RETURN ở mangle/OUTPUT IPv4 và IPv6, chọn UID ứng dụng trước khi vào chain. Bao từ trước instrument tới sau khi kết thúc pha. Tải HTTPS: **304 packet đi**, UID RX 555149/TX 15187 byte trong khoảng đo trong app. Lượt học offline khi máy có mạng: **0 packet đi**, RX/TX 0/0 byte. Trong pha máy bay: RX/TX 0/0. | Không khái quát sang mọi luồng/app/thiết bị hoặc traffic do UID hệ thống khác tạo. Không thu header, payload, tên miền hoặc packet app khác. |

Lượt kiểm bổ sung với ConnectivityManager của **chính app**: không có activeNetwork lúc vào/ra pha máy bay, mặc định validated lúc vào/ra pha có mạng. Đối chứng HTTPS 290 packet đi (UID RX 554242, TX 14627 byte); học trên file sau restart tiếp tục 0 packet, 0/0 byte. Các pha chỉ chứng minh cửa sổ quan sát nêu trên.

Phép âm riêng trên cùng AVD: bỏ đúng file audio của gói fixture sau lượt tải. Thư viện gắn “Gói hỏng hoặc thiếu file”, vô hiệu nút Học gói của audio; nút gói video vẫn bật. Qua UI xác nhận xóa gói hỏng, chỉ còn video; toàn bộ thẻ và lịch giữ nguyên, quiz vẫn hiện câu đáp án gốc.

## G2: thời gian từ chọn từ đến frame có nghĩa

30 từ **khác nhau**, cùng danh sách với StorageTest, sau khi từ điển sẵn sàng. Mỗi lần chuẩn bị một cue ngắn, cuộn để thấy nút rồi đo bằng đồng hồ monotonic từ trước semantic click (không gồm thời gian cuộn). Chờ đúng nút nghĩa hiển thị trong viewport; tiếp theo đợi frame commit của cửa sổ. Đây là cận trên trong harness UI, không phải thời điểm photon ra màn hình hoặc thời gian thuần truy vấn. Chọn p95 nearest-rank (29/30), không lấy trung bình các lượt:

| Điều kiện AVD | p95, ms | ≤300 ms |
|---|---:|---|
| Hai lượt ban đầu, chưa build đồng thời | 177,083 và 180,800 | Đạt ở hai lượt |
| Trong lượt có build/scan khác chạy trên host | **587,860** | **Không đạt**; hai mẫu lớn nhất 587,9 và 593,4 |
| Lượt độc lập sau khi build kết thúc | 159,715 | Đạt ở lượt này |
| Lượt có thêm kiểm trạng thái mạng từ app | 152,601 | Đạt ở lượt này |

Không bỏ lần không đạt. Sự trùng thời gian với build không chứng minh nguyên nhân. Chưa có 30 lần đo bảng nghĩa trên Pad; 0,146 ms tới Entry không phải p95 UI. Chưa đo âm thanh ở biên lặp/tua bằng tín hiệu ra; 200 ms playhead tiến ở trên không phải sai số acoustic.

## Chạy lại

Cài APK debug + androidTest từ README lên **AVD API 36 userdebug dùng một lần**, DB ban đầu trống. Bật adb root chỉ trên AVD riêng trước khi chạy. Script không cài, không xóa dữ liệu; xác minh tên, serial, qemu và UID; dọn chain đo, trả chế độ máy bay về ban đầu. Không chạy script trên Pad. Bài latency có assertion riêng nên có thể làm lệnh trả lỗi dù các pha tải/offline trước đó đã đạt.

```sh
OLT_DISPOSABLE_AVD=TEN_AVD_RIENG tools/release-journey-avd.sh emulator-PORT
```

Xem [harness UI](../../app/src/androidTest/java/org/openlearntube/ReleaseJourneyTest.kt). Dùng `journey=asset` với phương thức `downloadWithButtons` ở một AVD trống để thử riêng toàn bộ đường mẫu cục bộ. Không nhầm với test seed cũ trong SessionTest.

[30 mốc cho từng lượt, ms](lookup-avd-ms.csv), làm tròn 0,1 ms sau khi tính percentile trên mẫu chưa làm tròn.
