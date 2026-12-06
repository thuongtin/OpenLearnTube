# G4: hủy gói đang tải khi rời bài

**Lỗi đã tái hiện và sửa trên AVD API 36.** Khi rời sang Thư viện trong lúc tải, nút Hủy tải biến mất dù file tạm vẫn còn và lượt tải vẫn chạy. Bản sửa giữ tên và loại gói của bài đã bắt đầu tải, hiển thị tiến độ và nút hủy cả ở Thư viện và khi trình phát đang mở bài khác không có lời. Trạng thái hoàn tất vẫn chỉ hiện thông báo, không cho hủy một gói đã đến pha commit.

| Ca | Kết quả |
|---|---|
| Trước sửa | Origin HTTPS đã cấp 8.192/42.554 byte. File staging và tiến độ 8 KiB hiện trong bài đang tải. Chạm sang Thư viện: không có nút Hủy tải. Test fail đúng tại đó. |
| Sau sửa | Thư viện thấy đúng tên gói, 8 KiB và nút hủy. Mở bài khác không có EN/VI vẫn thấy gói cũ và nút hủy. Hủy từ Thư viện: origin xác nhận app đóng kết nối, dọn file tạm, không tạo hàng Room audio. Gói video cũ, thẻ và lịch giữ nguyên. Nút tải lại nhận đủ 42.554 byte khớp hash. Mở lạnh ở chế độ máy bay với 2 gói: mở file cục bộ, tua/tra được, dữ liệu cũ nguyên vẹn. |
| Pha hoàn tất | Phép riêng giữ một kết thúc tải thật đủ lâu để quan sát: không có nút hủy, có thông báo đang hoàn tất, sau đó gói dùng được và không còn staging. |

Một lượt với mã ứng viên trước sửa, một lượt với bản sửa (3/3 pha JUnit), và một lượt riêng cho pha hoàn tất trên AVD mới (1/1). Dùng nội dung mẫu của repo và HTTPS loopback; checkpoint học và tải dùng Room/chức năng thật. Không gọi YouTube, không chạm Pad, không thay bằng chứng thiết bị thật hoặc nghiên cứu người học. Bản sửa trong nhánh cục bộ có nền ứng viên PR #76, chưa phải APK CI hay bản main.
