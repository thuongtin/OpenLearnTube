# F3/G5: thứ tự lựa chọn nghĩa qua TalkBack

**Quan sát trước sửa.** Trên đúng APK CI `0e68dcb`, vuốt ngang một ngón ở cỡ chữ hệ thống 200% bỏ qua nghĩa thứ hai của **ticket** trong lượt đã kiểm. [Đối chứng trước](g5-talkback-sense-0e68dcb.md) chọn được nghĩa đó bằng cuộn hai ngón rồi chạm khám phá. Hai lần thử lại đường chuẩn bị với APK cũ trong phép kiểm này dừng trước bảng tra, lần lượt do chưa bật được chế độ Học và do hộp thoại quyền thông báo của TalkBack; không tính là lỗi điều hướng nghĩa.

**Thay đổi.** Giữ nghĩa đầu, nút chỉnh cụm, nút đọc và IPA. Đưa các lựa chọn nghĩa còn lại lên trước phần nguồn và ghi chú có thể xuống nhiều dòng. Nguồn và ghi chú vẫn đi theo nghĩa đang chọn, không đổi dữ liệu từ điển. Regression trong `LookupSenseUiTest` kiểm nghĩa thay thế nằm trước phần nguồn, đồng thời tiếp tục kiểm chọn, đổi metadata và lưu ngữ cảnh.

**Quan sát sau sửa.** Bản debug cục bộ SHA-256 `81a34ca0e7d43e810ecf23d1d1ed14cb1d0daea9797b53fc8b32eb9b2cb31999`, AVD ARM64 API 36 ngoại tuyến, TalkBack 16.0.0.738667889. Đã xác nhận trong MediaSession: bài mẫu dừng tại 3.048 ms, trong cue 3.000–6.000 ms. Sau khi mở từ, chỉ dùng vuốt ngang để đi từ nghĩa đầu qua các nút đến nghĩa thứ hai. Chạm đúp chọn nghĩa thứ hai; nghĩa mới bật, nghĩa trước tắt. Back trả tiêu điểm về **ticket** trong câu, MediaSession vẫn PAUSED ở 3.048 ms. Năm kiểm thử UI liên quan cũng đạt trên app này, trước khi thêm assertion thứ tự mới vào APK test.

Kết quả sau sửa áp dụng cho đúng fixture và cấu hình trên. Không thay phép TalkBack trên Pad, thử nghe bằng người thật, hoặc nghiên cứu người học. Không phát hành APK.
