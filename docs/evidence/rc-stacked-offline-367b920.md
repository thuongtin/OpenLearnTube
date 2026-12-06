# Ứng viên cục bộ: học offline sau khi ghép ba bản sửa

Ngày 06/12/2026 (Asia/Ho_Chi_Minh). Commit cục bộ `367b920c4be7d0b0110694137c0d139f8d3127e3`: sửa kết quả tìm kiếm còn sót, ghi nguồn từ điển ngoại tuyến và dừng xác minh gói khi hủy. Khác APK trên GitHub PR #71. Debug APK build sạch có SHA-256 `eee31ec62467a8b94c4abb1b6a347ba5aed21559f4bd191aaf7ac528c7661364`; đọc lại từ hai AVD API 36 khớp đúng file build.

- Kiểm 17/17 ca nguồn, Share, ghi nguồn từ điển, hủy xác minh và tính toàn vẹn của gói. Unit test: 24 đạt, một live test chủ động bỏ qua.
- HTTPS fixture của dự án: tải audio và video có tiếng từ nút UI; có ba cue EN và ba cue VI. Khi mở lạnh ở chế độ máy bay, cả hai mở từ file với track tương ứng, phát tiến, tua và tra từ. Lưu, chấm và quiz thành công; quiz không đổi lịch. Với mạng bật lại, ca học từ gói vẫn có 0 packet đi từ riêng UID app qua IPv4/IPv6; đối chứng khi tải có 307 packet.
- Gói mất tệp audio không bật nút học. Gỡ gói lỗi không mất thẻ hoặc lịch ôn. p95 của 30 lượt hiện bảng nghĩa trên AVD là 242,640 ms, không thay đo trên máy tham chiếu.
- Build thử F-Droid từ đúng commit qua lint và scan: APK unsigned SHA-256 `26a2ee5eb32e0e42d9151714fb909a40d6231ed7b00142bc94605296f8dbd030`. Không ký hay phát hành. Hai AVD đã dọn.
- Bằng chứng YouTube live hiện thuộc APK `be28986`; chưa đo lại trên APK mới. Chưa có CI/review của commit cục bộ, không chạm Pad và chưa thử người học.
