# OpenLearnTube | PRD ứng dụng Android học tiếng Anh qua video

**Bản 2.0 | 05/12/2026 | Đề xuất để duyệt trước khi triển khai.** Bản này thay cho PRD trong tin nhắn. Nguồn đối chiếu là **Enjoy** trong fork `thuongtin/everyone-can-use-english`, không phải sản phẩm thương mại eJOY. Phần 1 ghi những gì thấy trong mã nguồn; từ phần 2 là quyết định đề xuất cho ứng dụng mới. Chưa có kết quả chạy OpenLearnTube.

## 1. Học gì từ hai dự án?

| Bằng chứng trong mã nguồn | Quyết định cho Android |
|---|---|
| [Enjoy là app Electron][e0]. [Bộ điều khiển phát][e1] phân biệt phát liên tục, phát một đoạn rồi dừng, và lặp đoạn; người học đổi được tốc độ. [Bộ điều khiển shadowing][e2] lưu bản thu theo media, chỉ số đoạn và lời mẫu. | Một câu, không phải cả video, là đơn vị luyện. Đưa **nghe lại câu** vào MVP. Giữ ghi âm so sánh cho v1.1, nhưng lưu mốc đầu/cuối ngay từ đầu; không mang Electron hoặc binary desktop sang Android. |
| [Thẻ tra ngay dưới từ][e3] lấy câu hiện tại làm ngữ cảnh. Tra một từ dùng từ điển EN→VI cục bộ, nhưng nút lưu đi qua một lệnh tra khác (`lookupWord`). [Manifest][e4] và [NOTICE][e5] của chính fork đã có bộ EN→VI: 118.926 khóa tra, khoảng 45,2 MiB SQLite sau giải nén. | Ưu tiên gói EN→VI có thật thay vì mặc định gọi API tiếng Anh. Tách **tra nghĩa** khỏi **lưu câu**: dù thiếu mục từ, người dùng vẫn lưu được ngữ cảnh và tự ghi nghĩa. |
| [Kho dữ liệu học][e6] phân biệt cùng từ trong các ngữ cảnh khác nhau. [Màn sổ từ][e7] đặt lịch 4 ngày cho trạng thái `known`, 1 ngày cho lựa chọn còn lại ở thao tác cập nhật. Đây không phải bằng chứng Enjoy đang chạy SM-2 hoặc FSRS ở luồng này. | Giữ nghĩa theo ngữ cảnh; viết và kiểm riêng lịch ôn SM-2. Không đồng nhất “đã bấm lưu”, “đã ôn” và “đã nhớ”. |
| [Logic chấm bài][e8] phân biệt chọn nghĩa và điền từ. [Kịch bản Learning Studio][e9] kiểm đáp án sai rồi đúng, lưu lượt làm và mở lại sau restart. | Quiz từ chính câu đã lưu; tách điểm quiz khỏi lịch SRS. Chưa đưa sơ đồ học, tạo bài bằng AI hoặc đánh giá phát âm vào MVP. |
| NewPipe tách [tìm kiếm/lấy thông tin luồng][n1], [dịch vụ phát nền][n2] và [luồng chọn tải audio, video, subtitle][n3]. [Danh mục dependency][n4] tại commit khảo sát ghim Extractor v0.27.1. **Extractor không phải trình phát hay trình tải hoàn chỉnh.** | Chọn app Kotlin riêng dùng NewPipeExtractor cho nguồn YouTube, Media3 cho phát, một trình quản lý riêng cho gói bài offline. Không giả định có sẵn offline chỉ vì lấy được URL. |
| Ở **đúng bản Extractor NewPipe ghim**, [YouTube extractor][x1] trả **TTML mặc định**, không phải SRT. [Subtitle stream][x2] có nhãn ngôn ngữ và cờ tự sinh. Không có cam kết video nào cũng có EN, VI hoặc hai track khớp từng dòng. | Viết và kiểm parser TTML trước; chuẩn hóa về đoạn có thời gian. Ghép hai track theo thời gian chứ không theo số dòng. Thiếu VI vẫn học được EN. |

