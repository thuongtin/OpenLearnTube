# F1–F4: hai lượt TED trực tiếp trên đúng APK CI tích hợp 0e68dcb

**Video phát ở cả hai lượt; một lượt hoàn thành vòng học trực tiếp.** Hai lượt độc lập ngày 07/12/2026 (+07), trên hai AVD AOSP API 36 arm64 không GMS. Room trống và mạng thông thường lúc bắt đầu mỗi lượt. Dùng cùng [APK debug CI của PR #103](https://github.com/thuongtin/OpenLearnTube/actions/runs/47675857867/artifacts/15998788824), liên kết với cây mã main trong [biên bản bàn giao](integrated-main-0e68dcb.md). SHA-256 file và APK đã cài cùng là `fecf44b208534e6151f3d151d24f74414adfceda5a6c3762c8841ce0d1081b67`.

| Bước | Lượt 1 | Lượt 2 |
| --- | --- | --- |
| Android Share đúng một lần, cùng ID `eIho2S0ZahI` | Playhead 2.990 → 5.991 ms; đúng ID trong lịch sử. | Playhead 2.936 → 6.038 ms; đúng ID trong lịch sử. |
| Bật **Học** đúng một lần | UI báo “Chưa tải được lời EN”. MediaSession vẫn tạm dừng tại 6.126 ms; dừng phép thử. | Room nhận **229 cue EN, 247 cue VI**; cue cố định [13.960, 16.046) ms. |
| Nghe một lần | Chưa kiểm. | MediaSession dừng **16.072 ms**, lệch **+26 ms** so với cuối cue. Đây là playhead, không phải đo đầu ra âm thanh. |
| Tra, lưu và ôn | Chưa kiểm. | Bảng tra mở, có nghĩa sửa được. Lưu đúng một thẻ có nghĩa, nguồn và cue; chấm **Nhớ** tạo đúng một sự kiện chất lượng 5. SM-2 đặt hạn +1 ngày, streak 1, revision 1. |
| Nghe nguồn từ thẻ ôn | Chưa kiểm. | Trở lại cùng video ở **13.960 ms**, đúng đầu cue. |

Thông báo ở lượt 1 không xác định mã HTTP hay nguyên nhân. Lượt 2 không có sự kiện lỗi trong log nguồn của tiến trình app; không suy ngược về lượt 1. Không đổi video, thêm lượt bấm Học hay dùng cue lưu sẵn trong mỗi lần chạy. Cả hai AVD riêng đã được dọn.

Kết quả này chứng minh một vòng học trực tiếp trên đúng APK bàn giao, không phải tỷ lệ thành công đại diện. [Lượt đầy đủ trước đó](f3sense-exact-live.md) ở APK khác là bằng chứng riêng. Không thay phần đo âm thanh, khóa hoặc cập nhật app trên Pad; không thay nghiên cứu 5 người và không phát hành.
