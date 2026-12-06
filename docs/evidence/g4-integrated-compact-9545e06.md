# G4/G2: bản ghép 9545e06 trên cửa sổ 320×480 dp

**Bản APK debug cục bộ từ checkout sạch 9545e06.** Cây Git `663be402f1b30ac46a5bc9fa7c81a5178be2037e`, build bằng JDK 17 và Gradle offline từ cache phụ thuộc sẵn. Đây không phải APK CI, APK ký cài cho Pad hay bản phát hành. Kiểm trên AOSP API 36 ARM64, không GMS, mật độ 160 dpi và chữ 100%.

| Pha | Quan sát |
|---|---|
| Tải qua UI | Chọn một gói audio và một gói video có tiếng từ fixture HTTPS của dự án. Cả hai gói có EN/VI, mỗi track 3 cue. Đối chứng ghi 325 gói tin đi từ UID app. |
| Mở lạnh ở chế độ máy bay | Cả hai gói phát từ file, đúng track tiếng/hình, nhảy đến đúng câu và tra được nghĩa. Luồng video lưu thẻ rồi chấm Nhớ; quiz sai rồi đúng giữ nguyên lịch ôn. |
| Mở lạnh khi mạng bật | Cả hai gói vẫn học từ file; kiểm lại quiz không đổi lịch. Bộ đếm IPv4/IPv6 ghi 0 gói tin đi từ UID app trong pha này. |
| Gói thiếu file | Nút mở gói audio bị vô hiệu, gói video vẫn sẵn sàng. Xóa gói audio không xóa thẻ hay lịch ôn. |
| G2: nghĩa đầu | 30 từ khác nhau, từ chạm tới callback frame bảng nghĩa. Nghĩa đầu hiện không cần cuộn bảng; p95 hạng 29 là **211,026 ms**, mẫu lớn nhất 212,2 ms. |

5/5 pha UI đạt. Unit test: 30 đạt, 1 live test chủ động bỏ qua. Android lint: 0 lỗi, 5 cảnh báo. Hai APK khớp byte với bản kéo lại từ AVD; APK app SHA-256 `7cc46ed41fc4738a1525829b376f7d3a7b506b8a55e859264f0fcdae6b776586`, APK instrumentation SHA-256 `3c49231745dccf0e2f1c47665770b26aa7bfed1909012b61062763b3d78303a7`. AVD riêng đã dọn.

Đây là phép đo một lần trên bản ghép có sửa trạng thái đệm và câu ôn/quiz. Chưa thay phép đo trên Pad, số đo acoustic, YouTube live, CI/Devin hoặc nghiên cứu người học.
