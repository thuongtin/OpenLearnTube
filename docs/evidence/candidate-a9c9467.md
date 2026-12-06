# Bàn giao bản tích hợp OpenLearnTube Android a9c9467

[PR #114](https://github.com/thuongtin/OpenLearnTube/pull/114) · [Android CI](https://github.com/thuongtin/OpenLearnTube/actions/runs/47697037010) · [APK debug](https://github.com/thuongtin/OpenLearnTube/actions/runs/47697037010/artifacts/16007606688) · [APK instrumentation](https://github.com/thuongtin/OpenLearnTube/actions/runs/47697037010/artifacts/16006424812).

Mã đã kiểm `a9c9467119195efdf7a4eaf12460a522f111c5ce`, Git tree `fe0af26cafbcfde8776459f5b020984ac1feb95f`. Tải ZIP và chạy `shasum -a 256 -c SHA256SUMS` ở thư mục giải nén. Hash bên dưới tính trên file APK, không phải ZIP:

| Tệp | SHA-256 |
|---|---|
| APK debug CI | `1680a031745cd1d431e8cc5773017b37cead566ee834cdbd8c9a438b378da738` |
| APK instrumentation CI | `1a7814d687d27e2f7143972064b4d63941e26620c3cbd70f8e85614293f07085` |
| APK F-Droid unsigned cục bộ | `b197dae5957a7a07420ad270b94b8aac2e6e59f905e935db422b88c4bd6cd32a` |

## Đã xác minh

- PR #114 đã merge vào `240b6a84bde0c6a3335b5f06e0377a20f61b78ec`, Git tree trùng `fe0af26cafbcfde8776459f5b020984ac1feb95f` của APK đã kiểm. 14/14 job Android đạt sau đúng một lượt chạy lại riêng API 35, Devin xanh và không còn thread mở. [API 35 lần đầu](https://github.com/thuongtin/OpenLearnTube/actions/runs/47697037010/job/146233573973) có ba ca UI hết thời gian; log ghi NexusLauncher ANR do mất focus, chưa xác định một nguyên nhân duy nhất. Đã đối chiếu log ca cue/bảng tra/quiz chạy thật trên minimum AOSP, API 24 và 35. Job CI API 36 chạy thư viện/ghi nhớ màn ôn, còn ba lớp cue/bảng tra/quiz đạt riêng 4/4 trên AOSP API 36 arm64 bằng chính cặp APK CI.

- Build sạch từ Gradle home trống: 137 tác vụ, 33 unit test đạt, một test live tùy chọn được bỏ qua, lint không lỗi. F-Droid lint, kiểm định dạng, quét nguồn và build unsigned có quét nhị phân đạt. APK Gradle release và F-Droid khớp DEX, baseline profile và các asset nguồn. Cả hai có các notice và giấy phép theo mã nguồn; EN→VI khớp manifest, SQLite đọc riêng báo `ok`, 118.926 khóa.
- Đúng APK CI cài trên AOSP API 36 không GMS: **5/5** ca tải và học. Hai gói tải qua UI từ HTTPS fixture của dự án, mỗi gói có 3 đoạn EN và 3 VI. Sau mở lạnh ở chế độ máy bay: phát đúng track, tua, tra, lưu, chấm Nhớ và quiz giữ lịch ôn. Khi bật mạng trở lại, có đối chứng 325 packet lúc tải nhưng **0 packet phát đi từ UID app khi học gói offline**. Gói mất file bị từ chối; xóa gói vẫn giữ thẻ, câu và lịch. P95 hiện nghĩa đầu tiên 238,954 ms qua 30 lượt trên AVD.
- Một lượt tìm bằng UI trên đúng APK CI mở video TED `eIho2S0ZahI`: MediaSession 2.947 → 6.062 ms, có track hình và tiếng. Một phép trước đó dừng tại bộ chọn trùng trước khi mở video, không phải YouTube từ chối. Lượt đạt chỉ chọn một lần và không tải phụ đề; chưa xác nhận nghe qua loa.
- Phép khác trên AVD API 36 trước CI đạt **6/6** ca phụ đề (có bàn phím thật) và **4/4** ca bảng tra/quiz/cue trong lúc Room bận. Không gộp fixture với YouTube live hoặc ghép thành một buổi học của người thật.

## Luồng học YouTube thật qua Android Share

Một lượt trên đúng APK CI, AOSP API 36 không GMS và DB học trống, với TED `eIho2S0ZahI`. Không thay phép tìm bằng UI ở trên.

| Bước | Quan sát |
|---|---|
| Mở và bật Học | Một Share; MediaSession tiến 2.979 → 5.984 ms, ID khớp; một lượt bật Học ghi 229 cue EN và 247 cue VI từ nguồn live. |
| Nghe một câu | Câu [13.960, 16.046) ms; PAUSED tại 16.071 ms, chênh +25 ms theo playhead, không phải số đo biên âm thanh. |
| Tra, lưu và ôn | Bảng tra có mục từ và nghĩa sửa được; một thẻ khớp từ, video, hai biên và có nghĩa. Chấm Nhớ tạo một sự kiện chất lượng 5, lịch +1 ngày, streak và revision đều bằng 1. |
| Quay lại | Mở nguồn từ thẻ một lần, cùng ID, PLAYING tại 13.960 ms. |

AVD được dọn sau khi ghi receipt. Một video không thay độ phủ nguồn, máy thật, phép nghe loa hoặc buổi học với người dùng.

## Còn mở

- Nghiệm thu G1 phát dài, khóa, điều khiển hệ thống và khôi phục nguồn mạng trên Pad; G2 đo biên âm thanh và p95 hiện nghĩa trên máy tham chiếu. Các phần G4/G5 cần bề mặt Pad tách riêng khỏi AVD. G6 qua hai ngày lịch đã có bằng chứng AVD độc lập chứ không thay nghiên cứu nhóm.
- Nghiên cứu riêng với 5 người học đồng thuận vẫn chưa đo. Không dùng ca kỹ thuật thay người học. Chưa cài, gỡ hoặc thay dữ liệu Pad, chưa phát hành và không chia sẻ khóa ký.
