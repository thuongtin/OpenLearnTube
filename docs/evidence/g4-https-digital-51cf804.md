# G4: từ tải gói HTTPS tới phát âm thanh, hình và học ngoại tuyến

Dùng đúng [APK app CI](https://github.com/thuongtin/OpenLearnTube/actions/runs/47683442891/artifacts/16002153174) và [APK instrumentation cùng run](https://github.com/thuongtin/OpenLearnTube/actions/runs/47683442891/artifacts/16001864166) của mã app `51cf804`. Kiểm SHA-256 của cả hai **sau khi cài**. Hai phiên dùng AOSP API 36 arm64 riêng, không có GMS.

Cả hai phiên bắt đầu dữ liệu trống. Test chuyển đầu vào sang fixture HTTPS cố định của dự án, sau đó dùng nút UI để nạp lời và tải **audio** và **video có tiếng**, không seed file gói. Mỗi gói có 3 cue EN và 3 cue VI. Media tải xuống khớp byte với blob Git đã ghim và digest trong manifest: 42.554 byte audio và 237.943 byte video. Sau tải, bật chế độ máy bay, tắt Wi-Fi và dữ liệu di động, dừng app rồi mở gói từ Thư viện.

| Gói được mở qua UI | Vị trí quan sát khi phát | Tín hiệu UID khớp file nguồn | Timestamp trình chiếu video mới |
| --- | ---: | --- | ---: |
| Video có tiếng, phiên 1 | 1.695–7.699 ms | 4 cửa sổ, tương quan cao nhất 0,99557 | 96 |
| Chỉ âm thanh, phiên 2 | 0–5.956 ms | 6 cửa sổ, tương quan cao nhất 0,99739 | 0 |

Capture số 48 kHz PCM chỉ lọc đúng UID app, không thu micro. Tín hiệu chuẩn giải mã từ chính blob đã đối chiếu; mức trước phát và cuối sau pause đều bằng 0. Ca im lặng và nhiễu không có cửa sổ đạt. Quy trình điều khiển AVD phiên 1 không tìm thấy nút Thư viện sau khi đo video, nên không ghi tiếng của gói audio ở phiên đó. Phiên 2 dựng lại hai gói từ fixture, chỉ thu audio, không đo lại video.

Cũng trong phiên 2, sau mở lạnh ở chế độ máy bay: cả hai gói phát từ file, tua và tra được; lưu rồi chấm một thẻ, làm quiz sai rồi đúng mà lịch ôn không đổi. Bộ đếm UID trong pha học tăng 0 byte gửi/nhận. Hai AVD đã dọn. Đây không phải video tải từ YouTube, phép đo loa hoặc máy Pad; không thay nghiệm thu máy thật hay nghiên cứu người học.
