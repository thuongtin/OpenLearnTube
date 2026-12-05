# G4: không băm lại cùng gói khi cuộn trong Thư viện

**Đạt trên AVD API 36, cửa sổ 320 × 640, không có mạng.** Đây là lỗi đọc lặp trên gói mẫu đã lưu, không phải kết luận nguyên nhân của timeout recoveredAudioOffline trên CI.

Probe tạo một gói audio hợp lệ và 40 hàng lịch sử dùng một lần, mở Thư viện, đợi nút Học gói bật, cuộn đến đầu để xác minh hàng bị bỏ khỏi cây, rồi cuộn về gói. APK instrumentation ở hai lượt trùng SHA-256 6c0e136e4fe7c4d5deeb57edc5f5c61854328cd5dd33da0fd577f2d85b7bc0a1. Build debug local: baseline main b6a4192, ứng viên chỉ đổi cách giữ kết quả kiểm ở Thư viện và đọc dấu hiệu thay đổi file. Hai AVD riêng đã được dọn.

| Lượt | Sự kiện mở manifest/audio sau lần đầu | Sau cuộn ra/vào | JUnit |
|---|---|---|---|
| Baseline | 1 / 2 | 2 / 4 | Fail: manifest 1 → 2 |
| Ứng viên | 1 / 2 | 1 / 2 | 1/1 đạt |

Thông tin kích thước, tồn tại và thời gian sửa file chỉ dùng để nhận biết cần kiểm lại khi hàng xuất hiện. Nó không thay thế SHA-256 lúc mở bài. Đối chứng: làm hỏng file khi nút đang bật, chạm Học gói không mở player; cuộn ra/vào, gói hỏng bị vô hiệu. Khôi phục file gốc ngoài vùng xem rồi cuộn lại, gói bật và Media3 phát từ URI file với track audio được chọn.

Không đo độ trễ với gói lớn, xác suất timeout trên CI, YouTube live, loa hay thiết bị thật. Không thay trạng thái G4 trên Pad.
