# G1: phân rã thời gian mở Stanford trong một lượt live

Ngày 06/12/2026, AOSP API 36 arm64 riêng, không GMS, không proxy, không tài khoản. Build lab từ đúng mã PR #78 `fdb568ec`, chỉ thêm dấu mốc, vẫn dùng HTTP client và chính sách lỗi mặc định của app. APK lab và APK đã cài cùng SHA-256 `7c066e792adfd89a367287847a485ee10a029df73b1ee474ffddf927e0da6a88`, không phải APK CI. Gửi **một** Android Share cho ID cố định `UF8uR6Z6KLc`; không bật Học, tải gói hay đổi nguồn. Dừng sau khi đã có frame, PLAYING và đồng hồ tiếng chạy.

| Mốc, tính từ app nhận Share | ms |
|---|---:|
| Bắt đầu resolve → xong, 6 yêu cầu từ adapter | 6 → 4.127 |
| Gọi player → bắt đầu mở hai luồng Media3 | 4.159 → 4.169 |
| Phản hồi đã nhận và input stream mở, hình / tiếng (HTTP 200/200) | 5.610 / 5.613 |
| Lần đọc body đầu tiên, hình / tiếng | 6.344 / 6.055 |
| Frame đầu / READY và PLAYING / đồng hồ tiếng chạy | 6.517 / 6.544 / 6.697 |

Resolve mất **4.121 ms**. Kể từ Media3 bắt đầu mở luồng đến khi lần đọc đầu tiên của luồng chậm hơn hoàn tất, mất **2.175 ms**. Sau mốc đó **200 ms** thì PLAYING. Cả hai luồng bắt đầu ở offset 0; không ghi lỗi load. Các mốc là callback monotonic cùng tiến trình; lúc input stream mở không tách DNS, TCP/TLS hay thời gian phản hồi phía máy chủ. Đồng hồ tiếng chạy không chứng minh âm thanh nghe được.

**Không tái hiện 78 giây** của [lượt tiền kiểm trước](learner-stanford-en-only-rc78.md). Kết quả này không gán nguyên nhân cho lượt cũ hoặc khẳng định app đã nhanh hơn. Giữ nguyên kết luận riêng của [đối chứng loopback](g1-startup-attribution-rc78.md). Đã dọn AVD, không chạm Pad hay thay nghiên cứu người học. Git chỉ ghi số liệu tổng hợp; probe không ghi URL ký hoặc nội dung.
