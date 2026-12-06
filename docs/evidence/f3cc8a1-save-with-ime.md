# F3: lưu từ khi bàn phím còn mở

**Đạt một lượt trên AOSP API 36 ngoại tuyến.** Dùng đúng [APK debug CI của snapshot f3cc8a1](https://github.com/thuongtin/OpenLearnTube/actions/runs/47660401229/artifacts/15992655757). SHA-256 kiểm sau cài: `4cf70e085ecd3c041d135ca225489487031e02ff1635ed2d3b8aa6f43d636d12`.

| Bước | Kết quả |
| --- | --- |
| Mở bài mẫu EN/VI rồi tra và nhập nghĩa | Player tạm dừng tại 3.185 ms, trong câu [3.000, 6.000) ms. AVD không có mạng mặc định. |
| Chạm nút Lưu từ và câu một lần | Hai lần quan sát ngay trước thao tác đều thấy bàn phím mở và nút ở cùng vị trí. Chạm theo tọa độ; không ẩn bàn phím hoặc gọi hành động ngữ nghĩa. |
| Mở lạnh trong khi vẫn ngoại tuyến | Còn đúng 1 thẻ đến hạn, 0 lượt ôn, 1 thẻ mới. Nghĩa vừa nhập và câu gốc đều khớp. |

Phép này không tái hiện thao tác lúc bàn phím đang chuyển động, không đo chữ 200% hoặc TalkBack, không xác nhận Pad hay nghiên cứu với người học. Không sửa mã ứng dụng. AVD riêng đã dọn.

SHA-256 của biên bản tổng hợp bốn bước: `c6de44ea5bf20931366962f0dfc24c254f5d73502681c39649d5c5592e310a0c`. Chỉ đưa kết quả tổng hợp vào repo.
