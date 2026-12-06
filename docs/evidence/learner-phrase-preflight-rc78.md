# Kỹ thuật trước nghiên cứu: cụm trên TED và phụ đề VI của cue đầu

Trên AOSP API 36 với đúng APK CI `fdb568e` (SHA-256
`35f98bd7ed11ca0a3f6697d84510c1411e44d9437f85c48cfa28cf944d83da12`), gửi một
Share cho video `eIho2S0ZahI`, bật Học một lần. Không có gói offline. App nhận
229 cue EN, 247 cue VI. Nghe một lần từ 13.960 ms dừng ở 16.098 ms
(+52 ms theo MediaSession, không đo âm thanh).

Qua UI, tra từ đơn có nghĩa VI, mở rộng thành `human voice`; cụm không có
mục từ nên nhập nghĩa VI fixture không dấu từ bàn phím AOSP và lưu. Room đọc
được đúng một thẻ, span, nguồn và cue [13.960, 16.046) ms khớp. Buộc đóng app,
mở lạnh trên cùng dữ liệu, mở thẻ Ôn và xác nhận một lần để Nghe lại đoạn gốc;
MediaSession PLAYING đầu tiên tại **13.960 ms**, đúng video. Không chấm thẻ,
không làm thay đổi lịch, không phải phép ngày 2 hoặc nghiên cứu 5 người.

**Chưa chốt cue này cho buổi có phụ đề song ngữ.** VI hiển thị ở cue EN đầu
không cùng nghĩa. Từ các cue đã parse trong Room, cue VI được chọn là
[13.620, 15.444), chồng 1.484 ms với EN, đúng quy tắc chồng thời gian hiện
tại. Dữ liệu Room không đủ quy nguyên nhân cho nguồn hay parser; không lưu
TTML thô, không sửa theo một video. Cần chốt cue/bài có lời đối chiếu phù hợp
hoặc có cấu hình EN-only thống nhất đã xác minh trước khi lấy mốc của người
học. Không dùng kết quả AVD để điền phiếu thời gian. AVD đã dọn.
