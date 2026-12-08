# G5: sửa luồng TalkBack theo phiên Pad trên e2b8f35

**Phiên TalkBack trên Xiaomi Pad Mini (bản e2b8f35, 08/12/2026) tìm ra bảy lỗi trợ năng trong luồng chọn từ, tra và lưu. Bản sửa có test hồi quy và đã chạy trên AVD dùng một lần. Chưa kiểm lại trên Pad.**

| Lỗi trên Pad | Sửa | Test hồi quy |
|---|---|---|
| “Thêm từ sau” / “Bỏ từ cuối” chỉ đọc “Cleared text”, không đọc cụm mới và kết quả tra | Khi bảng tra đã tra xong cụm mới, ứng dụng đọc “cụm. nghĩa đầu” hoặc “cụm. Chưa có mục từ...” | `TalkBackFlowUiTest.lookupChangesAreSpokenAndFocusReturnsToTheWord`, `A11yTextTest` |
| Thông báo “Đã lưu vào sổ từ.” không được đọc | Mỗi thông báo mới (kể cả lần thứ hai cùng nội dung) được đọc một lần qua bộ đếm thông báo trong `Desk` | như trên, lưu hai thẻ liên tiếp |
| Mở/đóng bảng tra không được báo, tiêu điểm rơi ra ngoài sau khi đóng | Bảng tra có tiêu đề pane “Bảng tra từ”; đóng thì đọc “Đã đóng bảng tra từ.” và trả input focus về đúng chip từ đã mở | như trên, kiểm cả cây Compose và cây AccessibilityNodeInfo thật |
| Tab không có trạng thái đã chọn; dòng phụ đề không có vai trò | Tab có `Role.Tab` và `selected`; dòng phụ đề là `Role.Button` với nhãn hành động rõ | `TalkBackFlowUiTest.tabsExposeSelectionAndCaptionRowsAreButtons` |
| Nút rỗng `android.widget.Button` lồng dưới nút có nhãn | Mỗi nút chỉ còn một node có nhãn, vai trò và trạng thái bật/tắt khớp nút | `ButtonSemanticsUiTest`, `BrokenPackSemanticsUiTest` |
| Chạm dòng phụ đề khi TalkBack bật phát liên tục, câu trôi đi trước khi người dùng tới chip từ | Khi bật khám phá bằng chạm, chạm dòng phát câu đó **một lần** rồi dừng trên câu (nhãn “Nghe câu này một lần”); khi không có trình đọc màn hình vẫn giữ phát liên tục (“Phát từ câu này”) | `tabsExposeSelectionAndCaptionRowsAreButtons` |

**Lý do của chế độ phát một lần:** PRD F2 chỉ yêu cầu chạm câu để tua tới câu đó và phát một lần hoặc lặp, không bắt buộc phát liên tục. Với TalkBack, mỗi bước vuốt tốn thời gian; nếu phát tiếp, câu hiện tại đổi trước khi người dùng tới các chip từ. Không đổi dữ liệu học, SM-2 hay lịch ôn.

## Bài học kỹ thuật (Compose 1.7, AGP 8.13)

