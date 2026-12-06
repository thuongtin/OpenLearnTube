# Luồng học YouTube trực tiếp trên APK CI của snapshot f3cc8a1

**Đạt một luồng học trực tiếp từ đầu đến cuối trên AOSP API 36.**
Dùng đúng [APK debug của CI](https://github.com/thuongtin/OpenLearnTube/actions/runs/47660401229/artifacts/15992655757),
đọc SHA-256 sau khi cài: `4cf70e085ecd3c041d135ca225489487031e02ff1635ed2d3b8aa6f43d636d12`. AVD mới, không GMS, không tài khoản,
không có bài, thẻ, gói hay lời đã lưu lúc bắt đầu. Mạng thông thường.

| Pha | Kết quả trên đúng video TED `eIho2S0ZahI` |
| --- | --- |
| Chia sẻ liên kết và bật Học | Một thao tác cho mỗi bước. Playhead 2969 → 6034 ms; nhận 229 cue EN và 247 cue VI. |
| Nghe một lần | Cue [13960, 16046) ms; MediaSession dừng tại 16056 ms. Đây là đồng hồ player, không phải số đo âm thanh loa. |
| Tra và lưu | Mở bảng tra EN→VI, lưu đúng một thẻ có nghĩa, cùng nguồn, thời điểm và vị trí từ trong câu. |
| Ôn và về nguồn | Nhớ (quality 5) cho lịch 1 ngày, streak và revision cùng là 1. Một lần mở lại nguồn, cùng video và playhead 13960 ms đúng đầu câu. |

Không dùng gói offline hoặc lời lưu, không lặp khi nguồn từ chối. Biên bản chỉ
lưu 15 dấu mốc tổng hợp; SHA-256 `00c9c7744fdb76c1e975553ee21c1e5ba2a9a93080f7b6756b4b7d7a1a9019d6`.
AVD riêng đã dọn. Không thay ca kiểm 3 ID, phát dài/khóa, nghe loa trên Pad,
nghiên cứu 5 người hoặc phát hành.
