# OpenLearnTube: bản tích hợp 08ce233 để kiểm thử

**Trạng thái:** alpha, chưa nghiệm thu toàn bộ MVP và chưa phát hành. Snapshot sản phẩm [`08ce233a58f6fcdccf55fc817a273a0a8b2d6494`](https://github.com/thuongtin/OpenLearnTube/commit/08ce233a58f6fcdccf55fc817a273a0a8b2d6494) thuộc `main`. [PR #86](https://github.com/thuongtin/OpenLearnTube/pull/86) đã merge và tree `d0a875089841f1fa351f09d66652de33657bf5b5` giống checkout build CI `3c3537af4a99fc002d4b141e239a6f580d377df2`. [CI run 47649394035](https://github.com/thuongtin/OpenLearnTube/actions/runs/47649394035) đạt 13/13 job: build, lint, thiết bị API 24/35/36 và chín ca fixture. Devin đạt, 0 luồng review mở. Hai thất bại phụ đề ở HEAD trước vẫn được ghi lại trong [biên bản #86](pr86-live-study.md); lần này suite đạt 6/6 mà không nới điều kiện đợi.

| Tệp | SHA-256 của APK, không phải ZIP |
|---|---|
| [APK debug CI](https://github.com/thuongtin/OpenLearnTube/actions/runs/47649394035/artifacts/15987148683) | `99f21ae6531334fe27e1500fdcdccd444b2997c18e93e38e1b09ed2820912f4d` |
| [APK instrumentation cùng CI run](https://github.com/thuongtin/OpenLearnTube/actions/runs/47649394035/artifacts/15986874394) | `789bbe192daaa748f353220b467da7d00f49075efb420297c31468e9f40439e1` |
| F-Droid unsigned cục bộ, không phát hành | `c3aab106934ecbb46e201247b1a5df7c41d4bd31b53b606823fe2d376c6b92f9` |

Đã đối chiếu digest cả hai ZIP từ Actions rồi kiểm checksum và chữ ký bên trong. Hai APK CI dùng cùng chữ ký debug; không trộn với bản build cục bộ hoặc dùng thay bản Pad đang cài. Nếu gặp khác chữ ký, dừng và giữ dữ liệu.

**Build lần đầu:** theo [README](../../README.md), trên checkout sạch đúng SHA với JDK 17 và SDK 36, dùng HOME, Gradle home và Android home mới, không cache hay thông tin đăng nhập người dùng. Kết quả: 76/76 tác vụ trong 117,83 giây, **32 unit test đạt**, một live test opt-in bỏ qua và không có lỗi. [Công thức F-Droid](../../packaging/fdroid/README.md) ghim đúng SHA, qua lint, rewritemeta, quét nguồn và quét APK; kiểm năm asset mẫu/từ điển và xác nhận APK chưa ký. Không submit hay công bố release.

## Bằng chứng runtime, không gộp các bề mặt

- **YouTube live trên AOSP API 36, không GMS:** [biên bản từng bước](pr86-live-study.md) ghi một lượt TED qua Android Share, 229 cue EN và 247 cue VI, nghe một lần tới +21 ms theo MediaSession, tra EN→VI, lưu đúng câu, ôn SM-2 và mở lại đúng đầu cue 13.960 ms. +21 ms là playhead, không phải sai số nghe qua loa.
- **Fixture HTTPS trên AOSP API 36:** tải qua UI cả gói chỉ âm thanh và gói video có tiếng; 5/5 pha, gồm mở lạnh trong chế độ máy bay, tra và làm quiz không đổi lịch, từ chối gói hỏng. Mạng bật khi học offline: 0 packet từ UID app, đối chứng HTTPS có 309. P95 231,634 ms tới callback frame trên AVD, không phải phép Pad.
- Hai phiên trên chạy bản CI trước tích hợp `aed93d8` có SHA-256 `182bbcb24bd0efbe623e9a9e5f7c6d3a555180bca711cc7fa13c51eab1869caf`. Đối chiếu với APK snapshot vừa tải: **508/508 tệp nội dung khớp** sau giải nén, gồm manifest, DEX, resources và asset, không tính bản ghi chữ ký. Hai APK nguyên file có SHA-256 khác nhau; không ghi phiên trước là phiên cài lại bằng APK mới.

## Phần nghiệm thu còn mở

| Gate | Bằng chứng kỹ thuật hiện có | Phần không được tính thay |
|---|---|---|
| G1 | [Ba video công khai phát trên QA Pad](turner-playback.md); [61 phút YouTube, khóa trên AVD](g1-locked-youtube-avd.md); phiếu thiết bị có 60 phút nền offline trên Pad. | Trên máy tham chiếu: phiên YouTube dài, khóa, pause/play hệ thống, nghe thực, xoay và khôi phục trong cùng ca quy định. |
| G2 | 20/20 mốc TTML; [đo đầu ra âm thanh số](g2-digital-summary.md) và 30 lượt tra tới callback frame trên AVD. | Pad: nghe sai lệch ≤250 ms và 30 lượt tra tới bảng nghĩa hiển thị p95 ≤300 ms. |
| G3 | Lưu trùng, nhiều ngữ cảnh và cụm; lịch SM-2 1/6 ngày, Quên, chặn chấm trùng và mở lạnh đã có ca kỹ thuật trong [ma trận](../ACCEPTANCE.md). | Không phải test khả năng ghi nhớ của người học. |
| G4 | Hai gói qua UI và học khi mất mạng trên AVD; [ngắt mạng và hủy](g4-partial-transfer.md), thiếu chỗ thật, dừng tiến trình và gói hỏng có phép lab riêng. | Tải cả hai gói qua UI và học sau mở lạnh không mạng trên máy tham chiếu. |
| G5 | CI API 24/35/36. UI QA Pad và xoay đã có ca riêng; AVD có TalkBack, audio focus, trace UID và log release. | Chưa thay TalkBack, mất audio focus và trace trên Pad theo [phiếu thiết bị](../FIELD-TEST.md). |
| G6 | [Quiz và phép mở lạnh ngày lịch kế tiếp](g6-real-calendar-avd.md) đạt kỹ thuật trên AVD đã giữ, không đổi đồng hồ. | Không thay nghiệm thu hai buổi với người học. |
| Người học | [Bộ hai buổi và mẫu trống](../../tools/learner-study/facilitator.md) đã chuẩn bị. | Chưa có 5 người đồng thuận. Cần ít nhất cùng 4 người tự lưu trong 180 giây và tự tìm lại đúng câu ở buổi sau. |

Pad và dữ liệu đang dùng được giữ nguyên. Không thu thập dữ liệu người học, ký phân phối hoặc phát hành từ biên bản này.
