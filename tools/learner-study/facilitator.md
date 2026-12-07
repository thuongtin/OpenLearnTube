# Điều phối nghiên cứu OpenLearnTube: hai buổi, năm người

**Trạng thái: chuẩn bị, chưa đo.** Dùng cùng 5 người Việt A2-B2 đã đồng thuận
do chủ dự án bố trí. Người điều phối trực tiếp giữ lịch và đồng thuận ngoài
bộ này. Không tuyển, gửi lời mời, nhập dữ liệu thật hoặc đưa APK ra ngoài khi
chưa được giao. Chỉ thử trên thiết bị thử đã được phép, không dùng Pad chính.
Không tạo tài khoản, ghi âm, chụp màn hình, lưu câu trả lời tự do hay kéo log.

## Trước khi bấm giờ

- Trên máy chuẩn bị riêng, chốt một SHA commit và SHA-256 APK cho cả hai buổi,
  nguồn YouTube, cue, cụm mục tiêu và các nghĩa VI chấp nhận được. Kiểm lại
  bằng tải có phép và phép mở riêng, không thao tác trên phiên học của người
  tham gia. Nếu đổi APK, video hoặc bài, đó là nghiên cứu khác; không trộn.
- Ứng viên dự phòng đã chạy kỹ thuật: PR #78 `fdb568e`, [APK CI](https://github.com/thuongtin/OpenLearnTube/actions/runs/47624059381/artifacts/15976308481),
  SHA-256 `35f98bd7ed11ca0a3f6697d84510c1411e44d9437f85c48cfa28cf944d83da12`.
  TED `eIho2S0ZahI`, cue [13.960, 16.046) ms, cụm `human voice` đã qua
  [tiền kiểm kỹ thuật](../../docs/evidence/learner-phrase-preflight-rc78.md):
  mở rộng từ, nhập nghĩa riêng, lưu và quay lại đúng cue từ thẻ Ôn sau mở
  lạnh. **Chưa chốt bài song ngữ**: VI ở cue đầu lệch nghĩa. Chốt cue/bài
  có lời phù hợp hoặc cấu hình EN-only thống nhất đã kiểm rồi mới điền
  [phiếu khóa bài](setup.blank.md). Không trả lời trước cách thao tác trong app.
- **TED trên alpha hiện tại không chọn cho bài song ngữ:** [tiền kiểm
  `ab76cb3`](../../docs/evidence/learner-material-ab76cb3.md) xác nhận cả
  hai dòng xuất hiện nhưng khác nghĩa ở khoảng 44 giây. Có track VI
  hoặc hai cue chồng thời gian chưa đủ để dùng song ngữ. Không trộn cấu
  hình EN-only vào nhóm đã bắt đầu với bài khác.