**Giới hạn của phân tích:** đã đọc mã ứng dụng, dữ liệu mô tả từ điển và mã test tại các commit cố định trong liên kết. Không chạy lại Electron, NewPipe hay các test upstream; khả năng trích xuất YouTube trực tiếp tại ngày phát hành phải được kiểm riêng.

## 2. Sản phẩm dành cho ai và giúp họ làm gì?

Người dùng chính là người Việt trình độ khoảng A2-B2: xem hiểu ý chung nhưng không nghe ra một cụm, hoặc tra được hôm nay rồi ngày mai quên câu gốc. Người đang dùng trình xem nhẹ như NewPipe là nhóm thứ hai. Họ không cần đổi thói quen xem hay tạo tài khoản để bắt đầu học.

**Lời hứa:** từ một câu chưa nghe ra trong video mình chọn, người học có thể nghe lại, tra nghĩa tiếng Việt, lưu câu và ngày mai tự nhớ lại từ trong chính câu đó. Không quảng cáo do app chèn, không Google login, Play Services hay YouTube Official API. Đoạn tài trợ do tác giả ghi trong video vẫn là nội dung video.

**Một phiên mẫu:** Linh mở video từ menu Chia sẻ của Android. Tại 02:14, cô chạm câu có cụm *pick up*, nghe lại ở 0,75×, chọn cả cụm rồi lưu với nghĩa “đón ai đó”. Ngày sau, màn Hôm nay hiện câu có chỗ trống. Linh trả lời, lật thẻ để đối chiếu và bấm nghe lại đúng 02:14. Nếu video đã gỡ, cô vẫn đọc và ôn được câu đã lưu.

**Thành công về học tập:** trong thử nghiệm có đồng thuận với 5 người đúng nhóm, mục tiêu ít nhất 4 người tự hoàn thành phiên mẫu tới bước lưu trong 3 phút và tự tìm lại câu qua thẻ ôn ở buổi sau. Đây là mục tiêu kiểm thử, không phải kết quả hay yêu cầu gắn analytics.

## 3. Luồng và hợp đồng chức năng

P0 là điều kiện phát hành MVP. P1 thuộc bản MVP mục tiêu tuần 6-8; nếu chưa xong phải ghi rõ phần thiếu, không gọi bản tuần 4 là MVP đầy đủ.

