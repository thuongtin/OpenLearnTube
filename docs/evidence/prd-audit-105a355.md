# Đối chiếu PRD với app ở `105a355`

Ngày 09/12/2026. Nguồn yêu cầu: `docs/PRD-OpenLearnTube.md` (mục 3, bố cục tối thiểu, mục 4-6, bộ bàn giao). Đối chiếu bằng đọc mã, chuỗi giao diện, test và biên bản trong `docs/evidence`. "Có đủ" nghĩa là chức năng có trong app và có bằng chứng kiểm; chỉ số đo thật còn thiếu ghi ở cột cuối, không tính là đạt.

Cột Ghi chú đã cập nhật theo kết quả cuối đợt (bản `6e104e7`, xem [release-6e104e7.md](release-6e104e7.md)); cột Trạng thái giữ nguyên như lúc đối chiếu.

Trạng thái: **Đủ** / **Một phần** / **Thiếu** / **Cố ý không làm** (kèm lý do đã ghi trong repo).

## Chức năng F1-F7

| Yêu cầu | Trạng thái ở `105a355` | Bằng chứng trong mã | Ghi chú, việc còn lại |
|---|---|---|---|
| F1 tìm, mở liên kết, nhận Share | Đủ | `Desk.search`, `YoutubeSource.id`, intent `SEND text/plain` trong manifest, `StudyTest.shareRecognizes...` | |
| F1 phát có tiếng, tua, phát nền, điều khiển hệ thống | Đủ | `Playback` (MediaSessionService), G1 Pad 60 phút | |
| F1 quay lại đúng vị trí | Đủ | `Lesson.position`, thẻ Tiếp tục ở Hôm nay, G1 lệch +16 ms | |
| F1 phân biệt mất mạng / video không khả dụng / lỗi nguồn, thử lại, không đòi đăng nhập | Đủ | `Desk` (`hasNetwork`, `ContentNotAvailableException`), `PlayerProblem.kt`, banner offline có Thử lại | Banner 429 cố ý không có Thử lại (xem dưới) |
| F2 xem liên tục mặc định, bật Học thấy câu EN hiện hành, chạm câu để tua | Đủ | `Watch.kt`, `StudyUi.kt` | |
| F2 phát một lần, lặp, liên tục, đổi tốc độ, ẩn lời | Đủ | `CueMode`, `m.hidden`, nút tốc độ | |
| F2 VI là dòng phụ tùy chọn, thiếu VI chỉ EN | Đủ | `showVi`, `CaptionSelectionTest` | |
| F2 nhãn tự sinh; thiếu EN vẫn xem, báo rõ, không ASR | Đủ | `StudyUi.kt:106` "EN · tự sinh", `Watch.kt:240` | |
| F3 chạm từ, chọn cụm, bảng tra tạm dừng video và giữ câu | Đủ | `LookupUi.kt` (Thêm/Bỏ từ trước/sau), evidence F3 | |
| F3 chọn nghĩa, IPA, TTS EN cục bộ, báo thiếu giọng tại nút | Đủ | `LookupUi.kt:178`, `cardIpaFor`, `f3-voice-lookup.md` | |
| F3 sửa vùng chọn, tự nhập nghĩa khi không có mục | Đủ | `f3-manual-gloss.md` | |
| F3 lưu kèm câu, nguồn, mốc; đóng bảng về đúng vị trí và trạng thái | Đủ | `Card`, G5 TalkBack focus trả về từ | Bản sửa TalkBack PR #164: đã kiểm trên Pad ở Field QA `6d8a591`, 8/8 mục qua hành động trợ năng ngữ nghĩa; cử chỉ TalkBack chưa đo |
| F3 không gửi từ/câu/âm thanh lên mạng | Đủ | Từ điển SQLite chỉ đọc đóng gói, G5 0 byte | |
| F4 xem, tìm, sửa nghĩa, xóa thẻ | Đủ | `Library.kt` Vocab (lọc, Sửa, Xóa thẻ, Xóa toàn bộ) | |
| F4 hàng đợi đến hạn + mới; mặt trước che từ, mặt sau đáp án, nghĩa, câu, về đoạn gốc; chấm | Đủ | `Review`, `StudyDao.grade` (giao dịch, revision) | |
| F4 chưa có thẻ dẫn tới video; hết đến hạn báo hoàn tất; video mất thẻ còn | Đủ | EmptyState ở Ôn, Quiz, Sổ từ | |
| F5 chỉ âm thanh / video có tiếng, thêm VI, ước tính dung lượng, tiến độ, hủy, xóa | Đủ | `Watch.kt:332-336`, `Packs.kt`, `DownloadRepository` | |
| F5 phân biệt đã tải media với sẵn sàng offline; thiếu EN/hết chỗ/mất mạng không báo sẵn sàng; hủy dọn tạm; xóa gói giữ thẻ | Đủ | `PackChecks`, `.part`, CI 10 chế độ partial-transfer | Hết chỗ thật trên Pad: chưa đo |
| F6 Hôm nay: đến hạn, đã ôn, mới theo ngày cục bộ; Thư viện: đang học, vị trí, gói | Đủ | `HomeUi.kt`, G6 hai ngày lịch thật trên AVD | |
| F6 mở hai lần không thành hai bài; xem nền không tính ôn; xóa lịch sử riêng với xóa dữ liệu học | Đủ | `Lesson` khóa theo id nguồn, `clearHistory` / `clearCards` | |
| F7 điền từ: thử lại, hiện đáp án, nghe mẫu; không đổi lịch SRS | Đủ | `Quiz`, `QuizExerciseUiTest`, `RepeatedClozeUiTest` | |
| F7 Chọn nghĩa khi có nhiễu không nhập nhằng; thiếu nghĩa bỏ qua; không AI | **Một phần** | `quizChoices` chỉ nhận 5 từ viết tay (train, apple, ticket, water, cat) | Sổ từ thật gần như không bao giờ có Chọn nghĩa. **Sửa ở PR #171**: nhiễu lấy từ nghĩa đã lưu, từ điển đóng gói loại nhiễu đáng ngờ theo hai chiều. Đạt trên Pad ở Field QA `573a095` và `6e104e7` |

