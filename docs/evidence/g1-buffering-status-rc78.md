# G1: báo rõ khi player đang đệm

Ở lượt Stanford cũ trên [đúng APK CI #78](learner-stanford-en-only-rc78.md), giữa lúc mở bài và phát, vùng hình chưa cho biết đang đệm. [Lượt trace live](g1-live-startup-trace-rc78.md) không tái hiện thời gian đợi cũ; [đối chứng TLS](g1-startup-attribution-rc78.md) cho thấy Media3 có thể đang đệm sau khi đã nhận header, nếu body hình hoặc tiếng đến chậm.

**Sửa cục bộ ở `bca4e8e`, từ mã ứng viên `fdb568e`.** Màn Xem/Học đọc một snapshot của Media3: dòng “Đang đệm video…” chỉ hiện cho bài đang hiển thị khi player thực sự BUFFERING, có yêu cầu phát, không bị chặn phát và chưa có lỗi. Live region là Polite. Lỗi media có ưu tiên; không đổi cơ chế chọn luồng, timeout, làm mới link hoặc retry.

| Ca trên AOSP API 36 riêng | Kết quả |
|---|---|
| Mã ứng viên gốc, origin TLS localhost giữ body sau prefix | Media3 BUFFERING với yêu cầu phát, thiếu nhãn; assertion mới fail đúng điều kiện. |
| Bản sửa, cùng origin | Có nhãn và Polite; pause làm ẩn, play làm hiện lại. Khi body được nhả, player PLAYING và chọn track tiếng; nhãn ẩn, chỉ một GET. |
| Bản sửa, nguồn HTTP 403 | Hiện lỗi từ chối của media, không còn nhãn đệm, chỉ một GET. |
| Bộ kiểm `player-errors` ở commit sửa | 7/7 đạt, gồm làm mới link, nguồn từ chối, quiz, offline và về đoạn từ thẻ. |
| Bản sao hoàn tác rồi lặp ca TLS | Cả ba tệp được khôi phục khớp từng byte. Assertion nhãn đỏ trở lại như baseline. |

Đã dọn AVD riêng. Đây là cải thiện cách báo trạng thái, không phải đo app đã mở nhanh hơn hay xác định nguyên nhân lượt Stanford khoảng 78 giây. Chỉ chứng minh semantics Polite, chưa đo lời đọc TalkBack. Không thay APK CI, trạng thái PR, bằng chứng khóa/loa Pad hoặc nghiên cứu 5 người.

SHA-256 của biên bản tổng hợp cục bộ `VERIFICATION.txt`: `288b8b4531bf04c864a4ff9874ebc8b7c221c3c1d4a2434be3a92cc62ba772ca`.