| ID | Ưu tiên | Người dùng làm được | Khi điều kiện không đủ |
|---|---|---|---|
| F1. Xem và tiếp tục | P0 | Tìm kiếm, mở liên kết hoặc nhận Share; phát video có tiếng, tua, phát nền với điều khiển hệ thống; quay lại đúng vị trí. | Phân biệt mất mạng, video không khả dụng và lỗi nguồn. Cho thử lại chủ động; không xóa lịch sử hay đòi đăng nhập. |
| F2. Học theo câu | P0 | Mặc định xem liên tục. Khi bật Học, thấy câu EN hiện hành; chạm dòng phụ đề để nghe đúng một câu rồi dừng theo CueStop trước câu sau, kể cả khi dùng trình đọc màn hình. Bật Liên tục để nghe tiếp, hoặc chọn Lặp câu và đổi tốc độ. Có thể ẩn lời để tự nghe. VI là dòng phụ tùy chọn nếu có track phù hợp. | Gắn nhãn phụ đề tự sinh. Thiếu VI: chỉ hiện EN. Thiếu EN: vẫn xem/đánh dấu video; báo không có lời EN, không bịa bản dịch hay tự bật ASR; chỉ đề xuất tạo lời trên máy khi người học đã bật tính năng. |
| F3. Tra và lưu | P0 | Chạm từ hoặc chọn cụm. Bảng tra tạm dừng video, giữ câu, cho chọn nghĩa, xem IPA nếu có, nghe TTS nếu có giọng EN cục bộ. Lưu kèm câu, nguồn và mốc phát; đóng bảng trở về đúng vị trí và trạng thái trước đó. | Không thấy mục: sửa vùng chọn hoặc tự nhập nghĩa. Thiếu giọng: giải thích ngay tại nút, vẫn nghe được mẫu video. Không tự gửi từ, câu hoặc âm thanh lên mạng. |
| F4. Sổ từ và ôn | P0 | Xem, tìm, sửa nghĩa, xóa thẻ. Hàng đợi gồm thẻ đến hạn và thẻ mới. Mặt trước che từ trong câu; mặt sau có đáp án, nghĩa đã chọn, câu đầy đủ và nút về đoạn gốc. Chấm mức nhớ để đặt lần ôn tiếp. | Chưa có thẻ: dẫn đến video. Hết thẻ đến hạn: báo hoàn tất, không tự dời lịch chỉ vì mở thẻ. Video mất: thẻ còn nguyên. |
| F5. Gói bài offline | P0 | Chọn **chỉ âm thanh** hoặc **video có tiếng** kèm lời EN; thêm VI nếu đã chọn. Hiện kích thước ước tính khi biết, tiến độ, hủy và xóa. Học được sau khi khởi động lại ở chế độ máy bay. | Phân biệt “đã tải media” và “sẵn sàng học offline”. Nếu thiếu EN, hết chỗ hoặc mất mạng giữa chừng, không gắn nhãn sẵn sàng. Hủy dọn phần tạm; xóa gói không xóa thẻ. |
| F6. Lịch sử và tiến độ | P1 | Hôm nay hiển thị số thẻ đến hạn, đã ôn; Thư viện có bài đang học, vị trí gần nhất và gói đã tải. Đếm thẻ mới, thẻ đã ôn theo ngày cục bộ. | Hai lần mở cùng video không sinh hai bài; xem nền không tự ghi là đã ôn. Có nút xóa lịch sử riêng với xóa dữ liệu học. |
| F7. Quiz ngắn | P1 | Tạo bài điền từ từ câu đã lưu; cho thử lại, hiện đáp án và nghe mẫu. Chọn nghĩa là dạng thứ hai khi có đáp án nhiễu không nhập nhằng. | Không đủ lựa chọn tốt thì dùng điền từ. Bỏ qua thẻ thiếu nghĩa với bài chọn nghĩa. Không gọi AI để bịa đáp án; quiz không đổi lịch SRS. |

**Bố cục tối thiểu:** Hôm nay (tiếp tục, ôn đến hạn); Tìm video; màn Xem/Học; Thư viện (bài tải, sổ từ). Trên điện thoại, transcript nằm dưới khung phát và bảng tra không che câu đang học; chữ co giãn theo hệ thống, nút có nhãn cho TalkBack. Cho phép chọn cụm bằng thao tác trợ năng, không bắt buộc kéo tay nắm. Không tự cuộn khi người học đang chọn chữ. Đây là yêu cầu hành vi, không khóa thiết kế giao diện.

## 4. Các quyết định cần thống nhất trước khi chia việc

**Nguồn video.** Chọn app riêng dùng Extractor thay vì fork cả NewPipe: phải tự làm phát nền và tải bài, nhưng không phải duy trì toàn bộ giao diện NewPipe chỉ để thay luồng học. Fork nguyên app có lợi nếu mục tiêu là giữ hầu hết tính năng YouTube client; đây không phải mục tiêu bản đầu. Không chọn port Enjoy: thành phần desktop, IPC và nhà cung cấp AI không giải quyết playback Android. Ghim commit/tag Extractor đã qua smoke test, không theo nhánh động; v0.27.1 là bản tham chiếu, không mặc định là bản chạy tốt nhất.

