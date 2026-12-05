# Snapshot Android af5b8ed: tải offline, WebM và F-Droid

Ngày 06/12/2026. [Main `af5b8edadb70cb0737e4fe579cc8541d4e454eb5`](https://github.com/thuongtin/OpenLearnTube/commit/af5b8edadb70cb0737e4fe579cc8541d4e454eb5), HEAD của [PR #49](https://github.com/thuongtin/OpenLearnTube/pull/49) `d68a0dc07309ec379534283f6fd31b24d660ea2c` và checkout CI `489ca3ba85dcec717168917412a7c8f646d72749` cùng Git tree `1a92b94f369572bc2cec310d457127796972486a`. [Run 47573441662](https://github.com/thuongtin/OpenLearnTube/actions/runs/47573441662) đạt 13/13 job Android ở attempt 2, Devin đạt và 0 thread mở khi merge. Attempt 1 chỉ fail player-errors lúc mở bài mẫu do Compose báo truy cập SnapshotStateObserver từ hai thread, trước bước mô phỏng HTTP; cùng job chạy lại đạt mà không đổi mã hoặc test. Chưa xác định nguyên nhân lần đầu.

| Tệp | SHA-256 sau giải nén |
|---|---|
| [app-debug.apk](https://github.com/thuongtin/OpenLearnTube/actions/runs/47573441662/artifacts/15955197735) | `5d6032da5ee057e7e08451ec3fa69c7cd5571c90bd025bb22b42bba9a4988a43` |
| [app-debug-androidTest.apk](https://github.com/thuongtin/OpenLearnTube/actions/runs/47573441662/artifacts/15954873702) | `52b4891fad16f835d093bb9180c4af0b79a7500f3afba42de3e9d8ed6522b5b8` |

Hai ZIP khớp digest GitHub, APK khớp checksum khi đọc lại từ emulator sau cài. Đây không phải gói nâng cấp tại chỗ cho bản chính trên Pad.

**AOSP API 36 ARM64, không GMS: 5/5 pha.** Tải qua nút UI một gói audio-only và một gói video có tiếng từ fixture HTTPS; mỗi gói có 3 cue EN và 3 cue VI. Sau mở lạnh, cả hai gói phát và tua về câu, tra, ôn và quiz khi mất mạng; quiz không đổi lịch. Khi bật mạng, học từ gói offline ghi 0 gói đi từ UID app, so với 327 gói đi khi tải đối chứng. Gói hỏng không hiện sẵn sàng, xóa gói giữ lại thẻ. Với 30 lượt tra, p95 từ chạm tới callback frame bảng nghĩa là 230,698 ms trong lượt AVD này.

**[Hồi quy WebM chunked](g4-chunked-webm.md):** riêng ca Segment không khai báo độ dài, tiền tố 8192/22857 byte bị cắt giữa phần tử có độ dài được khai báo bị chặn trước commit; file đủ vẫn phát được khi máy bay. Không khẳng định phát hiện mọi kiểu cắt ở ranh giới phần tử.

**[F-Droid cục bộ](../../packaging/fdroid/README.md):** đích chính xác `af5b8edadb70cb0737e4fe579cc8541d4e454eb5`, fdroidserver 2.4.6 và JDK 17. Lint, metadata, quét nguồn, build và quét APK thành công. APK unsigned SHA-256 `f52a614704d2ba6e7cc58fa712ad29d97cabc491ed99c6ad1a255f5551549884`. Audio/video mẫu, hai track TTML và từ điển có byte khớp cây nguồn. Chưa nộp F-Droid, chưa ký hoặc phát hành APK này.

**Còn mở:** phiên khóa màn hình/phát dài trên Pad, số đo âm thanh và p95 UI trên thiết bị tham chiếu, tải hai gói qua UI trên Pad, vòng học từ video YouTube có phụ đề và nghiên cứu hai buổi với 5 người học. G6 qua ngày đã kiểm trên AVD riêng, không thay nghiên cứu người học.
