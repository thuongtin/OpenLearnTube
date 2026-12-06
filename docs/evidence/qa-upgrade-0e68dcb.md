# G4/G5: cập nhật thử bản QA cùng chữ ký tại cây mã 0e68dcb

**Đạt mô phỏng nâng cấp trong AVD, chưa cài Pad.** Ứng viên QA dùng mã ứng dụng `0e68dcb`, chỉ đổi suffix định danh app và nhãn launcher. Đây là build QA cục bộ, không phải [APK CI dùng cho YouTube live](live-ted-0e68dcb.md) hay bản chính. Chỉ đối chiếu 11/11 tệp asset trùng byte với APK CI; không gán kết quả YouTube live sang bản QA.

| Phép đo AOSP API 36 riêng, bật chế độ máy bay | Kết quả |
| --- | --- |
| Trước cập nhật | Dùng bản QA cũ đã lưu. Tạo đánh dấu và hai gói bằng UI; thêm một thẻ, một lịch ôn và một sự kiện ôn giả trước khi chụp baseline. |
| Cập nhật và mở lạnh | Cùng package, versionCode và chữ ký; UID và thời điểm cài lần đầu không đổi. So sánh đủ 8 bảng Room, lịch sử và checksum tệp hai gói: khớp trước/sau. |
| Phát lại cả hai gói từ Thư viện | Gói audio: MediaSession từ 0 đến 812 ms. Gói video có tiếng: 545 đến 1.428 ms. Vẫn ở chế độ máy bay. Không đo tiếng loa. |

Đã dọn AVD. Không dùng dữ liệu cá nhân, không đọc hoặc cài app trên Pad, không chạm bản chính, không xuất APK hay khóa ký. Nghiệm thu thiết bị thật và nghiên cứu người học vẫn mở.


## G2: sẵn sàng chạy bộ đo, chưa có kết quả vật lý

Một APK Field QA riêng, khác APK nâng cấp ở trên, giữ nguyên mã xử lý sản phẩm và chỉ đổi package, nhãn và asset của bài mẫu. Bốn asset khớp bộ đã hiệu chuẩn; cả audio và video có 90/90 ô tone, 30 ô trong cue [3.000, 6.000) ms. Trên AOSP API 36 ngoại tuyến, nút Nghe một lần dừng playhead ở 6.027 ms, nút Lặp câu quay đầu hai lần và cả 30 nghĩa đã chốt xuất hiện. Không thu latency bảng nghĩa hoặc tín hiệu âm từ loa; chưa chấm p95 ≤300 ms hay sai lệch âm ≤250 ms trên Pad. APK, asset và log giữ cục bộ.
