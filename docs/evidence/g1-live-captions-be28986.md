# G1/F2: lời YouTube live trên cây mã be28986

- 06/12/2026, khoảng 12:05 ICT. Cùng ID TED cố định `eIho2S0ZahI` như [lượt af5b8ed](g1-live-captions-af5b8ed.md), giữ kết quả 429 cũ trong ma trận. Không kết luận nguyên nhân khác biệt.
- AOSP API 36 arm64 riêng, không GMS, mạng đã xác thực, không đặt proxy trên AVD, dữ liệu app mới trống. APK debug build cục bộ từ commit `be289864eb9aacd6b2bcd5fcebd8f175dcf1dce2`, NewPipeExtractor v0.27.1. SHA-256 trước và sau cài khớp: `7f816820ab22dccfbdb3d358b0f4d636b873ab0be20af339e4f9f05f35f3076f`. Không phải APK CI.
- Một Android Share: Media3 chọn cả track audio/video, playhead lên 503 ms, không báo lỗi. Đây là xác nhận chọn track và đồng hồ phát, không phải người nghe xác nhận tiếng loa.
- Một lần bật Học: 229 cue EN và 247 cue VI, không dùng track EN đã lưu, không thấy báo giới hạn từ adapter. Không đổi ID, không thử lại.
- Sau bước chọn hàng lời, probe tự động dừng khi không tìm thấy nút “Nghe một lần”. Không xác định từ lần đo này đó là lỗi UI hay thời điểm probe đọc cây. Chưa đo nghe trọn cue, tra/lưu, SM-2 hay về đúng đoạn ở phiên live. Không tính là đạt toàn bộ G1/F2 hoặc nghiên cứu 5 người.
- Đã dọn AVD riêng. Không chạm Pad hoặc phát hành; chỉ công bố dữ liệu tổng hợp, không kèm transcript, URL media hay APK.

Đối chứng cục bộ: cùng cây mã, AVD API 36 bật chế độ máy bay. Bài mẫu có khoảng trống đầu do probe bỏ cue đầu, sau khi bấm hàng 3.000–6.000 ms chờ đúng cue và các nút thực sự xuất hiện; phát một lần dừng tại 6.009 ms theo đồng hồ Media3. Đã giữ log bản fixture đầu timeout ở điều kiện đặt gần EOF. Kết quả offline chỉ xác nhận cách đợi UI của probe, không quy nguyên nhân lỗi live và không đo âm thanh.