## Bố cục, kiến trúc, riêng tư

| Yêu cầu | Trạng thái | Bằng chứng | Ghi chú |
|---|---|---|---|
| Hôm nay, Tìm video, Xem/Học, Thư viện (bài tải, sổ từ) | Đủ | `MainActivity.kt`, thanh dưới <600dp, rail ≥600dp, hai cột ≥840dp | |
| Transcript dưới khung phát trên điện thoại; bảng tra không che câu đang học | Đủ | `Watch.kt`, `LookupSaveFooterUiTest` | |
| Chữ co giãn, nút có nhãn TalkBack, chọn cụm bằng thao tác trợ năng | Đủ | `A11y.kt`, nút Thêm/Bỏ từ, G5 200% trên Pad | TalkBack trên Pad với bản sửa: 8/8 qua hành động trợ năng ngữ nghĩa; cử chỉ chưa đo |
| Không tự cuộn khi đang chọn chữ | Đủ | evidence F3/G5 | |
| Room: Lesson, CaptionTrack, Cue, Card, ReviewState, ReviewEvent, OfflinePack; khóa duy nhất; xóa gói không cascade thẻ | Đủ | `Database.kt`, schema 1 và 2, migration 1→2 | |
| Từ điển SQLite chỉ đọc, tách DB cá nhân, kiểm hash | Đủ | `Dictionary.kt` (SHA-256 khi giải nén) | |
| SM-2 Quên/Khó/Nhớ = 2/3/5, 1 rồi 6 ngày, sàn 1,3, sự kiện cùng giao dịch, ngày cục bộ | Đủ | `Schedule`, `StudyTest.remembersAndForgets` | |
| Không telemetry, quảng cáo, tài khoản, backend; loại khỏi cloud backup; không micro | Đủ | manifest (`allowBackup=false`, không quyền micro) | |
| Notice dependency, từ điển CC BY-SA 4.0 trong màn Giấy phép | Đủ | `Notices`, `NoticesUiTest` | |
| Bộ bàn giao: README, ARCHITECTURE, issue template tách phát/phụ đề/dữ liệu | Đủ | `README.md`, `docs/ARCHITECTURE.md`, `.github/ISSUE_TEMPLATE/{playback,captions,study-data}.md` | |

## Cố ý không làm (lý do đã ghi trong repo)

| Hạng mục | Lý do | Nơi ghi |
|---|---|---|
| Ảnh thu nhỏ ở kết quả tìm và thẻ tiếp tục | Không tải ảnh mạng, giữ cam kết riêng tư | `docs/evidence/design-impl-5107bb5.md` |
| Độ dài, thanh tiến độ, tên kênh trên thẻ tiếp tục | Cần đổi Room schema; PRD chỉ yêu cầu vị trí gần nhất | như trên |
| Snackbar; `Nghe một lần` không đổi thành `Tạm dừng`; banner 429 không có Thử lại; Ôn giữ thẻ câu hỏi sau khi lật; lối tắt Quiz khi sổ từ trống | Quyết định thiết kế đã ghi | như trên |
| Mọi mục "Sau MVP": shadowing, xuất CSV/Anki, playlist, chỉnh kiểu phụ đề, SponsorBlock, ASR, AI hội thoại, đồng bộ | PRD mục 7 và GOAL.txt: không làm mục Sau MVP | `docs/PRD-OpenLearnTube.md` |
| Phát hành công khai: F-Droid, metadata/ảnh store, tag, GitHub Release | Ngoài phạm vi dùng cá nhân theo yêu cầu đợt này | `execution-notes.md` |

## Chưa đo (không tính là đạt)

G2 p95 tra trên máy tham chiếu (đo vật lý) và sai lệch âm thanh ≤250 ms qua loa; G4 hết dung lượng thật trên Pad; nghe bằng tai; themed icon trên launcher; chủ sở hữu tự kiểm TalkBack khoảng 5 phút trên màn hình chính; nghiên cứu 5 người.
