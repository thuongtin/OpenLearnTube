# TED trực tiếp trên APK alpha ab76cb3

Ngày 07/12/2026 (+07), hai AVD AOSP API 36 arm64 riêng, không có GMS. APK app [từ CI](https://github.com/thuongtin/OpenLearnTube/actions/runs/47760802464/artifacts/16033658868), SHA-256 `d446a7f5e902fe62221bb450d1ea67ade97e058aaa904a98a59c48139053a465`, khớp cả trước và sau cài ở mỗi AVD. Mỗi phiên dùng kho dữ liệu trống, mạng thường, một Android Share cho TED `eIho2S0ZahI`, không đổi ID, không dùng cache lời hoặc gói cục bộ.

| Phiên | Bằng chứng và điểm dừng |
|---|---|
| Lượt đầu, công cụ `uiautomator dump` | MediaSession đang phát, mốc tăng từ 2.943 đến 6.030 ms; codec của tiến trình app mở AVC và Opus, có AudioTrack. Sau khi pause, công cụ đọc UI không trả node tại bước bật Học. Không bấm bật Học và không gọi lại nguồn trong phiên. |
| Lượt riêng sau đối chứng ngoại tuyến, đọc cây accessibility bằng Android UiAutomation | Ngay trên APK đó, mốc phát tăng từ 2.945 đến 6.039 ms; tiến trình app mở AVC/Opus và có AudioTrack. Một lần bật Học lấy **229 cue EN và 247 cue VI**; Room có cue EN đã chọn trước 13.960–16.046 ms. Công cụ không định vị được duy nhất hàng transcript tương ứng để bấm; dừng trước khi nghe một lần, tra/lưu, ôn hoặc về lại câu. |

Công cụ UiAutomation là APK kiểm thử riêng, không thay APK alpha. Đối chứng ở AVD thứ ba, chế độ máy bay, trên bài mẫu cục bộ: công cụ đọc nút **Bật chế độ Học** (13 node, 21 ms) và sau thao tác đọc **Tắt chế độ Học** (32 node, 39 ms). Công cụ stock cũng đọc được nút ở bài mẫu này; kết quả không chứng minh mọi lần đọc cây UI đều lỗi hay hai thời gian đọc là độ trễ G2. Cả ba AVD đã dọn.

**Phạm vi:** APK alpha phát được video live và lấy được lời EN/VI trong ca TED. Hai runner live thoát 1 do thao tác kiểm UI không đi hết; không ghi đủ vòng học trên APK này. [Bằng chứng vòng học ở snapshot trước](rc78-exact-live-ted.md) vẫn tách riêng. Các log không xác nhận loa phát tiếng hoặc số frame trình chiếu. Không thay phiên dài, khóa, xoay hoặc đo trên Pad; không có nghiên cứu với người học.
