# G5: phiên TalkBack trên Xiaomi Pad Mini, Field QA `e2b8f35`

Ngày 08/12/2026, 12:58 đến 13:25 (giờ máy). Xiaomi Pad Mini (`25079RPDCG`, `turner`, API 36), TalkBack 17.1.0.1003738110. App là Field QA `org.openlearntube.android.fieldqa` build `e2b8f35`, base.apk SHA-256 `81f3a14b25738f429279f925ae7114cb6064deb6a2f22bc7f6812007e937a175`. Pad đã mở khóa suốt phiên; không nhập PIN. Bản chính `org.openlearntube.android` chỉ được đọc hash, không đổi.

## Cách đo và giới hạn

- TalkBack bật qua Settings UI; dịch vụ điều khiển Mika vẫn bound suốt phiên. Field QA chạy trên màn hình ảo riêng.
- Probe UiAutomation (cờ `FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES`) gửi `ACTION_ACCESSIBILITY_FOCUS` vào đúng node, rồi `ACTION_CLICK` vào node đang có focus. TalkBack tự soạn lời đọc; lời được lấy từ logcat `SpeechControllerImpl` khi bật Log output level VERBOSE tạm thời (13:10:46 đến 13:23:33). Logcat thô đã xóa, chỉ giữ lời đọc.
- **Đây là hành động ngữ nghĩa thay cho vuốt và chạm đúp của người.** Thứ tự duyệt bằng vuốt và điểm TalkBack tự đặt focus sau khi màn hình đổi không được đo. Chạm ADB vào màn hình ảo bỏ qua khám phá bằng chạm, phím tắt bàn phím không có tác dụng trên màn hình ảo.
- Khi node đang focus biến mất trên màn hình ảo, TalkBack đặt focus về widget launcher trên màn hình chính. Đây là hiện tượng của cấu hình nhiều màn hình; chưa biết trên màn hình đơn focus rơi vào đâu.
- Chưa nghe bằng tai.

## Kết quả

| Bước | Kết quả | Lời TalkBack đọc |
|---|---|---|
| Mở bài | Đạt chức năng; không có thông báo màn hình mới, tab không đọc trạng thái đang chọn | "Thư viện. Button"; "Me at the zoo · 19s. Button. In list" |
| Bật chế độ Học | Đạt | "Bật chế độ Học. Button. In list", nhãn đổi "Tắt chế độ Học" |
| Chọn câu | Đạt chức năng, **rủi ro UX**: chọn câu phát liên tục, bảng câu và chip từ đổi 3 câu trong khoảng 5,6 giây; dòng câu không có vai trò | "0:05. the cool thing about these guys is that they / have really..." |
| Chọn từ | Đạt | "long. Button", "Bảng tra từ", "Dài, xa (không gian), lâu (thời gian)." |
| Mở rộng cụm | Đạt chức năng, **thiếu thông báo**: sau khi bấm chỉ đọc "Cleared text", không đọc cụm mới | "Thêm từ sau. Button"; ở cuối câu "Thêm từ sau. Button. disabled" |
| Tra | Đạt | "long trunks. Heading"; "Chưa có mục từ. Bạn có thể ghi nghĩa riêng hoặc chỉ lưu câu."; nhãn nghĩa có hai dấu chấm liền nhau ("Kéo dài..") |
| Lưu | Đạt chức năng, **thiếu thông báo**: thẻ được lưu nhưng banner "Đã lưu vào sổ từ." không tự đọc, focus rơi ra ngoài | "Lưu từ và câu. Button" |
| Đóng tra | Đạt chức năng, **thiếu thông báo**, focus rơi ra ngoài | "Đóng bảng tra. Button" |
| "Học gói" của gói hỏng | **Đạt**: đọc là đã tắt, Compositor ghi `disabledStateOrReadOnlyState=disabled` | "Gói hỏng hoặc thiếu file. Học gói. Button. disabled" |
| `android.widget.Button` lồng trong "Học gói" | **Đạt khi duyệt**: TalkBack đánh giá node con `isAccessibilityFocusable=false`, nên không dừng riêng. Nếu ép focus từ ngoài, chỉ đọc "Button" không nhãn | "Button" |

Từ lúc bật VERBOSE, log có 87 lời đọc. Luồng học làm được hết bằng hành động trợ năng, nhưng ba chỗ thiếu thông báo (mở rộng cụm, lưu, đóng tra), focus rơi ra ngoài sau lưu và đóng tra, tab không có trạng thái chọn, dòng câu không có vai trò, node `Button` rỗng và chọn câu phát liên tục. Các lỗi này được sửa ở [PR #164](https://github.com/thuongtin/OpenLearnTube/pull/164) (`d00a8cd`), chi tiết ở [G5: sửa luồng TalkBack](g5-talkback-flow-fixes.md); **bản sửa chưa được kiểm lại trên Pad**.

## Khôi phục

TalkBack tắt qua Settings, Log output level trả về ERROR. Chuỗi `enabled_accessibility_services` được đặt lại đúng từng ký tự baseline (cùng tập dịch vụ, Settings chỉ ghi lại ở dạng tên lớp đầy đủ); 38 dòng khóa trợ năng khớp baseline, dịch vụ bound khớp. Quyền thông báo của TalkBack không được cấp. Task Settings và TalkBack do phiên mở đã gỡ, màn hình ảo và probe đã xóa. Dữ liệu thử (thẻ, gói, lịch sử) xóa qua UI; DB khớp baseline.

## Chưa đo

- Kiểm bằng tay trên màn hình chính của Pad với TalkBack thật, khoảng 5 phút: vuốt qua dòng "Học gói | Xóa gói" của gói hỏng, và focus sau khi mở bài, lưu và đóng bảng tra.
- Bản sửa `d00a8cd` trên Pad.
- Nghe bằng tai.
