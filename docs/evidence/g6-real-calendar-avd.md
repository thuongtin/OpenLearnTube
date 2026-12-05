# G6: mở lại vào ngày lịch kế tiếp trên AVD

**Đạt phép lịch thật của G6 trên AVD API 36.** Đây là ca UI kỹ thuật với bài mẫu, không phải buổi thử trên Pad, trên YouTube hoặc với 5 người học.

Hai lượt dùng cùng userdata và APK debug build từ 7eafa34e16ab25dd2eada434ff69619a6156fef1. Đối chiếu SHA-256 của APK app đã cài ở cả hai lượt: **9f7d3d931538387d50f4e40f2e4f5c277e79a9ecce398c10382b361c04e6b652**; APK instrumentation: **41e386241bb9fafe00ec730b34e0e6f61ad124222bc37298fa5212f55991b5ec**. Mốc trên đồng hồ Android là 2026-12-05T11:04:31+07:00 và 2026-12-06T00:00:22+07:00. Host và guest cùng Asia/Ho_Chi_Minh, giờ và múi giờ tự động vẫn bật. Kết quả probe khác boot ngày 1; không cài lại, không time travel, không dùng snapshot hay seed dữ liệu giữa hai ca.

| Lượt | UI và dữ liệu đối chiếu |
|---|---|
| 05/12/2026 | Home từ 0 đến hạn / 0 lượt ôn / 0 thẻ mới lên 1 / 0 / 1 sau khi lưu thẻ **ticket** từ bài mẫu. Chấm **Nhớ**: 0 / 1 / 1. Room ghi một sự kiện chất lượng 5, một ngày đến hạn và revision 1. Quiz sai rồi đúng giữ nguyên lịch, sự kiện và thống kê. |
| 06/12/2026 | Mở lạnh: 1 đến hạn / 0 lượt ôn hôm nay / 0 thẻ mới. Quiz sai rồi đúng giữ due 20793, revision 1 và sự kiện ngày trước; trở về Home vẫn 1 / 0 / 0. Nút **Nghe lại đoạn gốc** từ thẻ ôn mở đúng bài, Media3 đang phát tại **3096 ms** trong cue [3.000, 6.000) ms. Không chấm lại. |

JUnit ngày 1 và 2 đều ghi OK (1 test). [Ma trận quiz cùng phiên](g6-quiz-matrix.md) là bằng chứng riêng cho đồng nghĩa, cụm, thiếu nghĩa và thiếu nhiễu; không ngoại suy từ một thẻ sang ma trận đó. Phép lịch không xác nhận âm thanh ở loa, kết quả với bản cài chính trên Pad hay buổi sử dụng của người học. Đã ghi receipt trước khi xóa đúng AVD thử.

Bằng chứng cục bộ: g6-calendar-7eafa34. Chỉ đưa giá trị tổng hợp và SHA-256 của biên bản; không đưa APK, ảnh đĩa hoặc log của thiết bị vào Git.

| Biên bản | SHA-256 |
|---|---|
| day1-UI.txt | f00c957b0fa2227418e3be70b971b4bdfcda5afe38c8f0edbbd93b03d97ae386 |
| day2-result.json | ea49d9798ce6adb45ed26a0829a4da4b1ee681aba030235f82358f6a1c50665f |
| day2.junit | bd7b3b4224869ce1dd6f7ee9e1a48a9848f42bc90a1f6dee95206596ae09b1ca |
