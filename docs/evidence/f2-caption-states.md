# F2: lời EN tự sinh, track thiếu và lỗi tải lời

**Đạt trên AVD API 36 với fixture.** Bốn mã thử mở qua giao diện Tìm hoặc Thư viện. Trong bản sao debug dành cho phép thử, chỉ bước resolve video trả catalog fixture cố định: media/TTML của dự án, cờ ngôn ngữ và tự sinh đã biết. Đường nạp lời theo nhu cầu, parser TTML, Media3, UI và Room đều của ứng dụng. AVD không có mạng ngoài; lỗi HTTP bên dưới đến từ HTTPS loopback riêng. Không gọi YouTube. Nhãn “tự sinh” xác nhận UI dùng metadata, không có mô hình ASR tạo ra TTML của fixture.

| Ca | Bảng học và media | Sau khi dừng tiến trình, mở từ Bài đánh dấu |
|---|---|---|
| EN tự sinh, không có VI | Nhãn “EN · tự sinh”; chạm “Can you pick up my ticket?” hiện từ **ticket** và bật “Nghe một lần”. Không có nút VI hay câu dịch. Đang phát 3018 → 3209 ms. | Đúng ID, cả track hình/tiếng được chọn, 3854 → 4040 ms. |
| Chỉ có VI | Parser nạp VI, EN null. Bảng báo không có lời EN; không dùng VI làm câu EN và không hiện nút câu rỗng. Đang phát 60 → 292 ms. | Đúng ID, đang phát 998 → 1189 ms. |
| Không có track lời | Cùng trạng thái thiếu EN, không bịa lời. Đang phát 539 → 737 ms. | Đúng ID, đang phát 1393 → 1579 ms. |
| Có track EN nhưng GET trả 404 | Trên baseline `9af13f1` thấy nhãn thiếu EN; sau sửa chỉ báo “Chưa tải được lời EN”, không nói video thiếu track. Player vẫn phát 615 → 806 ms. | Không lặp ca đánh dấu; ba ca trên đã kiểm đường lưu/mở. |

Sau mỗi lần bấm “Đánh dấu bài”, nút đổi thành “Bỏ đánh dấu bài”. Một lần force-stop ngăn dùng lại video từ RAM; lần mở lạnh chọn ba **hàng đánh dấu** theo đúng tiêu đề, không chọn hàng lịch sử. Mốc trong bảng là hai lần đọc playhead khi player đang phát, không phải sai số tua hay bằng chứng nghe qua loa.

**ASR và riêng tư:** phép thử offline, UID ứng dụng không có quyền ghi âm; instrumentation quan sát intent mở giao diện nhận dạng giọng nói, không chặn hay thay thế nó. Mã production không có đường gọi SpeechRecognizer hoặc dịch thay thế. Đây không phải phép đo bắt mọi gói tin hay kiểm dịch vụ nhận dạng của thiết bị thật.

Tái lập từ checkout sạch: `OLT_DISPOSABLE_AVD=<tên-AVD-mới> tools/partial-transfer-avd.sh emulator-<cổng> caption-states`. Catalog và CA chỉ đi vào bản sao debug ở thư mục tạm. Không thay đổi Pad, AVD G6, giờ máy hoặc nguồn live.
