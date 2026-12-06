# F1–F4: vòng học live trên đúng APK CI của PR #99

**Kết quả: đạt một luồng TED trực tiếp trên AOSP API 36, không GMS.** Đo ngày 06/12/2026 theo Asia/Ho_Chi_Minh. Không chạm Pad, không phát hành, không liên hệ người học.

- Dùng [APK CI](https://github.com/thuongtin/OpenLearnTube/actions/runs/47671116567/artifacts/15996727182) tại HEAD `04a4a9b473874beb6fbe6d62898c7acdc7fb695d`; SHA-256 file tải xuống và APK đã cài đều là `56df0f8f7eebefc1450c7e1ec19a2e9b8f5d6f5e263bcae37e48cfc0dd7ffef7`. Cây mã của commit merge `8e07c3be35d08d2cfb4e4c7d1d3a5e3b16718e22` trùng HEAD này. Không suy APK build ở Mac trùng CI.
- Chỉ một Android Share cho ID đã chọn `eIho2S0ZahI`, một lần bật Học và một lần xác nhận trở về nguồn. Room ban đầu trống, dùng mạng thông thường. Playhead tăng từ 2935 lên 6038 ms, lịch sử giữ đúng ID. Có 229 cue EN và 247 cue VI.
- Ở cue cố định [13960, 16046) ms, **Nghe một lần** dừng tại 16058 ms, lệch playhead +12 ms. Đây không phải phép đo đầu ra âm thanh. Bảng tra mở đúng từ, có nghĩa chỉnh được và nút lưu nhìn thấy ngay; Room ghi đúng một thẻ có nghĩa, vùng chọn, câu và nguồn.
- Chấm **Nhớ** ghi đúng một sự kiện chất lượng 5, lịch SM-2 +1 ngày, streak 1, revision 1. **Nghe nguồn** trở lại cùng bài tại 13960 ms, đúng đầu cue. AVD riêng đã dọn.

Không dùng ca live này để kết luận mọi nghĩa có IPA đúng. Trên AVD ngoại tuyến, đúng APK app và [APK instrumentation CI](https://github.com/thuongtin/OpenLearnTube/actions/runs/47671116567/artifacts/15996682298) chạy đạt 4/4: đổi nghĩa và nhập nghĩa riêng, hai ca quyền sở hữu bảng tra, dấu kết hợp. [Đối chứng trước/sau](f3-selected-sense-metadata.md) mô tả riêng lỗi hiện sai nguồn và IPA. Kết quả TED cũng không thay G1 phát dài khi khóa Pad, G2 đo âm thanh và p95 UI trên Pad, G4 hai gói trên máy thật hay nghiên cứu 5 người.
