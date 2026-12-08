# Gate G1, G4, G5 trên Xiaomi Pad Mini: Field QA `1feabfe` và `e2b8f35`

Hai phiên ngày 08/12/2026 trên Xiaomi Pad Mini (`25079RPDCG`, `turner`, Android 16/API 36, user 0). App là bản Field QA `org.openlearntube.android.fieldqa`, cài đè bằng `install -r` sau khi kiểm chữ ký, không gỡ, không xóa dữ liệu; số dòng DB trước và sau khi cài giống nhau. Bản chính `org.openlearntube.android` trên Pad không bị chạm (SHA-256 `368e3264…` và `lastUpdateTime` không đổi).

| Phiên | Giờ | APK Field QA | Nội dung |
|---|---|---|---|
| A | 10:39 đến 12:10 | [`1feabfe`](candidate-1feabfe.md), `9f8b099f779bed45ca439518044b99b6c7b5013c3c6b396f627a6d77301ea607` | G1 phát khi khóa, G4 offline, G5 audio focus và network trace |
| B | 12:36 đến 12:49 | `e2b8f35`, `81f3a14b25738f429279f925ae7114cb6064deb6a2f22bc7f6812007e937a175` | G1 ba ID, G5 cỡ chữ 200% và xoay, G4.5 lại sau bản sửa |

**Cách điều khiển:** app chạy trên màn hình ảo riêng có focus riêng (Mika, helper dưới shell UID 2000). Không dùng `adb shell input` lên màn hình chính, không đánh thức hay chiếm màn hình chính, task màn hình chính giữ nguyên suốt phiên. Phần lớn phiên A Pad bị khóa (`showing=true secure=true`); không nhập PIN, không đổi cấu hình khóa. Âm thanh xác nhận qua `AudioPlaybackConfiguration` và log player, **không nghe bằng tai**.

**Khôi phục:** cả hai phiên so baseline đầu và cuối bằng `diff`: trợ năng, cỡ chữ, xoay, mạng, âm lượng, màn hình ảo và thư mục tạm đều khớp. Dữ liệu thử xóa qua UI của Field QA. Còn lại cache phụ đề của các bài đã mở (CaptionTrack, Cue), vì UI không có lệnh xóa riêng và không sửa DB bằng tay.

## G1: phát YouTube

| Tiêu chí | Kết quả | Phiên |
|---|---|---|
| Phát khi khóa trên 60 phút | **Đạt**: "CS50x - Lecture 0 - Scratch", 3638,6 giây (60,64 phút) khi khóa, panel OFF, keyguard secure; 379 mẫu khoảng mỗi 10 giây | A |
| Pause/play từ điều khiển hệ thống khi khóa | **Đạt**: `media_session dispatch pause` rồi `play`, PAUSED giữ 10 giây rồi PLAYING, vị trí tăng tiếp | A |
| Xoay khi đang phát | **Đạt**: xoay màn hình ảo, một mẫu BUFFERING ngắn rồi PLAYING | A |
| Đóng, mở lại, sai số vị trí | **Đạt**: pause ở 3751898 ms, Room lưu 3751907 ms, phát tiếp từ 3751914 ms (+16 ms) | A |
| Crash/ANR | **Đạt**: 0 FATAL, 0 ANR trong logcat theo UID (7542 dòng ở phiên A) | A, B |
| Ba ID của `SourceLiveTest`, NewPipeExtractor v0.27.1 | **Đạt**: `jNQXAC9IVRw` PLAYING sau khoảng 3,7 giây, có hình; `eIho2S0ZahI` PLAYING sau khoảng 3,6 giây; `UF8uR6Z6KLc` đệm khoảng 72 giây rồi phát liên tục. Lời nạp 1,2 giây cho cả ba. Không có exception nguồn | B |

ID `UF8uR6Z6KLc` khởi động chậm: decoder Opus không nhận dữ liệu 68,8 giây, video cũng đứng 69 giây, rồi cả hai chạy bình thường. Log theo UID không có `PlaybackException`, `ExtractionException`, `HttpDataSource` hay `IOException`; nguyên nhân (mạng, CDN hay luồng) không xác định được. Chỉ thấy một lần.

## G4: gói offline (phiên A)