1. **Node vai trò rỗng.** `Button` của Material tự thêm `Role.Button` và hành động click; nếu nhãn ở `Text` con, AccessibilityNodeInfo có thể có thêm một `Button` không nhãn. Dùng `clearAndSetSemantics` đặt **trước** clickable của nút để gom vai trò, nhãn, trạng thái và hành động vào một node (`Modifier.buttonSemantics` trong `A11y.kt`). Cây semantics chưa gộp của Compose test vẫn liệt kê con đã bị xóa, nên phải kiểm cây trợ năng thật bằng `A11yProbe` (UiAutomation) thay vì đếm node chưa gộp.
2. **Thông báo cho nội dung vừa xuất hiện.** Live region không đọc node mới được thêm vào cây (ví dụ dòng thông báo vừa hiện). `View.announceForAccessibility` luôn phát `TYPE_ANNOUNCEMENT`; API này bị đánh dấu deprecated nhưng vẫn là cách đáng tin cho thông báo một lần.
3. **Input focus khi chạm.** Từ Compose 1.7, clickable không nhận input focus ở touch mode (`FocusableInNonTouchMode`). TalkBack khám phá bằng chạm, nên chip trả focus phải có `focusProperties { canFocus=true }` đặt ngoài clickable, và chỉ khi có trình đọc màn hình. Test focus bằng bàn phím phải gọi `instrumentation.setInTouchMode(false)` và trả lại `true` khi xong.
4. **Danh sách `Text` chỉ lộ phần tử đầu.** Đặt `SemanticsProperties.Text` là danh sách nhiều chuỗi (giờ và câu) qua `clearAndSetSemantics` vẫn qua được `hasText(câu)` trong Compose test, nhưng `AccessibilityNodeInfo.text` chỉ nhận phần tử đầu tiên, nên TalkBack chỉ đọc “0:03”. CI `voice-lookup` bắt được lỗi này. Lần sửa đầu gộp giờ và câu thành một chuỗi, nhưng làm vỡ các test khớp đúng câu (`CaptionUiTest`, `PartialTransferUiTest`). Cách đúng: `text` chỉ là câu, giờ và “Câu hiện tại” là `stateDescription` (TalkBack đọc sau câu); kiểm node thật bằng `A11yProbe`. Khi đổi semantics của một thành phần dùng chung, tìm mọi test khớp thành phần đó (kể cả test chỉ chạy trong ma trận CI) trước khi push.
5. **Đồng hồ Compose trong test.** `LaunchedEffect` chỉ chạy khi test cho Compose tiến frame. Vòng chờ bằng `SystemClock.sleep` không tiến frame, nên thông báo đến muộn khoảng 10 giây và test chờ thông báo thất bại. Chờ bằng `ui.waitUntil { probe.announced(...) }`. Lỗi này xuất hiện hai lần trước khi tìm ra nguyên nhân qua log; đừng tăng timeout hay thêm chờ focus cửa sổ để chữa.
6. **Recomposition trên thread nền trong test v1.** CI `player-errors` trên 409595d có một lần `PlayerFailureUiTest.rejectedRefreshDoesNotOfferTheSameRequestAgain` lỗi `Player is accessed on the wrong thread` (thread `arch_disk_io_3`). Stack cho thấy flow Room gửi giá trị, `collectAsState` resume ngay trên thread Room và test clock chạy recomposition `Watch` tại đó; `Watch` đọc `pl.playerError` lúc vào composition nên ExoPlayer từ chối. Nguyên nhân: rule test Compose v1 (`createAndroidComposeRule`) chạy composition trên `UnconfinedTestDispatcher` ([hướng dẫn chuyển sang test API v2](https://developer.android.com/develop/ui/compose/testing/migrate-v2)); ứng dụng thật chạy trên main dispatcher nên không gặp. Lỗi không liên quan tới đổi semantics trong PR này và chưa từng thấy trong lịch sử CI; CI được chạy lại trên commit kế tiếp (chỉ thêm tài liệu này). Nếu lặp lại, sửa gốc là chuyển test sang API v2 (`StandardTestDispatcher`) hoặc không đọc `Player` trong composition, không tăng timeout.

## Chưa đo

- Chưa chạy lại luồng trên Pad với TalkBack thật; mọi kết quả ở đây là trên AVD dùng một lần.
- Chưa nghe bằng tai nội dung được đọc; test chỉ bắt sự kiện `TYPE_ANNOUNCEMENT`.
- Trên Pad cũ, sau khi đóng bảng tra tiêu điểm rơi vào widget launcher trong cấu hình màn hình ảo; chưa biết bản sửa có thay đổi hành vi đó trên Pad hay không.
