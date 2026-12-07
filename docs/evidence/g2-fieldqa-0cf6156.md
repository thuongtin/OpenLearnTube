# G2: tra nghĩa trên AVD sau bản sửa focus

**Cả hai lượt đo chính thức trên AVD đều vượt mốc p95 300 ms. G2 trên Pad vẫn mở.** Bộ Field QA dùng mã ứng dụng từ `0cf6156`, đóng gói riêng với học liệu hiệu chuẩn; đây không phải [cặp APK alpha](handoff-30fa5ee.md).

## Tiền kiểm: nghĩa và vị trí phát

Trên AVD AOSP ARM64 API 36 ngoại tuyến, chạm lần lượt 30 từ trên màn Học cho đúng **30/30 nghĩa đầu** của phiếu, không cần cuộn trong bảng tra. Với câu hiệu chuẩn từ 3.000 đến 6.000 ms, *Nghe một lần* dừng theo đồng hồ player ở 6.023 ms (+23 ms); *Lặp câu* có hai lần quay về gần đầu câu. Các kết quả này kiểm tra học liệu và thao tác. Chúng không đo thời gian đến pixel hay sai số âm thanh phát ra loa.

## Độ trễ chính thức trên cùng APK Field QA

Mỗi lượt gồm 30 lần chạm, đều thấy đúng 30/30 nghĩa. Tính từ ngay trước khi bộ kiểm thử gửi chạm; sau khi tìm thấy nghĩa trong cây semantics, bộ kiểm thử yêu cầu thêm một frame rồi mới kết thúc. Các p95 theo cột là thống kê độc lập.

| Lượt trên AVD | p95 tới semantics | p95 tới callback frame bổ sung | p95 tới khi lệnh kiểm thử kết thúc | Số lần kết thúc sau 300 ms |
|---|---:|---:|---:|---:|
| Không trace | 303,872 ms | 357,182 ms | **357,246 ms** | 9/30 |
| Có trace scheduler | 333,174 ms | 363,238 ms | **365,707 ms** | 9/30 |

Ngay cả p95 tại mốc semantics cũng đã vượt ngưỡng ở cả hai lượt. Semantics và callback không xác nhận thời điểm pixel hiện trên màn hình.

## Chẩn đoán riêng, không thay kết quả chính thức

Một lượt 30 từ trên **APK khác**, có thêm dấu đo: thời gian trong `Dictionary.lookup` có trung vị 0,232 ms, p95 21,700 ms. Từ lúc công bố kết quả tới khi Compose chạy `SideEffect` có nghĩa, trung vị là 53,139 ms; từ đó tới khi test quan sát được nghĩa trong semantics, trung vị là 138,632 ms. Trong khoảng sau, tỷ lệ thời gian trùng `Espresso.onIdle` có trung vị 97,95%: đây là thời gian chờ đồng bộ có thể bao gồm công việc UI, không phải thời gian CPU của test. Không cộng các trung vị, không coi SideEffect là pixel và không quy phần chậm cho từ điển, UI hay bản sửa focus.

**Để chốt G2:** trên Pad, đo 30 từ từ lúc nhấc ngón đến khung hình đầu có nghĩa đọc được, p95 ≤300 ms, có xét sai số đo. Đo riêng âm thanh tua/lặp thực so với tín hiệu chuẩn, sai số ≤250 ms. Chưa thực hiện hai phép này; giữ nguyên ngưỡng.
