# OpenLearnTube: bản tích hợp để kiểm thử

**Trạng thái:** alpha, chưa nghiệm thu toàn bộ MVP và chưa phát hành. Snapshot sản phẩm [`b9b5b3db8f4f844cfa01014e8c66531b65265546`](https://github.com/thuongtin/OpenLearnTube/commit/b9b5b3db8f4f844cfa01014e8c66531b65265546) thuộc `main`. [PR #78](https://github.com/thuongtin/OpenLearnTube/pull/78) đã merge với tree `807369c2f8e3ed0d0ca51655e9f667434adf124b` khớp checkout CI; [run 47636412994](https://github.com/thuongtin/OpenLearnTube/actions/runs/47636412994) đạt 13/13, có lint và thiết bị API 24/35/36. Devin đã phân tích, 0 thread mở khi merge.

| Tệp | SHA-256 APK sau giải nén |
|---|---|
| [APK debug từ CI](https://github.com/thuongtin/OpenLearnTube/actions/runs/47636412994/artifacts/15982610888) | `eb9fcb033037e655e25c32b58805de8bd644f520d7d917ea6025715d0ee6de19` |
| [APK instrumentation từ CI](https://github.com/thuongtin/OpenLearnTube/actions/runs/47636412994/artifacts/15982551139) | `3d11f9a36bb50f6fb3997687bbe84c656b8aa2409a3cc83bc57a3b3fbc860286` |
| F-Droid unsigned cục bộ (không phát hành) | `0af0cc75d0467b8a112137805239aa16125eecfb3ca746e3b3593190a15df801` |

**Build lần đầu:** chạy `./gradlew assembleDebug assembleDebugAndroidTest testDebugUnitTest` trên checkout sạch đúng snapshot, JDK 17/SDK 36 và Gradle home rỗng, tải dependency bình thường. 76/76 task, 122,961 giây, **30 unit pass, 1 live test opt-in không chạy**. Hai APK build cục bộ qua kiểm chữ ký debug, không nhận dạng chúng bằng hash artifact CI. [Công thức F-Droid](../../packaging/fdroid/README.md) ghim cùng snapshot, qua lint, viết lại metadata, quét nguồn và quét nhị phân. Không ký, submit, tạo tag hay phát hành.

**Đúng APK CI, AOSP API 36 ARM64 riêng, không GMS:** đã đối chiếu cả hai APK sau cài với byte tải về, đạt **5/5 pha**. Hai nút UI tải gói audio-only và gói video có tiếng từ fixture HTTPS (mỗi gói có 3 cue EN và 3 cue VI). Sau mở lạnh ở chế độ máy bay, phát và tua/tra được trên từng gói, quiz không sửa lịch. Khi mạng bật, gói offline có **0 gói IPv4/IPv6 đi từ UID app** so với **324** trong ca tải đối chứng. Gói hỏng bị chặn đúng nút; xóa gói giữ thẻ và lịch. 30 lần tra tới callback frame có nghĩa, p95 **286,231 ms**, chỉ tính cho lượt AVD này, không phải số đo Pad hay âm thanh qua loa.

**Đúng APK CI, YouTube trực tiếp trên AOSP API 36:** một Android Share TED `eIho2S0ZahI`, tải 229 đoạn EN và 247 đoạn VI. Chọn cue [13.960, 16.046) ms, phát một lần rồi MediaSession dừng tại 16.059 ms. Tra *voice* → chọn nghĩa VI → lưu đúng cue → chấm Nhớ (một sự kiện, lịch sau 1 ngày) → mở lại từ thẻ ở 13.960 ms. Lúc chuyển sang Học, probe UIAutomator không thấy node; hoàn tất bằng thao tác UI trên **cùng** lượt Share, không tính là automation đạt. Không có gói offline trong lượt đo này; không đánh giá tiếng qua loa hoặc độ phù hợp ngữ nghĩa của track VI.

**Release không debuggable:** [nâng cấp và quay lại với fixture và một khóa lab](integrated-nondebug-upgrade-b9b5b3d.md). Thẻ, lượt ôn, lịch sử và hai gói giữ qua mở lạnh; cả hai gói phát sau nâng cấp. Không phải bản ký khóa ổn định cho Pad.

## Quyết định còn mở

| Gate | Bằng chứng đã có | Cần làm trên bề mặt yêu cầu |
|---|---|---|
| G1 | [3/3 video trên QA Pad](turner-playback.md), [60 phút live ở AVD khóa](g1-locked-youtube-avd.md), và ca TED live trên đúng APK snapshot ở trên, từ phát thật, nghe lại câu, tra/lưu, ôn SM-2 tới đúng mốc nguồn. | Ca video mạng dài, khóa, pause/play hệ thống và mở lại đúng vị trí trên Pad; xác nhận đầu ra nghe thực. |
| G2 | Parser 20 mốc, kết quả UI AVD ở trên và [đo tín hiệu số](g2-digital-summary.md). | Sai số âm thanh qua thiết bị tham chiếu ≤250 ms và p95 tới bảng nghĩa trên Pad ≤300 ms; không lấy thời gian Room/MediaSession làm phép thế. |
| G3 | Đã kiểm kỹ thuật: lưu đúng ngữ cảnh, chỉnh/sửa/xóa đúng thẻ, SM-2 và tiến độ qua mở lại. | Không dùng kết quả kỹ thuật để suy ra khả năng nhớ. |
| G4 | Đúng APK snapshot đạt tải UI từ fixture và học ngoại tuyến trên AVD; có [hồi quy mất kết nối/hủy](g4-partial-transfer.md). | Tải hai gói qua UI trên Pad, mở lạnh không mạng rồi học; probe Pad không thay UI. |
| G5 | TalkBack, mất audio focus, log release và kiểm UID có bằng chứng trong [ma trận](../../execution-notes.md), riêng phạm vi. | Ca tham chiếu còn mở: thao tác TalkBack, audio focus và trace UID offline trên Pad trong phiên được phép. |
| G6 | [Quiz kỹ thuật và ngày lịch kế tiếp](g6-real-calendar-avd.md) đã kiểm trên AVD giữ nguyên userdata. | Nghiên cứu khác: 5 người Việt A2-B2 đồng thuận, ít nhất 4/5 **cùng người** tự lưu trong 3 phút và tìm lại câu vào buổi sau. Chưa có dữ liệu, không dùng fixture thay. |

Xem [phiếu máy thật và người học](../FIELD-TEST.md). Không thay đổi bản chính hay dữ liệu Pad. Không chứa bản sao học, khóa, log thiết bị, URL media có chữ ký hoặc thông tin người tham gia.
