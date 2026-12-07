# G5 trên Xiaomi Pad Mini: tiêu điểm TalkBack ở trang chủ

**Một lần vuốt tay trên màn hình chính chuyển tiêu điểm trợ năng từ “Hôm nay” sang “Tìm”.** Kết quả chỉ xác nhận một bước điều hướng trên trang chủ Field QA. Không có phép chọn câu, tra nghĩa hay lưu thẻ bằng TalkBack trên Pad.

| Phiên trên Pad, 08/12/2026 | Quan sát | Giới hạn |
|---|---|---|
| Màn hình ảo Mika | TalkBack đã bật và hệ thống liệt kê TouchExplorer trên màn ảo. Ở hai lần đọc ngay trước và sau thao tác chạm dò, mỗi lần có 36 node hiển thị của Field QA nhưng không node nào mang tiêu điểm trợ năng. | Đây là hai lần đọc cây, không phải quan sát liên tục. Cửa sổ có focus không có nghĩa một mục trong cửa sổ đã nhận tiêu điểm TalkBack. |
| Màn chính, thao tác từ xa | Khi mở Field QA, một node mang tiêu điểm trợ năng và có nhãn “Hôm nay”. Sau chạm dò rồi vuốt phải gửi từ xa đến đúng màn, tiêu điểm vẫn ở mục đó. Không ghi nhận sự kiện focus hay hover trong hai cửa sổ quan sát đã lọc. | Chưa xác minh đường gửi cử chỉ này kích hoạt điều hướng TalkBack. Không dùng kết quả để kết luận về vuốt tay. |
| Màn chính, một lần vuốt tay | Trước khi vuốt, cây trợ năng cho thấy “Hôm nay” có tiêu điểm. Trong cửa sổ quan sát có đúng một sự kiện **nhận** tiêu điểm trợ năng của Field QA, khớp với lần đọc cây sau vuốt: “Tìm” có tiêu điểm. Số cử chỉ ADB trong cửa sổ là 0. | Đây là chuyển tiêu điểm, không phải kích hoạt mục “Tìm”, không phải xác nhận có tiếng phát qua loa. |

**Hoàn nguyên:** sau mỗi phiên đã tắt lại TalkBack, kiểm chế độ khám phá bằng chạm đã tắt, ba dịch vụ trợ năng khớp ban đầu theo tên thành phần chuẩn hóa. Phím tắt, cỡ chữ và hash ba APK không đổi. Đã dọn tác vụ Field QA và công cụ tạm của phiên, trở về màn hình chính của hệ thống. Không có dữ liệu bài học mới.

**G5 trên Pad vẫn mở.** Chưa đo luồng chọn câu → tra nghĩa → lưu thẻ bằng TalkBack và chưa đo khi ứng dụng mất/lấy lại Android audio focus. Ba phiên cũng không phải nghiên cứu người dùng. Khác biệt giữa các đường nhập không xác định nguyên nhân ở ứng dụng hay hệ điều hành.

## Kết quả AVD riêng

Trên [AVD API 36, TalkBack ở cỡ chữ 200%](handoff-30fa5ee.md), chạm đúp từ mở bảng tra với tiêu điểm ở đầu mục; hai lần vuốt phải tới câu gốc rồi nghĩa đang chọn. Mở lại bảng, nhập nghĩa và lưu tạo đúng một thẻ. Đây là phép trên AVD, không thay các bước chưa đo trên Pad.