**Phụ đề.** Mốc thời gian là khoảng `[startMs, endMs)` theo đồng hồ media, không theo tốc độ phát. Lưu nguyên văn EN. Sắp cue ổn định; bỏ cue rỗng hoặc có thời lượng không hợp lệ. Với EN chồng nhau, ưu tiên cue bắt đầu gần nhất ở thời điểm phát. Với VI, chọn đoạn có phần giao thời gian lớn nhất; nếu không giao thì để trống. Không đồng nhất cue với câu ngữ pháp, không hứa tô sáng từng từ nếu nguồn chỉ có thời gian theo đoạn. **Bổ sung 10/12/2026 (tùy chọn, người học bật):** model Cohere Transcribe 2.0 Nano chạy trên máy (CrispASR) có thể (1) viết lời EN cho video không có EN, kể cả gói offline, gắn nhãn tạo trên máy và ghi chú chính tả Mỹ; (2) thêm thời gian từng từ cho lời EN có sẵn bằng cách căn với chuỗi từ model nghe được. Chỉ khi có thời gian từng từ mới tô sáng từ đang nói trong câu và transcript; tô sáng chỉ đổi màu, không đổi bố cục và không thêm thông báo cho TalkBack. Model tải riêng, kiểm SHA-256; nhận dạng chạy offline, không telemetry. Không bao giờ tự chạy: người học bấm cho từng bài. WebVTT là định dạng bổ sung khi adapter yêu cầu rõ; nhập SRT của người dùng để sau MVP.

**Chính sách từ và thẻ.** Một thẻ đại diện cho *một từ/cụm trong một ngữ cảnh*. Lưu lại cùng vùng chọn ở cùng cue cập nhật thẻ cũ; cùng từ ở câu khác tạo ngữ cảnh khác. Ghi bản sao câu và nghĩa lúc lưu, không chỉ lưu khóa từ điển. Mở thẻ ưu tiên media offline, sau đó mới hỏi mở nguồn mạng nếu cần. Từ điển EN→VI đóng gói cùng bản MVP để người dùng mới tra được mà không tải thêm; kiểm dung lượng cài và hash khi chuẩn bị dữ liệu. Không cần gói VI→EN cho luồng chính.

**SRS v1.** Chọn SM-2, không triển khai song song FSRS. Ba nút **Quên / Khó / Nhớ** ánh xạ điểm `2/3/5`; hệ số ban đầu 2,5, sàn 1,3. Lượt đạt đầu tiên hẹn 1 ngày, lượt đạt thứ hai 6 ngày; từ lượt thứ ba nhân khoảng cũ với hệ số trước khi cập nhật và làm tròn ngày. Điểm dưới 3 đặt lại chuỗi đạt và hẹn 1 ngày. Sau mỗi lượt cập nhật hệ số theo công thức SM-2. Lưu sự kiện và lịch mới trong cùng giao dịch. Thẻ mới đến hạn ngay; ưu tiên thẻ quá hạn trước. Không gửi thông báo nhắc mặc định. Dùng múi giờ cục bộ để xác định ngày đến hạn và kiểm riêng việc đổi ngày.

## 5. Kiến trúc, dữ liệu và quyền riêng tư

| Ranh giới | Trách nhiệm |
|---|---|
| Android native, minSdk 24 | Kotlin, Compose, ViewModel + Flow. Tách giao diện học khỏi nguồn media; xoay màn hình không tạo player thứ hai. Chọn target SDK và phiên bản dependency trong spike, kiểm build thật trên API 24. |
| Nguồn và phát | `VideoSource` trả ID chuẩn, metadata và lựa chọn stream. Media3 ExoPlayer trong [MediaSessionService][a1] sở hữu phiên phát; UI quan sát đồng hồ player. Chọn cặp audio/video tương thích nếu stream tách; không lưu URL có hạn làm định danh của bài. |
| Gói offline | `DownloadRepository` quản lý file riêng của app, tiến độ và kiểm đủ thành phần trước khi chuyển sang `ready`. Có thể giữ audio/video tách trong gói nếu player phát đồng bộ; MVP không cần xuất MP4 đã ghép ra ngoài. |
| Học và lưu trữ | Room lưu `Lesson(sourceId, positionMs)`, `CaptionTrack(language, origin, format)`, `Cue(startMs, endMs, text)`, `Card(cueRef, span, sentenceSnapshot, gloss, sourceId, startMs, endMs)`, `ReviewState`, `ReviewEvent`, `OfflinePack`. ID nội bộ và khóa duy nhất chống lưu trùng. Xóa track/gói không cascade xóa bản sao trên thẻ. SQLite từ điển mở chỉ đọc, tách DB cá nhân để nâng cấp gói từ không mất thẻ. |
| Kết nối và dữ liệu cá nhân | Tìm/phát/tải online có gửi truy vấn hoặc yêu cầu media đến nhà cung cấp; không tuyên bố ẩn danh với YouTube. Tra từ, ôn, quiz và phát bài đã tải không cần mạng; không telemetry, SDK quảng cáo, tài khoản hoặc backend bắt buộc. Loại dữ liệu học khỏi cloud backup mặc định. MVP không yêu cầu micro; v1.1 chỉ xin khi người dùng bấm Thu. |
| Phân phối | Mã app đề xuất GPL-3.0; rà soát notice theo từng dependency. Dữ liệu từ điển CC BY-SA 4.0, giữ attribution, link nguồn, license và thay đổi trong màn Giấy phép lẫn gói nguồn. Không tái phân phối video mẫu không có quyền. Dùng application ID riêng, build FLOSS không GMS. [Chính sách F-Droid][fd] là tiêu chí chuẩn bị; được niêm yết là quyết định riêng của F-Droid. |

