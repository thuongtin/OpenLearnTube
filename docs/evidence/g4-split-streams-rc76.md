# G4: gói video có tiếng từ hai stream riêng

**Đạt trên ba AVD AOSP API 36 mới.** Mã production lấy từ ứng viên `c6b0576`; APK debug build riêng với lớp fixture chỉ dùng trong lab, không phải APK CI. Trước phép thử này, gói video muxed và gói chỉ tiếng đã được kiểm riêng; hai kết quả đó không xác minh nhánh phát video ghép thêm một nguồn audio.

| Bước | Kết quả xác minh |
|---|---|
| Tải từ UI thật | Hai origin HTTPS loopback chỉ cấp metadata nguồn cho ca kiểm. Một GET cho video H.264 chỉ có hình (194.139 byte) và hai GET cho audio AAC (42.554 byte): một cho tệp tiếng đi kèm video, một cho gói chỉ tiếng. Bytes trên đĩa khớp fixture; kiểm lại track của từng tệp và cờ split của từng gói. |
| Mở lạnh, học khi mất mạng | Dừng app, bật chế độ máy bay, kiểm không có mạng mặc định. Gói chỉ tiếng chọn audio, không có video; gói ghép chọn cả hai track từ tệp cục bộ. Playhead trong cue 3.000–6.000 ms tiến 3.018 → 3.190, 3.000 → 3.175 và 3.060 → 3.239 ms. Hiện EN/VI đúng câu mẫu, tra nghĩa tiếng Việt, lưu thẻ rồi chấm Nhớ. |
| Bỏ riêng tệp tiếng của gói ghép | UI báo gói hỏng và tắt nút Học gói; gói chỉ tiếng vẫn sẵn sàng, thẻ và lịch ôn giữ nguyên. |

Mỗi AVD chạy hai pha JUnit riêng (tải, mở lạnh và học), cả hai pha đều đạt ở mỗi lượt. Ba AVD và chứng chỉ TLS tạm của lab đã được dọn. Không đổi `app/src/main`, Gradle hay cấu hình CI. Kết quả này không đo tín hiệu ra loa, không gọi YouTube, không chạm Pad, không thay bằng chứng CI hoặc nghiên cứu người học.

Runner hồi quy được lưu cục bộ ở `9b6432b`. Đối chứng Bash 3.2 dùng ADB giả: trước sửa, mode lạ vẫn gọi truy vấn định danh; sau sửa, từ chối trước ADB (mã 64), còn mode hợp lệ vẫn kiểm định danh AVD. Dùng AVD API 36 mới dành riêng cho test, JDK và SDK theo README, có `ffmpeg` trong PATH. Chỉ định đúng tên và serial của AVD riêng:

```bash
OLT_DISPOSABLE_AVD=YOUR_TEST_AVD tools/partial-transfer-avd.sh emulator-PORT split-streams
```

Runner sinh tệp video-only từ bài mẫu của repo, không thêm media vào mã nguồn. Gỡ bỏ AVD riêng sau khi lưu kết quả; không dùng emulator có dữ liệu cần giữ.
