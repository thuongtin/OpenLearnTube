# F1/F2: lượt TED trực tiếp trên đúng APK CI tích hợp 0e68dcb

**Phát được video; chưa tải được lời EN trong lượt này.** Phép thử diễn ra ngày 07/12/2026 (+07), trên AOSP API 36 arm64 không GMS, Room ban đầu trống, mạng thông thường. Dùng [APK debug CI của PR #103](https://github.com/thuongtin/OpenLearnTube/actions/runs/47675857867/artifacts/15998788824), liên kết với cây mã main trong [biên bản bàn giao](integrated-main-0e68dcb.md). SHA-256 file và APK đã cài cùng là `fecf44b208534e6151f3d151d24f74414adfceda5a6c3762c8841ce0d1081b67`.

| Bước đã thử | Kết quả quan sát |
| --- | --- |
| Android Share đúng một lần, video cố định `eIho2S0ZahI` | Player phát, playhead MediaSession đi từ 2.990 lên 5.991 ms và lịch sử có đúng video. Người kiểm thử chủ động dừng tại 6.119 ms. |
| Bấm **Bật chế độ Học** đúng một lần | UI hiện “Chưa tải được lời EN”. Tại mốc ghi nhận, MediaSession vẫn ở trạng thái tạm dừng tại 6.126 ms. Không đo được phụ đề EN, nghe lại câu, tra/lưu, ôn hay về câu trong lượt này. |

Thông báo quan sát là lỗi chung, không xác định được mã HTTP hay nguyên nhân phía nguồn. Dừng sau kết quả này, không đổi video, không thử lại phụ đề và không dùng bản lưu để thay cho bằng chứng live. AVD riêng đã được dọn.

[Lượt đầy đủ trước đó](f3sense-exact-live.md) dùng cùng ID nhưng APK khác: có EN/VI và về đúng câu sau khi ôn. Kết quả cũ không chứng minh bước phụ đề trên APK hiện tại. Không đo âm thanh vật lý, không chạm Pad, không thực hiện nghiên cứu người học hoặc phát hành.
