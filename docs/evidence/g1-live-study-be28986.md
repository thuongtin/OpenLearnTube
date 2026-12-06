# G1/F2–F4: học từ video TED qua mạng trên AVD, be28986

- Một Android Share cho ID cố định `eIho2S0ZahI` và một lần bật Học, ngày 06/12/2026 lúc 12:10 ICT. AVD AOSP API 36 arm64 riêng, không GMS, mạng đã xác thực, không đặt proxy trong AVD. Trước phép thử không có bài TED, thẻ, gói hoặc phụ đề lưu của ID này; cùng lớp test có một đối chứng bài mẫu cục bộ trước đó.
- APK debug build từ cây mã `be289864eb9aacd6b2bcd5fcebd8f175dcf1dce2`, không phải APK CI. SHA-256 bản build và bản đọc lại từ AVD cùng là `7f816820ab22dccfbdb3d358b0f4d636b873ab0be20af339e4f9f05f35f3076f`. Không đổi mã sản phẩm, chỉ thêm probe cục bộ vào APK test.
- Media3 chọn audio và video, playhead 522 ms, không báo lỗi. Nhận 229 cue EN và 247 cue VI từ nguồn, không dùng cue EN lưu sẵn, không ghi nhận giới hạn caption.
- Bấm “Nghe một lần” với cue 13.960–16.046 ms: trình phát dừng ở 16.062 ms theo đồng hồ Media3. Đây không phải phép đo biên âm thanh hoặc xác nhận tiếng loa.
- Bảng tra EN→VI có 7 mục từ điển cục bộ. Qua UI lưu một thẻ; Room khớp ID video, nguyên câu, mốc đầu/cuối, từ đã chọn và có nghĩa cùng lịch ôn. Bấm Nhớ: revision tăng 1 và thống kê ngày ghi đúng 1 lượt. Probe phiên này không kiểm ngày đến hạn kế tiếp.
- Ngay sau khi ghi lượt ôn, helper gọi `performScrollTo()` cho nút “Thư viện” ở thanh cố định và JUnit báo `Semantic Node has no parent layout with a Scroll SemanticsAction`. Chưa chạm “Nghe nguồn” hoặc xác minh quay về cue trên YouTube. Phiên kết thúc: hai test, một lỗi probe, exit 10. Không coi là luồng xuyên suốt đã đạt.
- AVD riêng đã dọn. Không có tác động lên Pad hoặc nghiên cứu người học. Xem riêng [kết quả phụ đề của lượt trước](g1-live-captions-be28986.md) và [lượt 429](g1-live-captions-af5b8ed.md); không gộp thành một lần kiểm thử.

## Ca xuyên suốt, 12:14 ICT ngày 06/12/2026

- Sau khi sửa probe chạm riêng nút điều hướng và xác nhận trong dialog, đối chứng bài mẫu chạy ở chế độ máy bay, Wi-Fi tắt. Phát một lần dừng 6.011 ms cho cue 3.000–6.000 ms; tra, lưu, Nhớ rồi mở lại ở 3.027 ms. JUnit 1/1, AVD đối chứng đã dọn.
- Một lượt live riêng trên AVD mới, cùng ID TED và cùng SHA-256 APK debug nêu trên, không có bài/thẻ/gói/lời của ID từ trước. Chọn hình và tiếng tại 507 ms; một lần bật Học có 229 cue EN, 247 cue VI, không dùng lời đã lưu và không thấy 429.
- Phát một lần dừng ở 16.070 ms so với hết cue 16.046 ms theo đồng hồ Media3. Bảng tra có 7 mục; Room khớp ngữ cảnh thẻ đã lưu. Chấm Nhớ một lần, revision tăng 1, tổng lượt ôn trong ngày là 1, streak và khoảng ôn đều bằng 1, đến hạn vào ngày tiếp theo.
- Từ **Thư viện → Nghe nguồn → Mở YouTube**, trình phát giữ cùng media item và trở về **13.960 ms**, đúng đầu cue của thẻ. JUnit 1/1, runner exit 0, AVD riêng đã dọn. Không kiểm khôi phục từ lần mở lạnh ở phép này.
- Đây là ca kỹ thuật YouTube live trên AVD của cây mã PR #71, không phải APK CI hay bản chính trên Xiaomi Pad Mini. Không đo âm thanh đầu ra, khóa màn hình, phiên dài hoặc nghiệm thu với người học.