## 6. Nghiệm thu: bằng chứng nào mới được tính là đạt?

Các ngưỡng dưới đây là **mục tiêu**, chưa phải phép đo. Cố định thiết bị, phiên bản, mạng và bộ mẫu trong biên bản. Bộ mẫu có media do nhóm được phép phân phối, EN thủ công, EN tự sinh, EN+VI lệch đoạn, không phụ đề và gói lỗi giữa chừng. Tách test file cục bộ khỏi kiểm YouTube thực tế.

| Gate | Phép thử | Điều kiện đạt |
|---|---|---|
| G1. Nguồn, phát và phát nền | Tìm và mở trực tiếp ít nhất 3 video YouTube công khai đã chọn trước; trên máy Android thật phát một video dài 60 phút, khóa màn hình, điều khiển pause/play, xoay màn hình rồi mở lại. | Có hình và tiếng ở luồng video, có âm thanh khi phát nền; không crash/ANR hay phát hai luồng. Lịch sử khôi phục vị trí sai lệch không quá 2 giây. Ghi riêng kết quả từng video, ngày và phiên bản Extractor. |
| G2. Câu và tra cứu | Kiểm TTML với 20 mốc, kể cả ranh giới, khoảng trống, chồng cue và EN+VI không cùng số dòng. Trên máy tham chiếu tra 30 từ đã có sau khi DB sẵn sàng. | 20/20 mốc chọn đúng cue; tua/lặp câu có sai lệch âm thanh mục tiêu ≤250 ms trên media mẫu. P95 tra cục bộ ≤300 ms. Không gán nhầm bản dịch khi có khoảng trống; video không EN vẫn xem được. |
| G3. Lưu và ôn | Lưu trùng, lưu hai ngữ cảnh cùng từ, lưu cụm chưa có nghĩa; buộc đóng rồi mở lại. Chạy scheduler với đồng hồ giả: Nhớ liên tiếp, Quên sau chuỗi đạt, đổi ngày, chạm chấm hai lần. | Đúng số thẻ và nghĩa đã chọn. Chuỗi Nhớ ban đầu lên 1 rồi 6 ngày; Quên đặt lại chuỗi. Mỗi lần trả lời được chấp nhận chỉ có một sự kiện bền vững, không mất lịch sau restart. |
| G4. Offline thật | Tải **một gói audio** và **một gói video có tiếng** kèm lời. Bật chế độ máy bay, buộc đóng/mở app; phát, tua về câu, tra, lưu, ôn. Lặp với gói thiếu file, thiếu chỗ và hủy tải. | Hai gói hoàn chỉnh đều học được, không yêu cầu mạng. Không báo sẵn sàng cho gói hỏng; xóa gói vẫn mở được thẻ và câu nguồn dạng chữ. |
| G5. Chất lượng Android và riêng tư | CI trên API 24 và API mục tiêu; đường học cốt lõi trên ít nhất một máy thật. Kiểm chữ 200%, TalkBack, mất audio focus và network trace khi chỉ dùng bài offline. | Hoàn tất phiên mẫu mà không cần login/GMS, không mất vùng chọn khi xoay, không có request do app phát ra trong phiên offline; không ghi lời đã tra vào log phát hành. |
| G6. Tiến độ và quiz | Chọn hai từ đồng nghĩa, một cụm, một thẻ chưa có nghĩa; làm sai rồi đúng, mở lại ngày hôm sau. | Câu hỏi chỉ có đáp án hợp lệ; không đủ nhiễu thì không tạo trắc nghiệm. Thống kê phân biệt từ lưu với lượt ôn, không tính lại vì mở màn hình; quiz không thay `dueAt`. |

