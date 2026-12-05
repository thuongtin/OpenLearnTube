# F2: job CI kiểm phụ đề

Job [](https://github.com/thuongtin/OpenLearnTube/actions/runs/47529396879/job/145702984258) trước sửa báo thành công nhưng chạy  2 lần và không chạy . Không dùng kết quả đó làm bằng chứng F2.

Chạy  trên AVD API 36 arm64 riêng. Trên bản sửa, cả 3 lần instrumentation kết thúc với :

- : loopback HTTPS trả HTTP 404 cho track EN; UI hiện lỗi tải, không báo thiếu EN; hình và tiếng được chọn, playhead tiến.
- : 3 trường hợp EN tự sinh, chỉ VI và không có track đều phát và ghi dấu.
- : sau khi dừng tiến trình, mở lại cả 3 từ Bài đánh dấu, không dùng danh sách lịch sử hay giữ state RAM.

Có 3 dấu mốc . Fixture thay ở ranh giới resolver trong bản build dùng một lần; parser, UI, player và dữ liệu đánh dấu chạy thật. Kết quả không chứng minh phụ đề YouTube live hay xác nhận tiếng nghe từ loa trên Pad.
