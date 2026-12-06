# Tiền kiểm QA: cập nhật cùng chữ ký trước khi đo Pad

**Đạt cập nhật tại chỗ trên AVD API 36**, không gỡ app và không khôi phục bằng SAF. Đây là thử gói QA và dữ liệu thử, không phải cập nhật bản chính hoặc nghiệm thu trên Pad.

- Dùng bản QA cũ đã biết và ứng viên debug từ cây mã main `107fd5628a8535eaadfd7b0957e555d3c17ff906`; overlay cục bộ chỉ thêm hậu tố `.qa` và đổi nhãn. Cả hai APK trùng package, versionCode và certificate. Kiểm SHA ứng viên đang cài sau khi thay. [CI PR #89](https://github.com/thuongtin/OpenLearnTube/pull/89) kiểm package chính, không phải APK QA.
- Trước khi thay, UI tạo bài đánh dấu, lịch sử và hai gói học cục bộ. Thẻ, một trạng thái SM-2 và một sự kiện ôn được tạo bằng fixture tổng hợp trước khi chụp baseline, không đo thao tác chấm ôn trong phép thử này. Sau `adb install -r` và mở lạnh, UID và firstInstallTime giữ nguyên; Room schema 2, kiểm toàn vẹn và khóa ngoại đều đạt. 8 bảng trùng từng hàng: 1 bookmark, 1 thẻ, 2 track, 6 cue, 1 bài với checkpoint 9.000 ms, 2 gói, 1 trạng thái và 1 sự kiện. Cả bốn tệp trong hai gói giữ nguyên SHA-256.
- Trong chế độ máy bay, chọn từng hàng **Học gói** trong Thư viện. Sau phát lại, MediaSession ứng dụng tiến 0 → 873 ms với âm thanh và 452 → 1.367 ms với video có tiếng. Đây là playhead kỹ thuật, không xác nhận loa thực. Đã dọn AVD riêng; giữ biên bản và hai APK cục bộ, không công khai dữ liệu hoặc khóa ký.

Chưa đo G1 phát dài và khóa trên bản dự kiến, G2 bảng nghĩa và âm thanh vật lý, G4 tải cả hai gói qua UI trên Pad hoặc các mục người dùng còn mở của G5 và nghiên cứu. Không thay bằng chứng G6 kỹ thuật đã đo trên AVD hai ngày lịch.
