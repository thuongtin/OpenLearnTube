# G2: APK CI sau khi chuẩn bị từ điển lúc bật Học

**Cải thiện lần tra đầu trong một cặp đo; G2 vẫn mở.** Không cài
hay đo trên Pad trong phiên này. Bản sửa [PR #23](https://github.com/thuongtin/OpenLearnTube/pull/23)
chuẩn bị tệp từ điển trên IO khi chọn Học, vẫn dùng cùng lớp xác minh và
cho phép tra thử lại khi chuẩn bị lỗi. Không thay ngưỡng nghiệm thu.

## Binary và luồng học ngoại tuyến

[APK debug của CI, run 47516562438](https://github.com/thuongtin/OpenLearnTube/actions/runs/47516562438/artifacts/15930504772),
ứng dụng bên trong có SHA-256
`4c8a444032a1f523cbd6eb9d3051829a9b793d75f24429d8acdd89d5c00c4930`.
Đã so khớp manifest CI và APK trích từ hệ thống sau cài.
HEAD PR `f779ee6c2d78ed14e6a5a4971f7a467f6e206d42` và main
`0e08f9547c4f99078196624d7d545d75ef0aba77` cùng cây
`32e21036e2106835e917f088900a658be5841c51`. Bản test CI SHA-256
`27f04019cedc1fa111dc053931d7057acb41f9af8b1ddda33acba01342e06423`
cũng khớp sau cài.

Trên AVD API 36 arm64 2 vCPU, bốn pha chức năng đạt: tải thực qua nút
(287 gói tin đi ở UID ứng dụng), học hai loại gói sau mở lạnh ở airplane
và khi mạng còn bật (cả hai ca UID có 0 Rx/Tx), quiz không đổi lịch ôn,
phát hiện rồi xóa gói lỗi giữ lại dữ liệu học. Bài đo tra từ điển thứ năm
đã warm-up DB, dùng Compose click và callback frame sau nghĩa xuất hiện
trong semantics: **p95 508,275542 ms**, 12/30 trên 300 ms. Assertion
giữ nguyên và trả thất bại; không tính 4/4 pha thành đạt toàn bộ.

## Tách lần tra đầu bằng chạm tọa độ và stream hình AVD

Hai AVD mới, offline; không chép sẵn dictionary. Chỉ seed gói và DB
fixture chưa có thẻ. Probe ngoài APK chạm 30 từ và xác nhận đúng nghĩa
đầu mỗi từ qua cây UI. Frame stream có clock elapsed-realtime, sai số
đối chiếu PTS tối đa 0,137 ms. So khớp glyph ở vùng chữ cố định với
đối chứng âm trước khi chạm và ổn định dương sau khi đọc nút.

| APK CI | Lần đầu: khoảng thấy glyph khớp mẫu | Mẫu vượt đối chứng | Cận dưới p95 của mẫu chữ cố định |
|---|---:|---:|---:|
| dfe1f87, trước sửa | (1.225,937; 1.459,967] ms | 28/30 | 501,413 ms |
| f779ee6, bản sửa | (347,753; 364,510] ms | 26/30 | 383,246 ms |

Mẫu chuyển tiếp không ổn định để trống. Cận dưới là giá trị cận lớn
thứ hai trong tập đối chứng đạt, tương ứng nearest-rank 29/30; không
nội suy p95 chính xác. Đây là vùng chữ ở tọa độ cố định, không phải
thời điểm sớm nhất mắt có thể đọc chữ trong lúc bảng dịch chuyển. Mỗi
cấu hình chạy một lần có quay; không suy rộng chênh lệch thành mức
cải thiện chắc chắn hoặc năng lực máy thật.

## CI API 36

[Lần đầu](https://github.com/thuongtin/OpenLearnTube/actions/runs/47516562438/job/145663973738)
crash ở `LibraryActionsUiTest#deleteOne`, Compose
`performMeasureAndLayout called during measure layout`, trước khi
suite hoàn tất. Chạy đúng cả hai APK CI trên AVD arm64 mới: **6/6**
pha Library, có lưu/mở lại và xóa riêng. [Lần chạy lại GitHub API 36](https://github.com/thuongtin/OpenLearnTube/actions/runs/47516562438/job/145665379073)
đạt cùng head và không đổi mã hoặc test; lần đầu vẫn được ghi nhận,
chưa định vị nguyên nhân. Bản merge có 9 job Android và Devin đạt,
0 thread mở.

Số đo là AVD; còn 30 từ tới frame và đo đầu ra loa trên Pad. Không
thay G1, G6 hoặc nghiên cứu 5 người. Bản quay và dữ liệu fixture giữ
cục bộ. Manifest SHA-256 biên bản chạm:
`b0cfae35a04db14726dddb688113580d973924909f0ee125facaa877e5879255`;
manifest lượt học:
`4aa988d1d2748fb0016792b45f921392f2a5ab9f00fa05e3ec99b2060f882e3c`.

## Đối chứng ART bằng APK release cục bộ

Đây là bản non-debuggable ký lab từ main 0e08f95, không phải APK CI và
không phải bản phát hành. Bốn AVD sạch kiểm cùng checksum sau cài và
cùng fixture 30 từ. Hai cặp đảo thứ tự giữa ART run-from-apk và ép
speed, kiểm trạng thái ART thực. P95 tới lúc probe tìm được nghĩa
trong semantics giảm 106,583 và 443,274 ms; median mẫu chữ hợp lệ từ
lượt 9 tới 30 giảm 27,929 và 26,958 ms. Trong cặp thăm dò, ít nhất
29/30 mẫu của speed có nghĩa thấy trước 300 ms theo ảnh, với cận trên
p95 269 ms; lượt đầu của cặp vẫn chậm hơn đối chứng theo mẫu chữ.
Hai số đo không thay thế cho nhau.

Đủ cơ sở làm phép thử Baseline Profile đóng gói, không dùng lệnh ép
compile làm giải pháp phát hành. G2 và Pad chưa đổi trạng thái.
SHA-256 manifest của phép ART: f163adb4d557fbbd476788032abf96e66f2384d5eff02ce1e674db6620ebc555.

## Kết quả Baseline Profile đóng gói

Ứng viên giữ nguyên app DEX và thêm 778 quy tắc từ 12 thao tác trên
bài mẫu đi kèm. APK gốc đã có quy tắc thư viện. Bốn AVD API 36 arm64
sạch kiểm cùng fixture 30 từ khác; cài APK kèm Dex Metadata, xác nhận
trạng thái ART `speed-profile` với lý do `install-dm` trước khi mở app.
Không dùng ép biên dịch đầy đủ thay cho profile đóng gói.

| Thứ tự cặp | Median vùng chữ các lượt 9–30, gốc → ứng viên | Lần đầu, gốc → ứng viên | Số mẫu ảnh hợp lệ, gốc → ứng viên |
|---|---:|---:|---:|
| Gốc trước | 200,249 → 210,782 ms | 261,193 → 247,396 ms | 28 → 28/30 |
| Ứng viên trước | 197,616 → 202,597 ms | 422,296 → 403,399 ms | 28 → 29/30 |

Tất cả lượt tra đúng nghĩa qua cây UI. Không có p95 ảnh chính xác do
mẫu mơ hồ. Cả hai chênh lệch median đi ngược mức cải thiện ít nhất
25 ms đã đặt trước. Không đưa profile ứng viên vào app; G2 vẫn cần
đo 30 từ và nghe biên câu trên Pad. SHA-256 manifest biên bản cục bộ:
`24a8b88ce5fcdac9ae8f3dda691efb0491a7db0b92ad5ca91588558863770896`.
