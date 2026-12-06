# TED: học từ YouTube trên đúng APK CI c6b0576

Một phiên ngày 06/12/2026 (Asia/Ho_Chi_Minh) trên AOSP API 36 ARM64, không Google Play Services. Dùng [APK CI của PR #76](https://github.com/thuongtin/OpenLearnTube/actions/runs/47617062047/artifacts/15973644176), không rebuild, không cài APK instrumentation. Commit `c6b0576dd5cd1ea783ba6b15bbacbc29e2927b33`, cây `29b0bd8418f1958caf844fb09c985270f4ece901`. SHA-256 byte APK cài khớp file CI: `2fad698c7191084a8079620c01bfc81c39c8b667889339ffd6a0e9e8f86569f4`.

- Một lần Android Share ID cố định `eIho2S0ZahI`. DB mới không có bài, thẻ, phụ đề hoặc gói. Có hình phát và MediaSession **PLAYING** tại 60.130 ms; checkpoint cùng ID tiến. Bật Học đúng một lần; Room nhận **229 đoạn EN** và **247 đoạn VI**, cue thử **13.960–16.046 ms**. Không gặp từ chối nguồn trong phiên.
- Chọn hàng phụ đề đúng qua UI. **Nghe một lần** đi qua PLAYING rồi PAUSED tại **16.087 ms**, sau biên câu 41 ms theo MediaSession. Đây là mốc trình phát, không phải mốc âm thanh đo ở loa.
- Chạm **voice** mở bảng tra EN→VI, lưu đúng câu, ID, span và mốc; Room có một thẻ với nghĩa. Chấm **Nhớ** qua UI: đúng một sự kiện chất lượng 5, lịch SM-2 +1 ngày, streak 1, revision trạng thái 1.
- Từ Thư viện, bấm **Nghe nguồn** và xác nhận mở YouTube đúng một lần. MediaSession vào BUFFERING rồi **PLAYING cùng 13.960 ms**; không có gói offline. Đã dọn AVD sau khi đối chiếu.
- Poller UI tự động không lấy được cây ổn định trong danh sách lời. Sau khi dừng poller, phần còn lại chạy bằng chạm theo ảnh màn hình thật của cùng AVD, không cài lại hay Share lại; đối chiếu độc lập bằng MediaSession và chỉ đọc DB. Không tính là e2e tự động đạt.

Không thay phép khóa/phát dài, âm thanh hoặc p95 trên Pad, YouTube cho các ID khác hay nghiên cứu 5 người. PR #76 còn draft: 13/13 job Android thành công; Devin bỏ qua review vì hết credits. Không thay Pad, không phát hành.
