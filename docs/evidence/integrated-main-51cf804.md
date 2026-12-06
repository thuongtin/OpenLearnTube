# OpenLearnTube: snapshot tích hợp 51cf804

**Alpha để kiểm thử, chưa nghiệm thu toàn bộ MVP và chưa phát hành.** [PR #107](https://github.com/thuongtin/OpenLearnTube/pull/107) đã merge tại `51cf804b52f20566180443eece8fec849d8ea88e`. [CI](https://github.com/thuongtin/OpenLearnTube/actions/runs/47683442891) đạt 14/14 job Android, Devin xanh và 0 thread mở. HEAD `efeb019ed88b24793bad0a970760c3d253121a25`, checkout tổng hợp CI `da3968959f32d89d5b3626238f8c49d4d67c02f9` và main có cùng cây Git `8309e41b92b611d316b074a05a7e67f3a2d9e98c`.

| Bản và mục đích | SHA-256 của APK sau giải nén |
| --- | --- |
| [APK debug CI](https://github.com/thuongtin/OpenLearnTube/actions/runs/47683442891/artifacts/16002153174) | `647a8b10c084587cfa752fb315ba1228e2add93d946cffc45aa69025f90a3b47` |
| [APK instrumentation cùng run](https://github.com/thuongtin/OpenLearnTube/actions/runs/47683442891/artifacts/16001864166) | `fdb48f6f1f384127bb4a9500152a602d3de59b3b8e4c2a451b250cc7f8e16eb6` |
| F-Droid unsigned cục bộ, không phát hành | `29a73ad5f3ffb2caa54cd6b2ff17b398967a494ddd7dd44caee3c6e7b53a771e` |

Build từ checkout sạch `51cf804`, HOME và Gradle home trống: `./gradlew assembleDebug assembleDebugAndroidTest testDebugUnitTest`. 76 task thực thi, 33 unit test đạt; 1 test live nguồn mặc định không bật. APK debug cục bộ có chữ ký riêng, không nhận là hai APK CI. Công thức [F-Droid](../../packaging/fdroid/README.md) đã qua lint, định dạng, scan nguồn và build/scan APK unsigned.

## Đúng APK CI: hai bề mặt AVD riêng

- **AOSP API 36 arm64 không GMS:** 5/5 pha trên đúng hai APK đã đối chiếu byte sau khi cài. Tải gói audio và video có tiếng qua UI từ fixture HTTPS có EN/VI. Sau mở lạnh ở chế độ máy bay, phát và tua/tra được ở cả hai gói; phiên học lưu, ôn và làm quiz, không đổi lịch do quiz. Gói thiếu file không báo sẵn sàng; xóa gói không mất thẻ.
- **Khi bật mạng mà chỉ học từ gói đã tải:** 0 packet IPv4/IPv6 đi từ UID app; phép tải HTTPS đối chứng có 324 packet đi.
- **Độ trễ tra trên AVD:** p95 221,373 ms qua 30 lượt từ chọn từ đến callback frame. Không thay phép 30 từ trên máy tham chiếu hoặc đo âm thanh thật của G2.
- **Google APIs API 36 với TalkBack, chữ 200%:** vuốt ngang đến nghĩa thứ hai của *ticket*, chạm đúp đổi nghĩa, Back về đúng từ. MediaSession giữ PAUSED tại 3083 ms trong cue 3000–6000 ms. Instrumentation 5/5, gồm regression thứ tự nghĩa. Lượt đầu không đi tới bảng tra; không dùng lượt đó làm bằng chứng duyệt nghĩa.

## Còn mở

[Ma trận G1–G6](../ACCEPTANCE.md) tách kết quả này khỏi Pad và YouTube live. Phiên live ở [snapshot 0e68dcb](live-ted-0e68dcb.md) vẫn là bằng chứng đúng bản đó, không suy qua phiên nguồn khác. [G6 kỹ thuật qua ngày lịch](g6-real-calendar-avd.md) đã có biên bản độc lập. Chưa nghiệm thu các phép còn mở trên Pad hoặc nghiên cứu 5 người đồng thuận, gồm mốc 180 giây và tìm lại câu ở buổi sau. Không thay app hoặc dữ liệu trên Pad, không liên hệ người học, không phát hành.
