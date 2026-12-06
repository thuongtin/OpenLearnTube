# OpenLearnTube: bản tích hợp 8e07c3b để kiểm thử

**Alpha, chưa nghiệm thu toàn bộ MVP và chưa phát hành.** [PR #99](https://github.com/thuongtin/OpenLearnTube/pull/99) đã merge tại `8e07c3be35d08d2cfb4e4c7d1d3a5e3b16718e22`. [CI](https://github.com/thuongtin/OpenLearnTube/actions/runs/47671116567) đạt 13/13 job Android; Devin không có finding hoặc thread mở. Cây nguồn của HEAD CI `04a4a9b473874beb6fbe6d62898c7acdc7fb695d` trùng cây nguồn merge.

| Tệp | SHA-256 của APK sau giải nén |
|---|---|
| [APK debug CI](https://github.com/thuongtin/OpenLearnTube/actions/runs/47671116567/artifacts/15996727182) | `56df0f8f7eebefc1450c7e1ec19a2e9b8f5d6f5e263bcae37e48cfc0dd7ffef7` |
| [APK instrumentation cùng run](https://github.com/thuongtin/OpenLearnTube/actions/runs/47671116567/artifacts/15996682298) | `0b80d923e78ff985b7ac28f0c409f9cfcb8f8b769402b1901a6faeb4c1bb1128` |
| F-Droid unsigned cục bộ, không phát hành | `99f28b5f31e46cc5b5e69cf0d0dfeb03017b43ca27c433e39534d4ebca7ff8ae` |

Build theo README từ checkout sạch với JDK 17 và SDK 36, HOME/Gradle home/Android home trống: 76 tác vụ thực thi sau 112,39 giây thực; 33 unit test đạt, riêng 1 live test opt-in chủ động bỏ qua. Hai APK cục bộ là cặp khác với CI. [Công thức F-Droid](../../packaging/fdroid/README.md) của snapshot đạt lint, kiểm định dạng metadata, quét nguồn và build có quét nhị phân; APK vẫn unsigned, không gửi duyệt.

## Đúng cặp APK CI trên AOSP API 36 arm64

- **G4/G5:** 5/5 pha qua UI và tiến trình mới. Tải một gói audio và một gói video có tiếng từ fixture HTTPS do dự án sở hữu. Sau bật máy bay và mở lạnh, cả hai phát đúng loại track, có thể tua và tra; quiz không đổi lịch. Gói thiếu file không báo sẵn sàng; xóa gói không xóa thẻ.
- **Riêng tư:** khi bật mạng nhưng chỉ học từ file đã tải, bộ đếm IPv4/IPv6 của đúng UID app ghi **0 packet đi**; lượt tải HTTPS đối chứng ghi **305 packet đi**. Đã đối chiếu SHA APK trên AVD và dọn AVD.
- **G2:** 30 lượt tới callback frame, p95 **233,756 ms**. Không coi đây là phép đo bằng loa/micro hay p95 trên Pad.
- **F1–F4 live:** đúng APK debug phát một video TED, nạp EN/VI, nghe câu, tra/lưu một thẻ, ôn SM-2 và trở lại đúng 13.960 ms. [Biên bản live riêng](https://github.com/thuongtin/OpenLearnTube/blob/96c5e26098269c3f8388d8d28f8901d98aa22786/docs/evidence/f3sense-exact-live.md); fixture gói không phải tải YouTube.

## Nghiệm thu còn mở

Xem [ma trận](../ACCEPTANCE.md) và [phiếu máy thật](../FIELD-TEST.md). G1 còn phiên YouTube dài liên tục khi khóa Pad, phát nền và khôi phục đúng vị trí; G2 còn 30 lần tra tới UI và sai lệch biên âm trên Pad; G4 còn tải hai gói qua UI rồi học mở lạnh không mạng trên thiết bị tham chiếu; G5 vẫn tách kiểm TalkBack, mất audio focus và mạng trên máy thật. [G6 kỹ thuật](g6-real-calendar-avd.md) đã đạt hai ngày lịch trên AVD, không thay nghiên cứu người học.

Chưa có nghiên cứu 5 người đồng thuận: cần cùng ít nhất 4 người tự lưu trong 180 giây rồi tự tìm lại đúng câu trong buổi sau. Không chạm Pad, không liên hệ người học và không phát hành ở lượt này. Không dùng APK CI để ghi đè bản chính trên Pad.
