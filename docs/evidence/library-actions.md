# F4/F6: sửa và xóa trong Thư viện

**Đạt trên AVD API 36 với dữ liệu thử.** Ở `eb09a98`, hai thẻ cùng từ *ticket*, cùng nghĩa *vé* nhưng khác câu có hộp Sửa chỉ hiện từ và nghĩa. Cả hai hộp Xóa chỉ hỏi “Xóa thẻ này?”. Đã quan sát qua UI: không hộp nào trong bốn hộp cho biết câu nào đang được sửa hoặc xóa. Không phát hiện DAO sửa hoặc xóa nhầm ID. Bản sửa hiển thị câu, tên bài và mốc nguồn trong hộp Sửa/Xóa thẻ, nói rõ khi xóa thì mất cả lịch và lượt ôn. Không đổi schema, cascade hay cách tính tiến độ.

| Sau thao tác | Bài trong lịch sử | Thẻ | Lịch ôn | Lượt ôn | File gói |
|---|---:|---:|---:|---:|---:|
| Ban đầu | 2 | 2 | 2 | 3 | 2 |
| Sửa nghĩa thẻ A, hủy xóa thẻ B, hủy xóa lịch sử, hủy xóa sổ | 2 | 2 | 2 | 3 | 2 |
| Xác nhận xóa lịch sử | 0 | 2 | 2 | 3 | 2 |
| Thêm riêng 1 hàng lịch sử đối chứng; xác nhận xóa thẻ A | 1 | 1 | 1 | 1 | 2 |
| Xác nhận xóa toàn bộ sổ dù bộ lọc không khớp thẻ nào | 1 | 0 | 0 | 0 | 2 |
| Mở lạnh cuối | 1 | 0 | 0 | 0 | 2 |

Regression đối chiếu **nội dung từng hàng của 8 bảng** và SHA-256 từng file (audio, manifest), không chỉ số hàng. Đổi nghĩa A giữ nguyên câu, khoảng chọn, lịch, revision và sự kiện của cả hai thẻ. Hủy sửa bỏ bản nháp. Xóa một thẻ dọn đúng lịch và hai lượt ôn của A, giữ B cùng lịch và lượt ôn của B. Đánh dấu bài, track, cue, hàng gói và nội dung file không đổi. Sau mỗi nhóm thao tác, force-stop riêng app rồi mở tiến trình mới xác nhận snapshot trước khi làm tiếp. Lần cuối UI còn hàng lịch sử đối chứng và “Học gói” khả dụng; Hôm nay hiện 0 đến hạn, 0 lượt ôn, 0 thẻ mới.

**Phạm vi:** thẻ, lịch và sự kiện do test chuẩn bị qua DAO; gói tạo bằng repository từ media/TTML của dự án, không tính là một lượt người dùng tải. Những thao tác sửa/xóa, xác nhận/hủy và quan sát nhãn chạy qua giao diện thật. Không dùng backup, Pad hay AVD G6; không đo retention hoặc thay buổi thử với người học.

Tái lập: build `:app:assembleDebug :app:assembleDebugAndroidTest`. Với một AVD mới tên `OLT_Library_*`, chạy `OLT_DISPOSABLE_AVD=<tên> tools/library-actions-avd.sh emulator-<cổng> <app-debug.apk> <app-debug-androidTest.apk>`. Runner từ chối máy thật, tên không khớp hoặc app đã cài.

Lượt CI API 36 đầu không tìm thấy nút “Xóa lịch sử” bằng thao tác dò trong danh sách sau khi lọc. Không có xác nhận xóa ở bước lỗi đó. Regression đã tách thao tác đóng bàn phím và cuộn về mục đầu chứa nút; vẫn phải thấy nút, bấm xác nhận/hủy và đối chiếu đủ snapshot.

### Hai thao tác xóa qua cây trợ năng Android

GitHub API 36 từng lỗi ở `clearHistory` hoặc `deleteOne`, trong
`measureAndLayoutForTest` khi đồng hồ kiểm thử Compose và callback Room
giao nhau. Hai pha này nay khởi chạy Activity với recomposer mặc định
của app và thao tác qua UI Automation của Android. Vẫn kiểm nút và
dialog đúng cửa sổ, mọi bảng Room, SHA của gói và PID thay đổi giữa pha.
Các pha còn lại giữ Compose rule. Riêng xóa toàn bộ chờ nút thực sự
hiển thị trạng thái vô hiệu sau khi snapshot khớp DB; không bỏ assertion.

Trên AVD arm64 API 36, gốc và ứng viên đều đạt 6/6 pha, APK sản phẩm
trùng từng byte. Sau khi xóa lịch sử còn hai thẻ, hai lịch ôn, ba lượt ôn
và hai file gói. Xóa một thẻ vẫn giữ hàng lịch sử đối chứng, thẻ khác,
một lượt ôn còn lại và hai file gói. Đóng tiến trình giữa các pha như
trước. Kết quả AVD không chứng minh lỗi cũ đã biến mất trên mọi runner,
không dùng để thay phép kiểm Pad.
