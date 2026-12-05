# Snapshot f12e8bc: học ngoại tuyến trên đúng APK CI

- [APK CI PR #51](https://github.com/thuongtin/OpenLearnTube/actions/runs/47577878548/artifacts/15957710399) SHA-256 APK sau giải nén và đọc lại trên AVD: `c4ccd5d98df2c22d5688c1bf2f7c14ff62d57df3d19c3bb88bafc15beb28cccd`. APK instrumentation: `2ce0c589a161f5ea8c3240258fd1f3588041cb5e448861cc7f744904385fb74b`. Cả hai ZIP xác minh theo digest GitHub; APK app khớp SHA256SUMS trong artifact.
- Cây mã `460129b8fe3115d92da9845bed00dac990ed25bc` khớp checkout được CI chạy và main sau merge, `f12e8bceb20508e6c39e636448e59b5b6feca664`.
- AOSP API 36 ARM64, không có GMS/GSF/Play Store: **5/5 pha đạt**. Tải hai gói fixture dự án từ nút qua HTTPS (audio, video có tiếng), mỗi gói 3 cue EN và 3 VI; mở lạnh sau khi ngắt mạng, tua đúng cue, tra và học. Khi bật lại mạng, học hai gói cục bộ và quiz không đổi lịch. Gói hỏng không ở trạng thái sẵn sàng; xóa gói giữ thẻ. Báo đầu ra callback frame của bảng tra 30 từ: **p95 219,691 ms**.
- Đối chứng tải HTTPS có 223 packet đi theo UID. Pha học ngoại tuyến khi mạng đang bật: **0 packet đi**. AVD đã xóa.
- Lệnh: `./FETCH.sh` và `./RUN_EXACT_APK.sh 5610`, exit 0. Đây là fixture qua UI trên AVD, không thay nghiệm thu hai gói trên Pad, phụ đề YouTube live, sai số loa Pad hoặc thử người học.
