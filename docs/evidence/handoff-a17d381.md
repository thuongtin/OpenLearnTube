# Bàn giao alpha OpenLearnTube: a17d381

[PR #136](https://github.com/thuongtin/OpenLearnTube/pull/136) · [CI](https://github.com/thuongtin/OpenLearnTube/actions/runs/47753731676) · [APK debug](https://github.com/thuongtin/OpenLearnTube/actions/runs/47753731676/artifacts/16031721814) · [APK instrumentation](https://github.com/thuongtin/OpenLearnTube/actions/runs/47753731676/artifacts/16031666330).

Clone hoặc checkout đúng `a17d381150b617d741efca8955705bd77ee323b7` để build. Cây Git `473ba5b2da77d9a55472b3c4210556b9a82b8030` khớp HEAD PR `54c91cba399190b28e93563bf004eccf28b00678` và checkout CI `3e0cd76531a65d0473a82d537cf0be700b3d1d5a`. CI đạt 14/14 ngay lượt đầu, Devin Review xanh, không còn thread mở khi merge.

| APK | SHA-256 sau giải nén, không phải hash ZIP |
|---|---|
| Debug CI | `5c8d0da4229fb4f170cef852f5fcbca3caf782ee3cd1fcea43d8d69144ba2386` |
| Instrumentation CI | `fc3e4b2aff9f45d7d14581c5da607bbe74fd12790bb4dec0ef25b8ff5d446b12` |
| F-Droid unsigned build cục bộ | `0889b3f4ebebd829595462e583fcfa1c2a97189bdc5de302e9abfd675ada3e76` |

Cặp APK CI cùng run và cùng chữ ký debug; không trộn APK test build ở máy khác. Chỉ dùng AVD riêng hoặc thiết bị thử đã được đồng ý. Không dùng bản debug cập nhật app chính trên Pad.

## Kiểm chứng trên snapshot

- Build README từ checkout sạch với JDK 17, SDK 36, kho dependency sẵn có, Gradle offline tắt build cache: 76/76 tác vụ đã chạy, 36 unit test đạt, một ca live opt-in bỏ qua. Không cam kết APK build ở hai môi trường giống byte.
- Sau khi cài và kiểm hash đúng hai APK CI, `ShareRouteUiTest` đạt 5/5 trên AVD API 36 không có mạng. Link trong ngoặc và trong dấu nháy mở đúng gói audio cục bộ; kiểm cả chia sẻ có URL khác đứng trước và các ca URL không hợp lệ.
- Trên AVD AOSP API 36 không GMS, đúng APK debug CI và không có gói cục bộ, đã gửi đúng một Android Share có URL bài viết trước link YouTube đặt trong ngoặc. ID cố định `UF8uR6Z6KLc` vào PLAYING từ 5.909 tới 8.913 ms, Room tới 8.881 ms; 153 timestamp trình chiếu và AudioTrack của app ở trạng thái started. Không bật phụ đề, không đo loa. Probe ban đầu không nhận diện được tên layer; phép đọc cùng phiên chuẩn hóa tên layer và lấy mốc frame, không gửi Share lần nữa.
- CI API 36 kiểm riêng Thư viện: gói không đổi không bị đọc lại khi cuộn; sau khi làm hỏng file, callback cũ không mở media và nút đang thấy bị vô hiệu; khôi phục file thì Media3 phát được audio cục bộ. Đây không phải lượt tải gói trên Pad.

## F-Droid và phạm vi

Metadata ghim `a17d381`; fdroidserver 2.4.6 chạy lint, rewritemeta, scanner và build có scan nhị phân đều thoát 0. Package `org.openlearntube.android`, versionCode 1, minSdk 24, targetSdk 35, tắt backup và không xin micro. Cả 18 asset, gồm 7 notice phụ thuộc, khớp cây mã và APK debug CI. Bản F-Droid chưa ký, chưa gửi duyệt và chưa phát hành.

Bản trước [60e70f7](handoff-60e70f7.md) và [f701d4e](handoff-f701d4e.md) giữ các kết quả độc lập; không gán lại chúng cho snapshot này. [Ma trận G1-G6](../ACCEPTANCE.md) phân biệt AVD và Pad. [G6 hai ngày kỹ thuật](g6-real-calendar-avd.md) không thay [nghiên cứu 5 người học đồng thuận](../FIELD-TEST.md), hiện chưa có kết quả.
