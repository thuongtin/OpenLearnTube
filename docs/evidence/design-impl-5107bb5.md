# Giao diện mới theo gói Claude Design, `5107bb5`

Ngày 08/12/2026. Gói thiết kế Claude Design ngày 08/12/2026 (các artboard `Today`, `Search`, `Watch`, `Study`, `Lookup`, `Library`, `Vocab`, `Review`, `Quiz`, `Privacy`, `Restore`, `Dialog-*` và `State-*`) được triển khai qua bốn PR app và một PR tài liệu. Khi thiết kế khác PRD, PRD thắng; mọi chỗ lệch ghi ở mục dưới. Không đổi dữ liệu học, Room schema, SM-2, lịch ôn, logic tải hay NewPipe Extractor. Không thêm quyền, mạng, tài khoản hay thu thập dữ liệu.

## Các PR

| PR | Merge | Nội dung |
|---|---|---|
| [#166](https://github.com/thuongtin/OpenLearnTube/pull/166) | `3298375` | Theme Material 3 sáng/tối theo bảng token, font Be Vietnam Pro và Literata đóng gói (OFL 1.1), khung điều hướng: thanh dưới trên điện thoại (< 600dp), rail 88dp trên máy tính bảng. Bốn đích Hôm nay, Tìm, Thư viện, Sổ từ; Watch, Ôn, Quiz, Quyền riêng tư, Khôi phục là trang đẩy có nút `Quay lại`, không có thanh điều hướng. |
| [#167](https://github.com/thuongtin/OpenLearnTube/pull/167) | `e7778ab` | Màn Học (thẻ câu, chip từ, IPA/VI/lời, chân điều khiển, tốc độ), hai cột ở >= 840dp, bảng tra từ trong `LookupUi.kt`. |
| [#168](https://github.com/thuongtin/OpenLearnTube/pull/168) | `2e16649` | Hôm nay, Tìm, danh tính bài trên Watch, thẻ tải học offline, banner trạng thái trong khung trang. |
| [#169](https://github.com/thuongtin/OpenLearnTube/pull/169) | `5107bb5` | Thư viện, Sổ từ, Ôn theo ngữ cảnh, Quiz, Quyền riêng tư và giấy phép, Khôi phục, hộp thoại. |
| PR tài liệu | | Tệp này, ảnh so sánh, bài học kiểm thử. |

## Mặc định đã chọn

- Font đóng gói trong APK, chỉ các độ đậm đang dùng (Regular, Medium, SemiBold), nguồn và SHA-256 ở [ATTRIBUTION](../ATTRIBUTION.md).
- Bộ đếm theo câu (`Câu 2 / 3`), thẻ ôn đếm `Thẻ x / y`.
- IPA dưới chip từ mặc định tắt và chỉ đọc từ điển en-vi trong máy, không gọi mạng.
- Khi bật IPA, thẻ đã lưu (Sổ từ, mặt sau thẻ Ôn) hiện cách đọc của đúng nghĩa đã lưu, ưu tiên khớp nguyên văn (phân biệt hoa thường, ví dụ `Số nhiều của street` khác `Số nhiều của Street`), rồi mới khớp sau khi chuẩn hóa. Nghĩa tự ghi chỉ có IPA khi từ có một cách đọc duy nhất; thẻ mơ hồ (ví dụ `august` với nghĩa tự ghi) không hiện IPA.
- Quiz Điền từ hiện dòng gợi ý `Nghĩa:` như thiết kế. Ethan đã duyệt ngày 08/12/2026; bỏ cờ tạm.
- Độ rộng tối đa: trang phụ 640dp, hộp thoại 328dp, Ôn 840dp, Quiz 720dp. Watch hai cột ở >= 840dp.

## Chỗ lệch thiết kế (PRD thắng)

- **Không có snackbar**: kết quả và lỗi là banner tại chỗ, đúng gói thiết kế.
- **`Nghe một lần` không đổi thành `Tạm dừng`**: PRD định nghĩa đây là phát lại một lần câu hiện tại; player giữ nút tạm dừng riêng.
- **Nghĩa đầu tiên của từ điển đặt trên `Chọn cụm`** để người học thấy nghĩa sẽ lưu trước các công cụ cụm. Gợi ý `Chạm từ để tra hoặc mở rộng thành cụm` bỏ dấu hai chấm cuối.
- **Không có ảnh thu nhỏ** ở kết quả tìm và thẻ tiếp tục: không tải ảnh mạng để giữ cam kết riêng tư.
- **Thẻ tiếp tục và hàng đánh dấu không có độ dài, thanh tiến độ hay tên kênh**: `Lesson` và đánh dấu chỉ lưu vị trí, id và tiêu đề; thêm cột cần đổi Room schema, ngoài phạm vi. Hiện `Dừng ở m:ss` theo định dạng thời gian sẵn có của app (thiết kế dùng `02:14`).
- **Lối tắt Quiz vẫn hiện khi sổ từ trống**: trang Quiz giải thích cách lưu câu đầu tiên; hành trình quiz trống hiện có dựa vào nó.
- **Banner giới hạn 429 không có `Thử lại`**: app giữ quy tắc không thử lại ngay khi nguồn từ chối. Banner offline vẫn có `Thử lại`, và chỉ hiện khi Android báo không có mạng đang hoạt động.
- **Ôn giữ thẻ câu hỏi sau khi lật**: thiết kế thay câu hỏi bằng đáp án; PRD và test viewport cần câu điền chỗ trống còn thấy khi chấm, nên thẻ Đáp án và Câu gốc nằm dưới.

## Kiểm thử

| Phép | Kết quả |
|---|---|
| `./gradlew assembleDebug assembleDebugAndroidTest testDebugUnitTest :app:lintDebug` trên từng PR | Đạt |
| CI mỗi PR: build, device 24/35/36, minimum-api-aosp, 10 chế độ partial-transfer | 15/15 job xanh trước khi merge |
| Devin Review mỗi PR | 0 finding, 0 thread mở khi merge |
| `tools/device-suite-avd.sh`, `tools/library-actions-avd.sh`, `tools/partial-transfer-avd.sh` trên AVD dùng một lần (API 36; API 24 ở 320x640 density 160) | Đạt; chi tiết trong mô tả từng PR |
| Luồng prototype trên AVD API 36 sạch (`pm clear`), 411dp: Hôm nay → Học thử bài mẫu → Bật chế độ Học → chạm `pick` → `Thêm từ sau` → ghi nghĩa → `Lưu từ và câu` → về Hôm nay → `Ôn thẻ đến hạn` → `Lật thẻ` → `Nhớ` | Đạt. Thẻ lật có `Câu gốc` "Can you **pick up** my ticket?" và `Nghe lại đoạn gốc`; sau `Nhớ` hiện "Đã hết thẻ đến hạn." |
| TalkBack cơ bản trên AVD | Đạt ở mức cơ bản (API 36, TalkBack bật). Khi đổi trang, focus rơi vào tiêu đề trang (`Hôm nay`, `Sổ từ`) hoặc nút `Quay lại` trên trang đẩy (Quiz); trên Thư viện focus vào nhóm `Đã mở / Đánh dấu / Gói đã tải`. Kích hoạt mở Quiz, `Quay lại` về Hôm nay, chuyển tab Sổ từ và Thư viện đều đúng. Không lái được cử chỉ vuốt hay phím tắt TalkBack qua `adb` (`input swipe` bị coi là chạm khám phá), nên thứ tự đọc tuần tự dựa trên `TalkBackFlowUiTest` và các test semantics trong CI. |

Test chỉ đổi theo thay đổi UI có chủ đích; từng thay đổi liệt kê ở mục "Test changes" của PR tương ứng. Không nới assertion hành vi nào.

## Ảnh so sánh

Ảnh chụp trên AVD API 36 dùng một lần: điện thoại 411dp (1080x2400) và máy tính bảng 1120x700dp (2240x1400, density 320), sáng và tối, cỡ chữ 1.0 và 2.0. Bộ đầy đủ (17 màn mỗi cấu hình, 8 cấu hình) nằm ngoài repo ở thư mục bàn giao `design-impl-5107bb5-20261208/`. Repo giữ các tờ tổng hợp:

- Điện thoại 411dp, sáng, cỡ chữ 1.0: [phone-light-1.0.png](design-impl-5107bb5/phone-light-1.0.png)
- Điện thoại 411dp, sáng, cỡ chữ 2.0: [phone-light-2.0.png](design-impl-5107bb5/phone-light-2.0.png)
- Điện thoại 411dp, tối, cỡ chữ 1.0: [phone-dark-1.0.png](design-impl-5107bb5/phone-dark-1.0.png)
- Điện thoại 411dp, tối, cỡ chữ 2.0: [phone-dark-2.0.png](design-impl-5107bb5/phone-dark-2.0.png)
- Máy tính bảng 1120x700dp, sáng, cỡ chữ 1.0: [tablet-light-1.0.png](design-impl-5107bb5/tablet-light-1.0.png)
- Máy tính bảng 1120x700dp, sáng, cỡ chữ 2.0: [tablet-light-2.0.png](design-impl-5107bb5/tablet-light-2.0.png)
- Máy tính bảng 1120x700dp, tối, cỡ chữ 1.0: [tablet-dark-1.0.png](design-impl-5107bb5/tablet-dark-1.0.png)
- Máy tính bảng 1120x700dp, tối, cỡ chữ 2.0: [tablet-dark-2.0.png](design-impl-5107bb5/tablet-dark-2.0.png)

Giới hạn của bộ ảnh:

- Ảnh chụp từ bản build của `3c82c60` trên nhánh PR #169. Các commit app sau đó (`5ba39ec`, `eb62ace`, `dec5579`) chỉ đổi IPA của thẻ đã lưu khi người dùng bật IPA (mặc định tắt) và cách đọc kết quả Quiz cho TalkBack, nên không đổi giao diện mặc định trong ảnh.
- **Quiz Chọn nghĩa** không chụp được trên thiết bị: tab này cần ba nghĩa đã lưu khớp danh mục nghĩa đã duyệt, mà bài mẫu chỉ cho hai (train, ticket). Hành vi đã có test UI (`QuizExerciseUiTest`).
- Ảnh Study, Lookup và Watch chụp bằng một instrumentation test tạm (không commit) vì `uiautomator dump` không bao giờ chờ được trạng thái idle khi trang Watch đang đếm vị trí phát.

## Bài học kiểm thử khi đổi giao diện

Ghi lại để lần đổi giao diện sau không lặp lỗi:

- **Hàng cao hơn đẩy node ra ngoài viewport**: Compose bỏ node ngoài màn khỏi cây semantics. Trước khi chạm, dùng `performScrollTo()`; với test qua cửa sổ Android thật thì `ACTION_SCROLL_FORWARD` như trình đọc màn hình.
- **Node của item lazy đã rời bố cục vẫn còn trong cây** một lúc. Lọc theo `layoutInfo.isPlaced` và dùng bounds của header làm mốc khi hai hàng cùng tiêu đề (Đã mở và Đánh dấu dùng chung kiểu hàng).
- **Bài mẫu tự phát làm thẻ học đổi chiều cao** theo câu đang phát, đẩy mọi hàng bên dưới. Tạm dừng trước, rồi chạm bằng input thật khi bounds đã ổn định.
- **Banner offline phải dựa trên mạng đang hoạt động** (`ConnectivityManager.activeNetwork`), không dựa trên lỗi timeout của nguồn.
- **`tools/g4-readiness-probe/trace.patch` vá `Library.kt`**: đổi `Library.kt` thì phải tạo lại patch (`git apply --3way` trên worktree tạm rồi `git diff --cached`) và kiểm `git apply --check`, nếu không chế độ process-loss có trace sẽ hỏng ở CI.
- **`tools/partial-transfer-avd.sh` build từ `git archive HEAD`**: commit trước khi chạy, thay đổi chưa commit không vào APK thử.
- **`uiautomator dump` không chạy trên trang Watch** (luôn bận vì ticker vị trí). Chụp ảnh bằng `screencap` hoặc instrumentation dùng `uiAutomation.takeScreenshot()`.
- **Trả AVD về trạng thái gốc** (cỡ chữ 1.0, `wm size/density reset`, `uimode night no`) sau mỗi phiên chụp, nếu không test kế tiếp chạy ở cấu hình lạ.
- **Cuộn bằng action trợ năng có thể vượt qua đích**: trên CI API 36, `LibraryActionsUiTest.deleteOne` cuộn sổ từ tiếp lúc tab còn đang chuyển nên ô lọc bị đẩy lên khỏi màn. Helper cuộn native giờ quét thêm một lượt theo chiều ngược lại trước khi báo không thấy. Cùng dạng lỗi lặp lại ở `LearningUiTest.emptyQuizTracksCommittedCard` trên CI API 35: helper gửi lệnh cuộn ở mỗi lượt đọc 50ms nên các lượt cuộn chưa dừng đẩy hàng Quiz ra khỏi màn. Mọi helper cuộn native giờ chờ mỗi lượt cuộn ổn định (420ms) rồi mới đọc lại, và quét ngược một lượt.
- **API 35 trên CI có lúc mất input focus dây chuyền**: lượt chạy 48177589298 (036bf44) có 14 test UI hết thời gian sau khi cửa sổ app mất input focus, bắt đầu từ `LookupSaveFooterUiTest`. Các lớp đó không liên quan thay đổi và đều đạt khi chạy lại trên AVD cục bộ. Đây là cùng dạng lỗi môi trường đã ghi ở [candidate-a9c9467](candidate-a9c9467.md); xử lý bằng đúng một lượt chạy lại job lỗi, không sửa test.
- **Một thẻ cho mỗi đoạn đã lưu**: lưu hai nghĩa cho cùng câu và cùng vị trí chỉ cập nhật một thẻ. Test cần hai thẻ cùng từ phải dùng hai câu khác nhau.
- **Kết quả lặp lại không phát sinh sự kiện live region**: Quiz đọc kết quả bằng `View.announce` ngay trong thao tác kiểm tra, không dựa vào live region, nên lần sai thứ hai vẫn được đọc.
- **CI API 24 chậm**: một lần `saveReviewAndQuiz` không thấy thẻ lưu trong 10 giây; chạy lại cục bộ 5/5 đạt. Xem là chập chờn của runner, chạy lại job; nếu lặp lại thì tra nguyên nhân trước khi nới thời gian chờ.