- **Ứng viên chỉ phụ đề EN:** [Stanford trên APK CI có cùng cây Git với main `46a77bc`](../../docs/evidence/learner-stanford-ui-46a77bc.md).
  Cue [35.559, 41.559) ms, cụm `graduated from college`, nghĩa dự kiến
  “tốt nghiệp đại học”. Track EN thủ công, tra nghĩa VI từ đơn và lưu nghĩa
  riêng cho cụm; sau mở lạnh, trở lại đúng câu từ thẻ Ôn. Đây là tiền kiểm
  AVD, chưa khóa bài hoặc thử với người học. [Trên alpha `ab76cb3`](../../docs/evidence/learner-material-ab76cb3.md)
  đã lưu được đúng cụm, chưa kiểm được bước mở lạnh vì công cụ dừng.
  Không lấy phép mở lạnh của bản trước làm kết quả bản này. [Lượt cũ trên PR #78](../../docs/evidence/learner-stanford-en-only-rc78.md)
  có một lần mở nguồn chậm; tính thời gian từ lúc trao link, không mở sẵn
  nguồn và không trộn với cấu hình TED/song ngữ.
- Dùng một không gian app sạch, riêng cho mỗi mã thử; chỉ mở màn hình đầu.
  Buổi sau giữ đúng bản cài và dữ liệu của mã đó. Không khôi phục bản sao,
  đưa thẻ vào sẵn, bật phân tích từ xa, thay giờ hoặc mở sẵn màn ôn.
- Chỉ lưu mã vị trí `S01` đến `S05`; không đưa tên, email, ID thiết bị,
  cấp độ chi tiết, ảnh, âm thanh, câu người học, thời điểm tuyệt đối hoặc
  ghi chú tự do vào CSV. Dữ liệu thực không được đặt trong Git.

## Đồng thuận và quyền rút lui

Đọc: “Chúng tôi đang thử xem ứng dụng có dễ dùng không, không chấm trình độ
của bạn. Có hai buổi; chúng tôi chỉ ghi thời lượng, có cần giúp hay không
và có hoàn thành nhiệm vụ hay không. Không ghi âm/quay màn hình. Bạn có
thể bỏ qua, dừng hoặc yêu cầu bỏ dữ liệu mà không cần giải thích. Bạn có
đồng ý tham gia không?”

Chỉ khi người học đã đồng ý, đánh dấu ô của họ là `consented`. Khi rút lui,
xóa dữ liệu và liên kết có thể gắn với ô theo yêu cầu; nếu được phép giữ trạng
thái vô danh, chỉ để `withdrawn` và xóa mọi trường đo của ô. Không dùng người
khác để thay một ô đã vào mẫu. Nếu không thể giữ ngay cả trạng thái vô danh,
dừng chấm lô này; giữ kết quả là chưa đủ căn cứ thay vì đoán số đồng thuận.

## Buổi 1: tự lưu trong 180 giây

1. Trao link và mốc câu đã khóa rồi đọc đúng [phiếu người học](participant.md).
   Bắt đầu đồng hồ tại thời điểm người học được trao link và bắt đầu nhiệm vụ,
   gồm cả thời gian mở video hay đợi tải. Dừng ở lần đầu lưu **đúng** cụm,
   nghĩa VI và câu nguồn, không dừng ở lần bấm Lưu sai.
2. Không chỉ tên nút, nhắc bước, làm hộ hoặc cho một người thêm thời gian.
   Nếu phải hỗ trợ, đánh dấu `yes` dù họ làm được sau đó. Có thể dừng phép
   đo rồi giúp ở chế độ hỗ trợ; không biến phiên hỗ trợ thành điểm đạt.
3. Ghi số giây dương đến 3 chữ số thập phân nếu có lưu đúng, kể cả trên
   180 giây. Khi muốn đo lố ngưỡng, cho cả nhóm cùng giới hạn kết thúc đã
   khóa trước. Không cần ghi thời gian nếu chưa lưu đúng. Lỗi nguồn thực
   ghi `source_unavailable`, không đổi video rồi tính kết quả.
4. Sau khi đã dừng đồng hồ, hỏi “Bước nào làm bạn chậm hoặc khó hiểu nhất?”
   Có thể ghi một nhóm vấn đề (nguồn, lời, tra, lưu, khác) trong sổ riêng nếu
   người học đồng ý. Không ghi nguyên lời hoặc nhắc lại cách thực hiện cho
   tới khi xong buổi sau.
5. Hẹn buổi sau vào **ngày lịch kế tiếp theo giờ địa phương đã khóa**,
   không giới thiệu đường dẫn đến thẻ hoặc giao bài về nhà trước buổi sau.

## Buổi sau: tự tìm lại đúng câu từ thẻ ôn

1. Đúng cùng mã, app và dữ liệu; mở màn hình đầu như quy định. Đọc phần buổi
   sau trong phiếu; không đưa lại link, mốc câu hay cho xem phiếu chuẩn của
   điều phối. Quan sát người học tự đi từ thẻ ôn đã lưu tới câu gốc; người
   điều phối chỉ đối chiếu video và khoảng cue đã chốt, không nhìn qua log.
2. Tìm đúng từ tìm kiếm chung, lịch sử, link ngoài hoặc ngồi xem lại video
   từ đầu **không** thay cho tự tìm câu qua thẻ ôn. Không cần can thiệp lịch
   ôn để làm thẻ xuất hiện. Chỉ ghi `found` nếu mở đúng cue qua thẻ và thực
   sự nghe lại được; ghi có trợ giúp tách riêng trong cột `day2_help`.
3. Không quay lại ghi `no_show`. Ngày sai hoặc phiên không quan sát đúng
   ngữ cảnh ghi `not_measured`; không đổi giờ hoặc ghép hai lượt khác mã.

## Sổ thu gọn và chấm

Sao chép [template.csv](template.csv) vào nơi giữ riêng, điền đủ năm ô. Chỉ
chia sẻ **JSON tổng hợp** sau quy trình duyệt, không đưa phiếu khóa bài hoàn
chỉnh, biên bản riêng hoặc nhóm năm dòng ra ngoài.

| Cột | Giá trị hợp lệ |
|---|---|
| `slot` | S01–S05, đủ và không trùng |
| `consent` | `pending`, `consented`, `withdrawn` |
| `day1` | `pending`, `saved`, `not_saved`, `source_unavailable`, `not_measured` |
| `day1_seconds` | Giây dương, tối đa 3 chữ số thập phân khi `saved`; còn lại để trống |
| `day1_help` | `yes` / `no` khi `saved` / `not_saved`; còn lại để trống |
| `day2` | `pending`, `found`, `not_found`, `source_unavailable`, `no_show`, `not_measured`, `not_applicable` |
| `day2_help` | `yes` / `no` khi `found` / `not_found`; còn lại để trống |

`not_applicable` dùng khi buổi 1 không có thẻ đúng để tìm lại. Với
`pending` hoặc `withdrawn` ở cột đồng thuận, mọi cột phiên phải để trống.
Phiên mở dở dùng `pending`; khi kết thúc mà thiếu dữ liệu, đánh dấu đúng
trạng thái thay vì hỏi người học sau đó để tái tạo phép đo.

```sh
python3 tools/learner-study/score.py /đường/dẫn/riêng/quan-sat.csv
```

Kết quả `meets_threshold` chỉ xuất hiện khi năm ô đã kết thúc và ít nhất
**cùng bốn ô** đạt cả hai: tự lưu đúng trong ≤180 giây và tự tìm lại đúng
câu qua thẻ ôn ở buổi sau. Một ô có trợ giúp, vắng, rút lui hoặc lỗi nguồn
không cộng vào tử số. Không loại ô khỏi mẫu số 5, không gộp hai nhóm 4/5
khác nhau. Công cụ chỉ chấm bản quan sát đã xác nhận; không xác minh đồng
thuận thay người điều phối, không thu dữ liệu và không làm app gửi telemetry.
