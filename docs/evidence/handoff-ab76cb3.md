# Bàn giao alpha OpenLearnTube: ab76cb3

[PR #139](https://github.com/thuongtin/OpenLearnTube/pull/139) · [CI](https://github.com/thuongtin/OpenLearnTube/actions/runs/47760802464) · [APK debug](https://github.com/thuongtin/OpenLearnTube/actions/runs/47760802464/artifacts/16033658868) · [APK instrumentation](https://github.com/thuongtin/OpenLearnTube/actions/runs/47760802464/artifacts/16034007327).

Build từ commit main `ab76cb3ad08c9e8270c2f2945ac384c7391d4882`. Cây Git `4f19d91a005c05ee38a214b3e4eb675771dd3144` khớp HEAD PR `6791b4a071977bd037fba31c3d4ef7caebbebc69` và checkout merge của CI `ddb322c9550ca22acebdad86ea1678520b7a7ec4`. CI đạt 14/14, Devin Review xanh và không còn thread mở ở HEAD này. Hai ZIP tải xuống khớp digest của GitHub; hai APK bên trong dùng cùng chứng thư debug.

| APK | SHA-256 sau giải nén, không phải hash ZIP |
|---|---|
| Debug CI | `d446a7f5e902fe62221bb450d1ea67ade97e058aaa904a98a59c48139053a465` |
| Instrumentation CI | `23d970afc5f5ca3fde081f03d60f23a91f288b797e206d488e978325fdcd7920` |
| F-Droid unsigned build cục bộ | `43f5ec699bd2c28e19ff0620e86240657c228c420c6cd58a5132fb483127d1f7` |

## Kiểm chứng trên snapshot

- Từ checkout sạch, JDK 17, SDK 36, dependency có sẵn, Gradle offline tắt build cache: chạy đủ 76 tác vụ, 36 unit test đạt, một ca live opt-in bỏ qua. Không cam kết APK build ở hai môi trường giống byte.
- Trên AOSP API 36 không GMS, kiểm hash sau khi cài khớp cả hai APK CI. Đạt cả 5 pha: tải bằng nút UI một gói audio và một gói video có tiếng từ fixture HTTPS; học sau mở lạnh ở chế độ máy bay; học gói cục bộ sau mở lạnh khi mạng bật; nhận diện gói lỗi và xóa gói không mất thẻ; đo 30 lượt tra tới frame kết quả.
- Đối chứng HTTPS có 225 gói tin đi của UID ứng dụng trên IPv4 và IPv6; pha học gói cục bộ khi mạng bật có 0. Quiz không đổi lịch ôn; p95 tra trên AVD là 219,987 ms. Không suy từ số gói tin hoặc độ trễ AVD sang máy tham chiếu.
- Hồi quy F1 khi rời màn hình trong lúc đợi nguồn đạt 3/3 trong mỗi bộ mặc định trên AOSP API 24 và Google APIs API 24/35. Không dùng phép tải HTTPS của bài mẫu để suy ra YouTube live.

## F-Droid và phạm vi

fdroidserver 2.4.6 thực hiện lint, rewritemeta, scanner và build có scan nhị phân, đều thoát 0. Cả 18 asset, gồm 7 notice phụ thuộc, khớp cây mã và APK debug CI. Package `org.openlearntube.android`, versionCode 1, minSdk 24, targetSdk 35; tắt backup và không xin micro. APK này chưa ký, chưa gửi duyệt và chưa phát hành.

Không cài lên Pad. [Phép TED YouTube trực tiếp trên đúng APK debug ở trên](g1-f2-live-alpha-ab76cb3.md) xác nhận lấy lời EN/VI và hoàn tất vòng nghe câu, tra/lưu, ôn rồi về đúng câu trên AVD. Các [snapshot trước](handoff-a17d381.md) giữ bằng chứng YouTube live riêng; không gán lại chúng cho bản này. Xem [ma trận nghiệm thu](../ACCEPTANCE.md) và [G6 hai ngày kỹ thuật](g6-real-calendar-avd.md). Nghiên cứu với 5 người học đồng thuận chưa có kết quả.
