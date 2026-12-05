# F2: job CI kiểm phụ đề

Job [`partial-transfer (caption-states)`](https://github.com/thuongtin/OpenLearnTube/actions/runs/47529396879/job/145702984258) trước sửa báo thành công nhưng chạy `PlayerFailureUiTest` 2 lần và không chạy `CaptionUiTest`. Không dùng kết quả đó làm bằng chứng F2.

Chạy `OLT_DISPOSABLE_AVD=<name> tools/partial-transfer-avd.sh <serial> caption-states` trên AVD API 36 arm64 riêng. Trên bản sửa, cả 3 lần instrumentation kết thúc với `OK (1 test)`:

- `failed`: loopback HTTPS trả HTTP 404 cho track EN; UI hiện lỗi tải, không báo thiếu EN; hình và tiếng được chọn, playhead tiến.
- `bookmark`: 3 trường hợp EN tự sinh, chỉ VI và không có track đều phát và ghi dấu.
- `cold`: sau khi dừng tiến trình, mở lại cả 3 từ Bài đánh dấu, không dùng danh sách lịch sử hay giữ state RAM.

Có 3 dấu mốc `recognitionActivityStarts=0`. Fixture thay ở ranh giới resolver trong bản build dùng một lần; parser, UI, player và dữ liệu đánh dấu chạy thật. Kết quả không chứng minh phụ đề YouTube live hay xác nhận tiếng nghe từ loa trên Pad.
