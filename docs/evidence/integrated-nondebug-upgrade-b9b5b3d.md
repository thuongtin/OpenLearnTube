# OpenLearnTube: nâng cấp và quay về trên bản release không debuggable

**Đạt phép kỹ thuật trên AOSP API 36 với dữ liệu fixture.** Bản cũ là payload release `e4406da` từ PR #2; bản mới là APK F-Droid unsigned đã build từ đúng cây sản phẩm `b9b5b3d`, SHA-256 `0af0cc75d0467b8a112137805239aa16125eecfb3ca746e3b3593190a15df801`. Hai bản được ký **cùng khóa dùng một lần**, không phải khóa dự án. Đối chiếu 509 mục ZIP không phải chữ ký của từng bản: byte giống payload gốc. Package `org.openlearntube.android`, versionCode 1, không có cờ `DEBUGGABLE`.

| Mốc | Kết quả |
|---|---|
| Trước cập nhật | AVD không GMS, bật chế độ máy bay. Từ bài mẫu qua UI: lưu một thẻ, chấm Nhớ một lần, tạo một gói âm thanh và một gói video có tiếng. Cả hai hiện sẵn sàng, có lịch sử ở giây 3. |
| Cập nhật | `adb install --no-incremental --user 0 -r` thành công, appId giữ nguyên, APK cài được đối chiếu SHA-256 với bản đã ký lab. Mở lạnh: **0 đến hạn, 1 lượt ôn, 1 thẻ mới**; thẻ còn đúng từ, nghĩa và câu, lịch sử giữ mốc, danh sách hai gói không đổi. Mở từng gói khi máy bay: renderer chọn audio cho gói audio-only và audio+video cho gói video. |
| Quay lại bản cũ | Cài lại chính APK release cũ ký lab qua `-r` thành công, cùng appId. Mở lạnh vẫn thấy thống kê, thẻ và hai gói. Không gọi SAF, không xóa dữ liệu hay gỡ app trong chuỗi nâng cấp/quay lại. |

Hai bản cùng versionCode và cùng khóa lab, nên bằng chứng không áp dụng cho hạ versionCode, khóa khác, xuất/nhập dữ liệu thật hay cập nhật trên Pad. Đây là đối chiếu UI và renderer, không phải kiểm từng trường Room, hash từng file media hay đo loa. Phép lab đã dọn AVD và khóa tạm; không có APK ký khóa ổn định cho snapshot này, không phát hành hoặc đổi app trên Pad.

Xem [bàn giao snapshot](integrated-main-b9b5b3d.md) và [phép debug với đối chiếu tám bảng Room](rc78-same-signer-upgrade.md) để phân biệt hai bằng chứng.