| Tiêu chí | Kết quả |
|---|---|
| Tải gói âm thanh và gói video có tiếng ("Me at the zoo") | **Đạt**: `audio` 252182 byte `8e18a126…e4f9`, `video` 433081 byte `4dbe3191…e9aa`, cả hai "Sẵn sàng học offline" |
| Hủy tải | **Đạt**: "Đã hủy tải.", không còn tệp `.part` |
| Chặn mạng theo UID, buộc đóng rồi mở lại | **Đạt**: chặn bằng `set-package-networking-enabled false` và chain3; netstats UID từ 11:56:19 tới 12:07:49 đổi **0 byte**, cửa sổ này bao mọi bước offline bên dưới. Tìm kiếm trong app báo mất kết nối, TCP từ shell vẫn chạy (đối chứng) |
| Phát, tra, lưu, ôn, tua và lặp khi offline | **Đạt**: tra "trunks", mở rộng "long trunks", lưu thẻ; gói video có hình; ôn và chấm "Nhớ"; lặp câu về 7974 ms, 3 vòng trong 12 giây |
| Gói hỏng hoặc thiếu file | **Đạt** về chức năng: nhãn "Gói hỏng hoặc thiếu file", "Học gói" mờ, chạm không làm gì. Có lỗi accessibility, xem G4.5 |
| Hết dung lượng | **Chưa đo**: máy còn khoảng 148 GB trống; lấp đầy bộ nhớ máy cá nhân không an toàn |
| Xóa gói giữ thẻ | **Đạt**: thư mục gói bị xóa, thẻ còn, "Nghe nguồn" mở gói video còn lại ở đúng câu 0:07 |

Sau khi bỏ chặn, mạng của app trở lại (tìm kiếm có kết quả, rx tăng 74504 byte) và firewall khớp baseline.

## G4.5: gói hỏng

- **Phiên A (`1feabfe`):** node "Học gói" bị làm mờ vẫn báo `enabled=true` qua accessibility. Lỗi này được sửa ở [PR #163](https://github.com/thuongtin/OpenLearnTube/pull/163) (`e2b8f35`).
- **Phiên B (`e2b8f35`):** làm hỏng gói bằng cách chuyển tệp `audio` đi. Vùng nút "Học gói" và chữ "Học gói" đều báo `enabled=false`; chạm không mở bài; "Xóa gói" vẫn `enabled=true`. Trả tệp về (hash khớp) thì cả bốn node lại `enabled=true`. Một node `android.widget.Button` lồng bên trong, không bấm được, vẫn báo `enabled=true`; [phiên TalkBack](g5-pad-talkback-e2b8f35.md) kiểm tiếp node này.

## G5: chất lượng Android và riêng tư

| Tiêu chí | Kết quả | Phiên |
|---|---|---|
| Mất audio focus tạm thời | **Đạt**: helper giữ focus 4 giây; app pause 1 ms sau khi nhận `-2`; khi helper trả focus, app nhận `1` sau 28 ms và AudioTrack chạy lại sau 32 ms | A |
| Mất audio focus vĩnh viễn | **Đạt**: app pause 5 ms sau khi nhận `-1`, không tự phát lại. Hệ thống báo mất focus trễ khoảng 2 giây do fade-out của Android | A |
| Network trace theo UID trong phiên chỉ dùng gói | **Đạt**: 0 byte; logcat theo UID (2127 dòng) không chứa câu, từ, nghĩa, URL hay ID video | A |
| Cỡ chữ 200% | **Đạt**: màn Học, chip từ và bảng tra xuống dòng đúng, không cắt chữ, thanh nút ở đáy không bị che | B |
| Xoay khi đang chọn từ và cụm | **Đạt**: `closest` và cụm `closest I've` giữ nguyên qua 0°, 90°, 0°; ảnh sau khi xoay về trùng SHA-256 với ảnh trước khi xoay | B |
| TalkBack | **Chưa đo ở phiên A**: bật TalkBack qua `settings` bị hệ thống gỡ ngay khi máy khóa. Đo ở [phiên riêng](g5-pad-talkback-e2b8f35.md) | A |

Cỡ chữ đã trả về giá trị cũ `1` sau phép đo (hệ thống từng ghi lại thành `1.0`, đã đặt lại đúng chuỗi baseline).

## Launcher icon (phiên B)

APK có nhãn `OpenLearnTube Field QA` và adaptive icon gồm background, foreground và monochrome; launcher resolve đúng activity. Chưa nhìn icon trên launcher vì phải mở ngăn ứng dụng trên màn hình chính. Themed icon chưa kiểm vì phải đổi cài đặt giao diện.

## Chưa đo

- Nghe bằng tai: chỉ có bằng chứng từ hệ thống âm thanh.
- G2 trên Pad: p95 tra từ lúc nhấc ngón tới frame nghĩa và sai lệch âm thanh tua/lặp.
- G4 hết dung lượng trên Pad.
- Themed icon và nhìn icon trên launcher.