Nếu kiểm YouTube live thất bại dù fixture xanh, báo lỗi nguồn, vẫn cho dùng bài đã tải và giữ gate online **chưa đạt**. Không thay video lỗi sau khi đo để làm đẹp kết quả.

## 7. Lộ trình, rủi ro và bàn giao

Ước tính **4-8 tuần** với giả định một kỹ sư Android chuyên trách, có máy thật và một người hỗ trợ kiểm bộ mẫu tiếng Việt. Đây là khung lập kế hoạch, không phải cam kết toàn bộ phạm vi trong bốn tuần.

| Mốc | Sản phẩm kiểm được | Quyết định nếu trượt |
|---|---|---|
| Tuần 1 | Spike: tìm/mở YouTube thật, đọc một track TTML, phát lại một cue; trên API 24 mở gói từ điển và tra EN→VI. Kiểm kích thước, hash, license. | Nếu nguồn/phụ đề không đạt, xử lý adapter hoặc đổi phiên bản rồi đo lại; không mở rộng tính năng để bù. |
| Tuần 2-4 | Alpha: chia sẻ link → học câu → tra/lưu → ôn → quay về đoạn. Kiểm scheduler, ngữ cảnh và khôi phục. | Demo được vòng học, nhưng chưa gọi là đã giao tải offline/phát nền nếu G1/G4 còn mở. |
| Tuần 5-6 | Beta: phát nền, cả hai loại gói tải, phụ đề kép khi có, phục hồi khi mất mạng; thêm lịch sử và quiz cơ bản. | Nếu thiếu thời gian, hoãn dạng quiz thứ hai trước; không cắt thẻ theo ngữ cảnh, lịch ôn hoặc tiêu chí offline mà vẫn gọi là đạt. |
| Tuần 7-8 | Chạy G1-G6, thử với người học, sửa lỗi, build sạch trên CI, rà license và chuẩn bị metadata F-Droid. | Công bố riêng gate đạt/chưa đạt. Lỗi mất thẻ, tải giả thành công hoặc buộc đăng nhập chặn phát hành. |

**Sau MVP:** v1.1 ưu tiên shadowing A/B: nghe mẫu → bấm thu → nghe luân phiên mẫu/bản thu → thu lại hoặc xóa. Lưu cục bộ theo cue; từ chối micro không làm hỏng phần nghe. Không cần SpeechRecognizer để ghi âm và không lấy transcript làm điểm phát âm. Kế tiếp: xuất CSV tương thích Anki trước khi cân nhắc APKG, playlist học, chỉnh kiểu phụ đề, giao diện tối. SponsorBlock chỉ khi bật chủ động, không nhảy xuyên đoạn đang luyện. ASR offline cho video thiếu lời, AI hội thoại, đồng bộ tự chọn và ngôn ngữ khác phải có đề xuất riêng. Không làm tài khoản YouTube, social hoặc iOS trong MVP.

