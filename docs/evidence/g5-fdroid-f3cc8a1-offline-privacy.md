# G5: nội dung học trong log của payload F-Droid tích hợp

**Không tìm thấy 7 dấu hiệu nội dung học trong 841 bản ghi của UID ứng dụng.**
Bản dựng từ HEAD PR #93 `83be045a`, cùng mã ứng dụng với snapshot tích hợp
`f3cc8a1`. SHA-256 APK unsigned: `60b52656bb1d19313afc65cc0061dbbe2748b98191937a1457fb291c61363176`. Một khóa dùng một lần chỉ để cài
trên AOSP API 36. Băm 452 mục ZIP ngoài META-INF cho kết quả không đổi;
SHA-256 APK cài khớp bản ký thử. Android từ chối `run-as` vì app không có debug.

Trong một phiên dùng dữ liệu giả và không có mạng mặc định lúc bắt đầu lẫn
kết thúc: mở bài mẫu, tra EN→VI, mở rộng từ thành cụm, nhập nghĩa riêng rồi
lưu đúng một thẻ và chấm Nhớ một lần. Đã thấy cả kết quả sai và đúng của quiz,
lọc khớp và không khớp. Sau mở lạnh, bộ đếm vẫn **0 đến hạn / 1 lượt ôn /
1 thẻ mới**; lọc thấy thẻ và mở nguồn, MediaSession xác nhận vị trí tạm dừng
**3.161 ms**, trong câu [3.000, 6.000) ms.

Bộ dò lọc UID và cửa sổ 273,942 giây, 2 đối chứng trình phát thuộc đúng hai
tiến trình của app. Không khớp từ, cụm, câu, nghĩa từ điển, nghĩa tự nhập,
đáp án sai và chuỗi lọc. Đối chứng bộ dò kiểm UTF-16, percent encoding, UID
khác và mốc giờ ngoài cửa sổ. Biên bản tổng hợp SHA-256: `20f272bab97acf3de43b8e9cbab242ee0ff122c8e2c2739a6662fb8f3bab8aa3`.
Không đưa log thô, ảnh, APK hoặc khóa lên repo. AVD và khóa dùng một lần đã dọn.

Phép này chỉ kiểm log của UID app trong luồng ngoại tuyến trên AOSP. Không đo
log của IME/TTS, kết nối trực tuyến, bản cài trên Pad hoặc buổi học có người thật.
