# OpenLearnTube: bản tích hợp 0e68dcb để kiểm thử

**Alpha, chưa nghiệm thu toàn bộ MVP và chưa phát hành.** [PR #103](https://github.com/thuongtin/OpenLearnTube/pull/103) đã merge tại `0e68dcb14ce01ef7f852383c0f06a0fe87690256`. [CI](https://github.com/thuongtin/OpenLearnTube/actions/runs/47675857867) đạt 13/13 job, Devin không có phát hiện và không còn thread mở. HEAD `05fffd448cffafd28a079aa48c2c4b8a639d3ecb`, checkout CI `e7807623b105d30f37a3d217a79ff99bfab972fa` và merge trên main có cùng Git tree `d64bb1c3c788cc03eb05e58bf071df8161f5a6f3`.

| Bản và mục đích | SHA-256 của APK sau giải nén |
| --- | --- |
| [APK debug CI](https://github.com/thuongtin/OpenLearnTube/actions/runs/47675857867/artifacts/15998788824) | `fecf44b208534e6151f3d151d24f74414adfceda5a6c3762c8841ce0d1081b67` |
| [APK instrumentation cùng run](https://github.com/thuongtin/OpenLearnTube/actions/runs/47675857867/artifacts/15998908323) | `9c78fdd43581a706ee72999dd1bbf29a6c0b0542fa1a50d5f64fe6272a7b2d92` |
| F-Droid unsigned cục bộ từ product commit `efdea0e`, không phát hành | `edcfb10489ab25398f13c4dcb33837ff8a4864157080575dd0360eead1fa64fd` |

Build phát triển từ `efdea0e` với HOME và Gradle home trống: 76 task thực thi, 33 unit test đạt, 1 test nguồn live chỉ chạy khi bật riêng. Hai APK từ phép build này dùng chữ ký debug cục bộ và không phải hai APK CI. [Công thức F-Droid](../../packaging/fdroid/README.md) ở commit `efdea0e` đã lint, kiểm định dạng, quét nguồn và build có quét nhị phân. PR #103 không đổi mã hoặc cấu hình build của ứng dụng.

## Đúng APK CI trên AOSP API 36 arm64 không GMS

- **G4/G5:** 5/5 pha. Tải qua UI một gói audio và một video có tiếng với EN/VI từ fixture HTTPS, rồi mở lạnh khi mất mạng, phát, tua, tra, lưu, ôn và quiz. Gói thiếu file không báo sẵn sàng; xóa gói giữ thẻ và lịch. Không quan sát yêu cầu ra ngoài khi học bài đã tải dù mạng bật: **0 packet đi của UID app**, đối chứng tải HTTPS **223 packet đi**.
- **G2:** 30 lượt tra đến callback frame, p95 **254,523 ms** trên giả lập. Không phải thời gian trên Pad hoặc phép đo bằng loa.
- **F3/G5:** [Kiểm node accessibility](f3-meaning-selection-a11y.md) xác nhận nghĩa đang chọn và chuyển nghĩa ở mức Android. Chưa đo lời đọc TalkBack trên Pad.

## Nghiệm thu còn mở

[Ma trận G1-G6](../ACCEPTANCE.md) và [phiếu máy thật](../FIELD-TEST.md) vẫn tách phép Pad khỏi phép AVD. [Lượt TED trên đúng APK CI của snapshot này](live-ted-0e68dcb.md) phát được media nhưng chưa tải được lời EN. Phiên YouTube live đầy đủ gần nhất trong [snapshot 8e07c3b](integrated-main-8e07c3b.md), không gán cho APK mới này. G6 kỹ thuật hai ngày đã có [biên bản riêng](g6-real-calendar-avd.md). Nghiên cứu 5 người đồng thuận vẫn mở: cần cùng ít nhất 4 người tự lưu trong 180 giây và tìm lại đúng câu ở buổi sau. Không thay đổi hoặc cài đè app trên Pad, không tuyển người học, không phát hành.
