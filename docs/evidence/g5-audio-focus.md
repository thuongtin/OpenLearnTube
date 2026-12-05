# G5: mất audio focus trên APK CI đúng cây mã 756369b

**Đạt 3 tình huống trên AVD API 36.** Cài [APK debug từ PR #14](https://github.com/thuongtin/OpenLearnTube/actions/runs/47503317833/artifacts/15925981637) trên AVD riêng ở chế độ máy bay; SHA-256 của base APK là `5972a9ddb779f52add9e530dea95d054d3c2339a7d6dc73b6a639d7dec37c942`. Dùng UI mở bài mẫu, tua, dừng trong cue 3–6 giây rồi chạm Lặp câu. App QA riêng, UID khác, xin audio focus ở foreground qua Android AudioManager, không tạo âm thanh cạnh tranh. Dùng AudioService và MediaSession thật, không mô phỏng callback trong OpenLearnTube. Không sửa mã app.

| Tình huống | Bằng chứng MediaSession |
|---|---|
| App khác xin focus tạm thời | Đang phát ở 3.000 ms, chuyển PAUSED tại 3.228 ms; sau khi trả focus tự tiếp tục ở 3.260 ms (+32 ms). |
| App khác xin focus không tạm thời | AudioService xác nhận app QA ở đầu stack với GAIN. PAUSED ở 5.476 ms khi app kia vẫn giữ focus; sau khi trả, 10 mẫu giữ nguyên 5.476 ms. Media control Play mới chạy tiếp. |
| Người dùng Pause trong lúc mất focus tạm thời | Gửi Pause qua MediaSession trước khi app QA trả focus. Sau khi trả, 10 mẫu giữ PAUSED tại 5.642 ms. Chỉ chạy tiếp sau khi gửi Play. |

Trong lượt thăm dò, cửa sổ giữ focus không tạm thời 2,3 giây không quan sát được PAUSED trong thời hạn 1,5 giây của probe. Lượt chính cho phép 6,5 giây giữ focus, xác nhận đã pause khi helper còn giữ focus. [Android mô tả hệ thống có thể fade-out trước khi gửi thông báo mất focus](https://developer.android.com/media/optimize/audio-focus#android-12), nhưng lượt này không đo waveform hoặc thời điểm callback trong app. Đo trạng thái và vị trí MediaSession, không phải loa, tai người nghe, cuộc gọi hoặc Bluetooth. Không chạy Pad; dữ liệu, AVD QA và khóa dùng một lần đã dọn.
