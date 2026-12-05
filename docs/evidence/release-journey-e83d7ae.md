# Snapshot e83d7ae: tải hai gói và học sau mở lạnh

**Alpha.** Bốn ca tải và học đạt trên đúng APK CI; phép p95 bảng nghĩa không đạt. Kết quả ngày 05/12/2026 trên AVD arm64/API 36, 2 vCPU, bộ lưu trữ mới, không phải máy thật. Không thay app hoặc dữ liệu trên Pad, không tạo bản phát hành.

## APK và cách xác minh

[APK debug](https://github.com/thuongtin/OpenLearnTube/actions/runs/47509699976/artifacts/15927889680) và instrumentation lấy từ [cùng run CI](https://github.com/thuongtin/OpenLearnTube/actions/runs/47509699976), lần 1, 9/9 job đạt. HEAD được kiểm `ce56e909ec331f6d5883269fef1d8a59d63dc3cd` cùng Git tree `a79c817eb5a062efe2e561a8badcfe7cfc6a8ba3` với main `e83d7ae3c4d223d7b9f9103de40f475022736752` sau [PR #18](https://github.com/thuongtin/OpenLearnTube/pull/18); đã đối chiếu bằng Git, không chỉ theo tên artifact. Tại thư mục đã giải nén, `shasum -a 256 -c SHA256SUMS` xác minh `app-debug.apk`: `8bb447f4407f83f1e1366378436872f5996fb91fbbab60b0af87583f91686799`. SHA-256 của base APK sau cài trên AVD khớp. Đây là bản debug alpha, minSdk 24, targetSdk 35 và không phải bản nâng cấp tại chỗ cho Pad.

## Kết quả từng pha

| Pha | Kết quả trên AVD | Giới hạn |
|---|---|---|
| Tải HTTPS từ các nút thật | Từ 0 gói thành 2; mỗi gói 3 cue EN và 3 cue VI. Đối chứng: 408 packet IPv4+IPv6 đi từ đúng UID app. | Harness đưa metadata fixture bất biến của chính dự án vào nguồn, không seed pack/DB và không tải YouTube. |
| Học khi không có mạng | Chế độ máy bay, tiến trình mới, không có active network. Audio chỉ có track tiếng; video có track hình và tiếng. Cả hai đọc file local, tua vào cue 3–6 s, playhead tiến ít nhất 200 ms và tra được nghĩa. Lưu 1 thẻ từ video, chấm Nhớ 1 lần. Quiz trả sai rồi đúng, không đổi lịch; RX/TX của UID đều 0 byte. | Track và đồng hồ Media3 không chứng minh nghe trực tiếp qua loa. |
| Học từ file khi máy có mạng | Tiến trình mới, kết nối validated cả đầu và cuối. Cả hai gói mở được, tra và làm quiz; 0 packet đi từ UID app, RX/TX 0 byte trong cửa sổ đo. | Chỉ xác nhận luồng offline này, không khái quát mọi hoạt động mạng hoặc ứng dụng khác. |
| Gói thiếu file và xóa | Bỏ file của đúng gói audio fixture: gói audio bị vô hiệu, video còn mở được. Xóa riêng gói audio, thẻ, lịch và câu nguồn trong quiz vẫn còn. | Không thao tác trên dữ liệu cá nhân. |
| Từ thao tác chọn tới frame bảng nghĩa | 30/30 mục xuất hiện nhưng p95 **574,857 ms** (mẫu thứ 29), không đạt ngưỡng ≤300 ms. Giữ nguyên lần đo, không thay bằng kết quả cũ đã đạt. | Cận trên của thao tác semantic và xác nhận frame, không phải phép đo riêng truy vấn từ điển, pixel vật lý hay p95 trên Pad. Trace không được thu ở lần đo này. |

Chạy [harness có sẵn](../../tools/release-journey-avd.sh) với đúng hai APK của cùng run, AVD API 36 userdebug riêng và DB trống. Harness đo IP theo UID với đối chứng dương, không thu nội dung gói tin. Bốn pha đầu báo OK; assertion p95 cuối làm script trả exit 1. AVD đã dọn. Đo G1 nguồn thật trên Pad, G2 loa và p95 UI Pad, G6 ngày sau thực và nghiên cứu năm người vẫn có biên bản riêng hoặc còn mở; không thay bằng phép trên AVD này.

## Đối chứng chẩn đoán, không thay phép nghiệm thu

Các lượt chẩn đoán dùng mã e83d7ae có thêm mốc cục bộ, không dùng APK CI ở bảng trên. Trace scheduler trên AVD 2 và 4 vCPU cho p95 lần lượt là 1.039,255 và 489,402 ms. Ở hai mẫu p95, truy vấn từ điển mất 3,130 và 14,126 ms, còn luồng Main ở trạng thái sẵn sàng nhưng chưa được chạy lần lượt 325,382 và 109,381 ms trong đoạn tiếp tục trên Main đến lúc vẽ đầu tiên. Đồng bộ assertion sau lần vẽ cũng góp thời gian. Các lượt có overhead và lỗi một số sự kiện FrameTimeline, nên không quy nguyên nhân của mẫu APK gốc hoặc kết luận mức ảnh hưởng trên Pad. Chưa có phép chạm vật lý đến pixel đáng tin cậy; giữ G2 mở.
