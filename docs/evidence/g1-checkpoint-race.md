# F1: checkpoint cũ ghi đè mốc mở lại
PR #19 chỉ sửa tài liệu, nhưng [CI API 35 lần đầu](https://github.com/thuongtin/OpenLearnTube/actions/runs/47510895541/job/145646460892) phát hiện hai ca giữ nhầm mốc Room: yêu cầu mở câu 3.200 ms nhưng hàng vẫn 6.200 ms; bài đã kết thúc, xóa lịch sử và mở lại nhưng hàng lên 9.010 ms. Không coi hai assertion là lỗi runner rồi chạy lại để lấy xanh.

Trước sửa, ViewModel lưu lịch sử mới và phụ đề trong các lệnh Room suspend, sau đó mới đổi player. Trong khoảng đó, vòng checkpoint của dịch vụ có thể lấy vị trí từ phiên cũ và UPDATE đè hàng mới. Điều này đặc biệt dễ thấy khi mở lại cùng ID, kể cả khi người dùng đã đưa mốc câu cụ thể. Vị trí player và Room có thể tạm bất nhất.

Bản sửa đồng bộ checkpoint với đoạn chuyển đang sửa lịch sử và gọi Media3. Một checkpoint đã bắt đầu phải kết thúc trước khi lấy vị trí mới; các tick đi ngang đoạn chuyển bỏ qua lần ghi cũ, không chặn vòng điều khiển player để chờ khóa. Mốc câu chỉ định, ưu tiên mốc phiên cùng ID chưa kết thúc và cách tìm gói không đổi. Không sửa schema Room.

| Cùng fixture, AVD API 36 ngoại tuyến | Vị trí được yêu cầu | Hàng Room ngay sau mở lại | Số lần ghi đè được audit |
|---|---:|---:|---:|
| Main e83d7ae trước sửa | 3.200 ms | 6.200 ms | 1 |
| Có barrier | 3.200 ms | 3.200 ms | 0 |

Test giữ lệnh ghi fixture lâu hơn tick 750 ms bằng trigger chỉ nằm trong DB riêng của AVD. Trigger audit ghi lại lần chuyển sai 3.200 → 6.200 ms, kể cả nếu tick sau kịp sửa. Khoảng kiểm giữ thao tác 4.806 ms trước sửa và 1.470 ms sau sửa; cả hai vượt điều kiện tiền kiểm 750 ms. Chạy ba ca ActiveResumeTest cùng SessionTest: 6 test local thực thi đạt, 3 ca opt-in không chạy. Không sửa dữ liệu người học, không kiểm Pad hoặc YouTube ở phép này.
