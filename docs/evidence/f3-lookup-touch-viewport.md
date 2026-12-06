# F3: vùng chạm của nút mở rộng cụm trong bộ kiểm giữ bản nháp

## Tại sao sửa bộ kiểm

[CI API 24 của PR #87, lần đầu](https://github.com/thuongtin/OpenLearnTube/actions/runs/47650625427/job/146087003808) dừng trước khi chạm **Thêm từ trước**. Nút còn trong cây semantics, có bounds khác rỗng ngay sau cuộn nhưng tới lần kiểm kế tiếp thì bounds rỗng và không hiển thị. Ô nghĩa vẫn có focus. [Lần chạy lại trên cùng SHA](https://github.com/thuongtin/OpenLearnTube/actions/runs/47650625427/job/146088308304) đạt 53/53. Số đo IME thuộc Activity, không phải cửa sổ dialog; log đó không kết luận nguyên nhân tự phát.

Bộ kiểm tra lại độ hiển thị và bounds ngay trước khi gửi input. Nếu nút bị khuất, bộ kiểm có tối đa hai lần đưa nút về vùng nhìn thấy trước khi chạm; nó không gửi lại một cú chạm đã dispatch. Vẫn cần nút có kích thước thực, đúng action và đang bật; vẫn chạm thật đúng một lần, chờ tra cụm chuyển sang pending, kiểm nghĩa đã sửa hoặc đã xóa không bị ghi đè, rồi chạm lưu và đối chiếu từ/cụm cùng câu, đoạn và nghĩa trong Room. Chỉ đổi mã Android instrumentation, không đổi hành vi app.

## Đối chứng trên AVD

Fixture cục bộ, Android 35 arm64, offline. Cùng APK ứng dụng được cài và đối SHA-256 các lượt. Ở 320×360 dp, font 200%, đối chứng cục bộ chủ động cuộn vùng tra sau lần lộ nút ban đầu, chờ nút bị khuất rồi trả quyền điều khiển cho bài test. Can thiệp này không có trong mã PR.

- Baseline trên `5191a5a`: fail trước lần chạm vì nút không hiển thị; bounds đổi từ khác rỗng sang rỗng, ô nghĩa giữ focus.
- Sau sửa, cùng can thiệp: một lần đưa nút về vùng nhìn thấy, bounds khác rỗng, hoàn tất toàn bộ bài test (1/1).
- Không can thiệp, 640×1280 px ở 320 dpi và font 100%: 1/1 đạt, không cần cuộn phục hồi.
- Hoàn tác trên bản sao rồi lặp đối chứng: lại fail đúng ở bước kiểm vùng nhìn thấy. Cùng nút bị khuất nhưng trạng thái IME của Activity khác lần baseline.

Đây là đối chứng cho cách xử lý một nút đã bị cuộn khuất trên AVD. Nó không xác nhận nguyên nhân gốc của CI API 24, bug app trên Pad hoặc tiêu chí thời gian G2.
