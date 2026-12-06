# G4: tích hợp thanh tải ghim với ứng viên MVP

Tích hợp cục bộ bản sửa thanh tải từ PR #77 vào ứng viên chứa PR #76
(`c6b0576`) và các bước kiểm gói tách luồng. Giữ kiểm gói và phụ đề đã
lưu của ứng viên; không hợp nhất nhánh GitHub hoặc thay mã trên Pad.

| Bề mặt | Kết quả |
|---|---|
| AVD API 36, 1080 × 2400, chữ 200% | 3/3 pha. Tới cue 50 vẫn nhìn thấy và chạm được Hủy cho đúng gói ở mốc 8.192 byte; kết nối đóng, staging về 0. Tải lại 42.554 byte đúng SHA, mở lạnh hai gói khi không có mạng. |
| AVD API 36, 1080 × 830, chữ 200% | 3/3 pha trên cùng mã sản phẩm, bổ sung selector theo viewport cho test. Tới cue 50 vẫn hủy được; tải lại, đọc EN/VI và tra từ trong gói sau mở lạnh thành công, dữ liệu học cũ giữ nguyên. Hai lượt chuẩn bị trước đó lần lượt dừng vì locator phụ thuộc tiêu đề bị cuộn đi và chưa tìm nút tải lại khi danh sách giữ vị trí cũ. Không tính hai lượt này là đạt. |
| AVD API 36, gói video tách H.264/AAC | 2/2 pha. Tải đúng byte hai tệp, mở lạnh chọn cả hai track, tua theo câu, tra/lưu/ôn. Xóa riêng tệp tiếng của fixture làm gói ghép bị từ chối; gói audio độc lập và lịch ôn vẫn nguyên. |
| Đối chứng bản sao hoàn tác | Hash ba file gốc khớp; thêm lại riêng test viewport rồi chạy, nút Hủy biến mất tại cue 50 như trước sửa. |

Đây là nghiệm thu fixture trên AVD, không phải phép đo âm thanh nghe
được hay nghiệm thu trên Pad. APK CI của PR #77 không chứa toàn bộ cây
ứng viên này; giữ checksum và bằng chứng hai bề mặt riêng.