**Bộ bàn giao khi triển khai:** (1) mã nguồn Android trong repo GitHub riêng của dự án; (2) README build/cài từ checkout sạch, phiên bản công cụ và cách chạy test; (3) APK debug kèm checksum và biên bản G1-G6 phân biệt CI, thiết bị thật và live; (4) tài liệu kiến trúc, schema/migration, quy trình nâng Extractor và phục hồi khi nguồn lỗi; (5) issue template tách lỗi phát, lệch phụ đề và mất dữ liệu, không yêu cầu gửi sổ từ cá nhân. Tài liệu hiện tại là PRD, không phải các sản phẩm triển khai đó.

[e0]: https://github.com/thuongtin/everyone-can-use-english/blob/7b3ae1dd6500ea8adee3f32c79b1d8708b8ace05/enjoy/package.json
[e1]: https://github.com/thuongtin/everyone-can-use-english/blob/7b3ae1dd6500ea8adee3f32c79b1d8708b8ace05/enjoy/src/renderer/components/medias/media-bottom-panel/media-player-controls.tsx
[e2]: https://github.com/thuongtin/everyone-can-use-english/blob/7b3ae1dd6500ea8adee3f32c79b1d8708b8ace05/enjoy/src/renderer/context/media-shadow-provider.tsx#L525-L553
[e3]: https://github.com/thuongtin/everyone-can-use-english/blob/7b3ae1dd6500ea8adee3f32c79b1d8708b8ace05/enjoy/src/renderer/components/medias/media-right-panel/media-caption-lookup.tsx#L80-L145
[e4]: https://github.com/thuongtin/everyone-can-use-english/blob/7b3ae1dd6500ea8adee3f32c79b1d8708b8ace05/enjoy/dictionaries/manifest.json
[e5]: https://github.com/thuongtin/everyone-can-use-english/blob/7b3ae1dd6500ea8adee3f32c79b1d8708b8ace05/enjoy/dictionaries/NOTICE.md
[e6]: https://github.com/thuongtin/everyone-can-use-english/blob/7b3ae1dd6500ea8adee3f32c79b1d8708b8ace05/enjoy/src/main/db/local-study-repository.ts#L269-L330
[e7]: https://github.com/thuongtin/everyone-can-use-english/blob/7b3ae1dd6500ea8adee3f32c79b1d8708b8ace05/enjoy/src/renderer/pages/vocabulary.tsx#L147-L162
[e8]: https://github.com/thuongtin/everyone-can-use-english/blob/7b3ae1dd6500ea8adee3f32c79b1d8708b8ace05/enjoy/src/lib/practice-grading.ts
[e9]: https://github.com/thuongtin/everyone-can-use-english/blob/7b3ae1dd6500ea8adee3f32c79b1d8708b8ace05/enjoy/e2e/learning-studio.spec.ts
[n1]: https://github.com/TeamNewPipe/NewPipe/blob/4221c9e2c6209c6b2e26151abad6ead01bca9609/app/src/main/java/org/schabi/newpipe/util/ExtractorHelper.java
[n2]: https://github.com/TeamNewPipe/NewPipe/blob/4221c9e2c6209c6b2e26151abad6ead01bca9609/app/src/main/java/org/schabi/newpipe/player/PlayerService.java
[n3]: https://github.com/TeamNewPipe/NewPipe/blob/4221c9e2c6209c6b2e26151abad6ead01bca9609/app/src/main/java/org/schabi/newpipe/download/DownloadDialog.java
[n4]: https://github.com/TeamNewPipe/NewPipe/blob/4221c9e2c6209c6b2e26151abad6ead01bca9609/gradle/libs.versions.toml
[x1]: https://github.com/TeamNewPipe/NewPipeExtractor/blob/6ce85c1af05bbb854bae73f8936fd9f75bb8f9e1/extractor/src/main/java/org/schabi/newpipe/extractor/services/youtube/extractors/YoutubeStreamExtractor.java#L677-L691
[x2]: https://github.com/TeamNewPipe/NewPipeExtractor/blob/6ce85c1af05bbb854bae73f8936fd9f75bb8f9e1/extractor/src/main/java/org/schabi/newpipe/extractor/stream/SubtitlesStream.java
[a1]: https://developer.android.com/media/media3/session/background-playback
[fd]: https://f-droid.org/docs/Inclusion_Policy/
