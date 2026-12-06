# F1/F2: giữ câu đang học khi lấy lại liên kết phát

Trên AOSP API 36 arm64 riêng, nguồn HTTPS loopback trả **HTTP 410** cho liên kết đầu. Bấm nút Học, chọn câu [3.000, 6.000) ms và bấm **Lấy liên kết phát mới**. Fixture chỉ thay bước phân giải URL; lỗi 410, phát và tua do Media3 thật. Không gọi YouTube hoặc Pad.

- Trước sửa, media mới phát được nhưng phiên mất cue; test dừng ở lỗi “Fresh media must retain the active learning cue” (cue sau đổi link là null). Hoàn tác trên bản sao tái hiện lỗi đó.
- Sau sửa, **Nghe một lần** dừng ở cùng biên cue; **Lặp câu** tua về đầu cùng cue ít nhất hai lần và vẫn phát. Mỗi ca có một GET đến URL hết hạn, đúng hai lần resolve tổng cộng (mở ban đầu và bấm lấy link), không gọi lại URL cũ.
- Bản sửa lấy cue và chế độ thuộc đúng MediaItem cũ ở lúc chuyển sang link mới. Chế độ quiz vẫn phát một lần theo biên của thẻ, không bị chuyển thành lặp.

Đây là phép phục hồi URL và hành vi câu với fixture AVD. Không chứng minh nguồn YouTube không bao giờ hết hạn hoặc nghiệm thu biên âm thanh trên Pad.
