# Tiền kiểm học liệu cho nghiên cứu trên alpha ab76cb3

**Chưa thử với người học, chưa khóa bài.** Hai lựa chọn được phân biệt từ trước
trong [phiếu điều phối](../../tools/learner-study/facilitator.md): TED để kiểm
khả năng dùng phụ đề song ngữ; Stanford là lựa chọn chỉ có lời EN. Không dùng
lượt AVD để điền thời gian người học hoặc thay nghiệm thu Pad.

## TED: không chọn cho cấu hình song ngữ

Ngày 07/12/2026 (+07), AOSP API 36 arm64 riêng, không GMS, mạng thường, không
có gói tải, lời lưu hay thẻ trước khi mở. [Đúng APK debug CI `ab76cb3`](handoff-ab76cb3.md),
SHA-256 `d446a7f5e902fe62221bb450d1ea67ade97e058aaa904a98a59c48139053a465`
khớp trước và sau cài. Một Android Share mở `eIho2S0ZahI`, một lần bật Học:
nhận 229 cue EN và 247 cue VI. Đọc cục bộ các cue app đã lưu, đối chiếu
21 cặp có chồng thời gian trong cửa sổ mốc EN từ 18 đến 75 giây, không chọn
được câu phù hợp cho bài song ngữ trong cửa sổ này.

Tại mốc player 44.123 ms, cây trợ năng Android cho thấy đồng thời câu EN
`[43.876, 49.108)` và dòng VI `[43.493, 46.204)`. Hai đoạn giao 2.328 ms
nhưng không cùng nghĩa: câu EN nói về các thói quen ai cũng có thể mắc, dòng
VI đã sang ví dụ nói xấu người vắng mặt. Đây là một xác nhận UI ở vị trí
khác cue đầu từng lệch, không phải bằng chứng mọi cue đều lệch. Sau khi thấy
lỗi, nút Ẩn VI đổi thành Hiện VI mà không gửi thêm Share hay bấm Học lại.

Dừng trước khi nhập nghĩa hoặc lưu thẻ, không thay cue để tính đạt, đã dọn
AVD. [Đối chứng timestamp nguồn ở phiên trước](g2-live-ttml-before-parser.md)
phân biệt dữ liệu nhận từ nguồn và parser; phép này không ước lượng một
độ dịch chung cho cả video, không đổi parser hay tự căn lại phụ đề. [Luồng
lưu từ đơn và ôn qua TED](g1-f2-live-alpha-ab76cb3.md) vẫn là bằng chứng kỹ
thuật riêng, không chứng minh bài này phù hợp cho nghiên cứu song ngữ.

## Stanford: ứng viên EN-only đã qua tiền kiểm lưu và mở lạnh

Trong AVD API 36 riêng, sạch, không GMS, trên cùng APK kiểm SHA lúc cài,
dùng một Share cho `UF8uR6Z6KLc` và một lần bật Học. Đây là [lựa chọn EN-only
đã ghi từ trước](learner-stanford-ui-46a77bc.md), không thay ID TED để tính
đạt song ngữ. Nhận 244 cue EN thủ công, không có VI. Chọn cue
`[35.559, 41.559)`, nghe một lần dừng ở 41.605 ms (+46 ms theo MediaSession,
không phải sai số loa). Qua UI mở rộng thành `graduated from college`, nhập
nghĩa thử không dấu rồi lưu một thẻ. Room xác nhận nguồn, câu, span và nghĩa
thử đúng; lịch ở revision 0.

Lượt đầu công cụ xử lý mã thoát 1 của `pidof` sau khi đóng app như ngoại
lệ, nên chưa kiểm bước mở lại ở lượt này. Không coi đó là lỗi khôi phục của
app. AVD lượt đầu đã dọn; giữ kết quả dừng riêng.

Sau khi sửa bộ điều khiển để đối chiếu tiến trình bằng danh sách PID, một AVD
sạch khác trên đúng APK thực hiện một Share và một lần bật Học cho cùng ID,
không có gói offline. Lại nhận 244 cue EN; dừng nghe một lần ở 41.588 ms
(+29 ms theo MediaSession), lưu đúng duy nhất một thẻ, lịch revision 0.
Xác minh tiến trình cũ đã dừng và tiến trình mới khác PID. Qua Ôn, lật thẻ,
bấm **Nghe lại đoạn gốc** rồi đồng ý mở nguồn một lần: MediaSession PLAYING
đúng ID và đúng **35.559 ms** (+0 ms so với đầu cue). Sau đó Room vẫn giữ
lịch và chưa có sự kiện ôn; không đổi đồng hồ. Verifier thoát 0; AVD đã dọn.

Stanford là **ứng viên EN-only đã qua tiền kiểm kỹ thuật trên alpha**, không
phải kết quả ngày hai của người học. Chỉ khóa bài khi người điều phối xác
nhận đúng bản cài, nguồn, thiết bị được phép và đồng thuận; giữ nguyên tiêu
chí cùng 4/5 người đạt hai bước. Không dùng thời gian công cụ làm kết quả
người học, không dùng đồng hồ media để suy ra âm thanh thực tế.
