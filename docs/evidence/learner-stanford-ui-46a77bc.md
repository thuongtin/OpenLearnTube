# Tiền kiểm bài Stanford trên đúng APK CI của cây mã main 46a77bc

Ngày 07/12/2026, AVD AOSP API 36 arm64 riêng, không GMS, không proxy, dữ liệu học trống. Dùng [APK CI](https://github.com/thuongtin/OpenLearnTube/actions/runs/47714798010/artifacts/16014298592) build tại `303915618481b5fffa512808738d3d2ebffeed3d`, có cây Git giống hệt merge commit main `46a77bc953f5676aaaf6af6d27c0dbed8f5ed75d`. APK lấy từ CI và APK thực tế đã cài khớp SHA-256 `f29adda71aeb2e7928ee9fe2d8a2a79a7c878d5ca9160491c115808c102219a0`.

| Bước | Kết quả trên AVD |
|---|---|
| Mở link Stanford `UF8uR6Z6KLc`, bật Học | Một Android Share; điều khiển player xuất hiện ở mốc 6,670 giây trong log thao tác, và Room có 244 cue EN ở mốc 9,173 giây tính từ đầu probe, sau khi bật Học. Track hiện “EN · thủ công”; lượt này không nhận VI. Có hình và player chọn track hình/tiếng. |
| Tìm và nghe một câu | Cuộn transcript hai lần rồi chạm hàng câu [35.559, 41.559) ms. Không dùng lệnh seek. Nút **Nghe một lần** phát tại 35.559 ms, dừng tại 41.585 ms (+26 ms theo MediaSession). |
| Tra và lưu | **college** hiện nghĩa tiếng Việt từ từ điển đóng gói. Chạm **Thêm từ trước** hai lần; cụm **graduated from college** không có mục từ, nhưng nhập nghĩa riêng được. Sau **Lưu từ và câu**, UI báo đã lưu và Room có đúng một thẻ, với cụm, nghĩa thử gõ không dấu, mã nguồn và hai mốc khớp. |
| Trở về từ thẻ | Mở lạnh, PID đổi; trang Hôm nay hiện 1 thẻ đến hạn, 0 lượt ôn, 1 thẻ mới. Đi qua **Ôn thẻ đến hạn → Lật thẻ → Nghe lại đoạn gốc → Mở YouTube**; MediaSession PLAYING tại 35.559 ms, quan sát sau 7,850 giây kể từ lần xác nhận. Không có gói offline và không chấm thẻ trong lượt này. |

Các mốc từ log thao tác của AVD không phải thời gian thực hiện của người học, benchmark nguồn hoặc phép đo tiếng loa. Lượt quay lại diễn ra cùng ngày; không thay phép G6 qua hai ngày lịch hoặc phép nghiên cứu năm người. Không liên hệ người học, chạm Pad, phát hành hay đưa ảnh/log thiết bị lên Git. Đã xóa AVD riêng sau khi kiểm receipt.

Bài chỉ có lời EN trong lượt này, vẫn tra được nghĩa VI của từ đơn và lưu nghĩa VI do người dùng nhập cho cả cụm. Giữ bài ở trạng thái ứng viên. Trước nghiên cứu cần khóa APK, cấu hình lời và thiết bị thử; thời gian mở nguồn vẫn tính trong 180 giây, không mở sẵn video. Xem [hướng dẫn điều phối](../../tools/learner-study/facilitator.md) và [lượt trước trên PR #78](learner-stanford-en-only-rc78.md).
