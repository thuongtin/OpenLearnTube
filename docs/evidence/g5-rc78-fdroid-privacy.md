# G5: log ngoại tuyến trên payload F-Droid ứng viên #78

**Không thấy dấu hiệu nội dung học trong 673 bản ghi của UID ứng dụng qua hai tiến trình.**
F-Droid build cục bộ từ đúng HEAD `fdb568ec58f2a79a4067d527f9d2e33d467b02c2`;
APK unsigned SHA-256 `a1b6887588b8d81e98d93df28bf99d5bfa139ea5d01d7af7dd7ce5aa6318d631`.
Ký bằng khóa dùng một lần chỉ để cài trên AOSP API 36; hash của 452 mục ZIP ngoài
META-INF không đổi và SHA của APK đã cài khớp với bản ký thử. Android từ chối
`run-as` vì app không có debug.

Dùng UI bài mẫu để tra từ EN→VI, mở rộng thành cụm, nhập nghĩa fixture, lưu,
lật thẻ và chấm Nhớ. Quiz trả lời sai rồi đúng; lọc Thư viện có đối chứng không
khớp. Sau buộc đóng và mở lạnh, bộ đếm gần nhất vẫn **0 đến hạn / 1 lượt ôn /
1 thẻ mới**; tìm thấy lại thẻ bằng nghĩa tự nhập và Nghe nguồn mở đúng cue,
MediaSession ghi nhận tạm dừng tại **3.378 ms** thuộc cue [3.000, 6.000) ms.

Toàn phiên không có mạng mặc định. Đối chiếu UID trong từng bản ghi chỉ của app
trong 121,401 giây; 2 PID đã xác minh, 3 đối chứng trình phát phân bố ở cả hai.
Không khớp 7 dấu hiệu fixture (từ, cụm, câu, nghĩa từ điển, nghĩa tự nhập, câu
trả lời sai và chuỗi lọc). Bộ dò có đối chứng dương UTF-8/UTF-16 và percent
encoding; từ chối UID khác và loại timestamp ngoài cửa sổ. Chỉ giữ số liệu
tổng hợp; không giữ raw logcat. AVD và khóa ký thử đã dọn.

Kết quả giới hạn ở log của UID ứng dụng trong phiên ngoại tuyến này; không
đo IME/TTS, môi trường trực tuyến, Pad, thiết bị người học hoặc phát hành.
