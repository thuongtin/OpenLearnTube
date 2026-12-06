# G4: đầu ra số của hai gói offline trên APK tích hợp

**Đo đạt trên AOSP API 36 ARM64, không phải đầu ra ở loa.** Cài đúng [APK CI snapshot b9b5b3d](integrated-main-b9b5b3d.md) và xác minh SHA-256 sau cài. Trình chạy dành riêng cho AVD không GMS. Bật máy bay, tắt Wi-Fi/dữ liệu di động; dùng UI tải hai gói từ asset mẫu của dự án. Sau dừng riêng tiến trình app, vào Thư viện và mở từng hàng gói. Tệp tham chiếu đọc từ từng gói giữ nguyên byte của asset trong APK. Không gọi YouTube; phép tải HTTPS và học ngoại tuyến đã có biên bản riêng.

Thu qua `AudioPlaybackCaptureConfiguration` khớp duy nhất UID OpenLearnTube, 48 kHz PCM16 mono, 50 giây mỗi lượt. Không tạo phiên ghi màn hình hay dùng mic. So PCM chuyển về 16 kHz với audio giải mã từ chính file của gói: các cửa sổ tương quan ≥0,83 phải cùng độ lệch trong ±30 ms; yêu cầu tối thiểu bốn cửa sổ. Đối chứng trước khi phát: 0 cửa sổ khớp, RMS 0. Đối chứng chèn bản nguồn nguyên vẹn nhận đủ sáu cửa sổ mỗi loại; đối chứng im lặng và nhiễu đều bị loại.

| Gói | Playhead quan sát khi phát | Tín hiệu âm thanh | Khung hình app |
|---|---:|---|---:|
| Chỉ âm thanh | 524–6.447 ms | 5 cửa sổ khớp, tương quan tốt nhất 0,99998 | 0 |
| Video có tiếng, bấm Phát lại từ đầu | 0–5.910 ms | 6 cửa sổ khớp, tương quan tốt nhất 0,99515 | 91 mốc trình chiếu mới |

RMS trước phát và ở đuôi sau pause bằng 0 trong cả hai lượt. Hai gói có cùng lời nên không dùng waveform để phân biệt gói; chọn theo đúng hàng UI, đối chiếu file của từng gói, track renderer và khung hình mới của SurfaceFlinger. Mở gói video lần đầu tiếp tục ở gần cuối bài và kết thúc tại 9.000 ms, không đủ mức tiến playhead mà phép đo đặt ra; giữ lượt đó riêng, rồi bấm Phát lại trên **cùng** gói để đo từ đầu.

Đã dọn AVD. Chỉ đưa kết quả tổng hợp vào Git. Không đo loa, đồng bộ A/V theo tín hiệu vật lý, Pad hoặc người học; không đổi kết luận các gate tương ứng.
