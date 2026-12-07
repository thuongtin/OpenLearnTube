# Bàn giao alpha OpenLearnTube: f701d4e

[PR #129](https://github.com/thuongtin/OpenLearnTube/pull/129) · [CI](https://github.com/thuongtin/OpenLearnTube/actions/runs/47736208600) · [APK debug](https://github.com/thuongtin/OpenLearnTube/actions/runs/47736208600/artifacts/16024310664) · [APK instrumentation](https://github.com/thuongtin/OpenLearnTube/actions/runs/47736208600/artifacts/16023786804).

Checkout để build: `f701d4e2df4c49c2c7efdecf2248b6b8365cffd5`. Cây Git `1950be8e0f87bcd0c7841191312d0b2c3d849c8a` khớp GitHub checkout `5f3be7f3f7a0eb2ae4ff14e76f9bdaba63977a69`. Đã vào main qua merge `b77d31e4610505b1fb9f47840ed638947e96933a`. CI đúng HEAD đạt 14/14; Devin xanh và không có thread mở.

| Tệp | SHA-256 của APK, không phải của ZIP |
|---|---|
| Debug CI | `5c251248104c0ee36a6817680e710226190785e9b9515fa1c89d219312db26ce` |
| AndroidTest CI | `67e4e12ec0bf317f29a15abc1e5696803bc1ee7df8b2bc073a493ddbccb2e002` |
| F-Droid unsigned cục bộ | `1d47e6aef9a4dc50a4fa6a0c1fb1f8acb5f122f680ab2c4254d4b2cdd648a1d4` |

Hai APK trong cùng run có cùng chứng chỉ; dùng đúng cặp từ một run. Hai phép runtime chạy trên [APK CI c9c40ac](https://github.com/thuongtin/OpenLearnTube/actions/runs/47734228596/artifacts/16023022295), SHA-256 `90577e7b69724879682975d18137f0a48a6e2d886d39451c7494523e94fe4d30`, đã đối chiếu hash sau cài. Từ `c9c40ac` đến `f701d4e` chỉ đổi một file AndroidTest; đối chiếu 515 mục trong APK ứng dụng CI, khớp byte khi loại riêng chữ ký. Không nói đã cài bản `f701d4e` trên hai AVD. F-Droid pin đúng commit đã build `c9c40ac`.

**CI ô WebM chunked trước lần chạy lại:** [job lần 1](https://github.com/thuongtin/OpenLearnTube/actions/runs/47736208600/job/146356742902) trên Linux x86_64 chạy xong instrumentation: `OK (1 test)`, từ chối file cắt 8.192/22.857 byte, bản đủ khớp SHA, giữ gói và thẻ cũ, phát file audio khi ở chế độ máy bay. Sau đó ADB báo đã nhận lệnh tắt emulator nhưng runner không kết thúc, hết giới hạn 30 phút và phải dọn QEMU còn sống. Không suy ra nguyên nhân gốc chỉ từ log dọn phiên; giữ trạng thái job lần 1 là cancelled, không tính nó là CI xanh. Chỉ yêu cầu chạy lại đúng job trên cùng commit, không đổi bài kiểm hay tăng timeout. [Lần chạy lại riêng ô WebM](https://github.com/thuongtin/OpenLearnTube/actions/runs/47736208600/job/146367523075) trên cùng HEAD đạt; không chạy lại các ô đã xanh.

## Build và đóng gói

Checkout sạch, HOME và Gradle Home trống, JDK 17/SDK 36: 76/76 task, 33 unit test đạt và một live test opt-in bỏ qua. Lint, định dạng metadata, scanner mã nguồn và build F-Droid có scan nhị phân đều thoát 0. Đối chiếu 18 asset nguồn với hai APK, gồm 7 notice phụ thuộc; không ký hay gửi duyệt.

## YouTube live trên APK CI đã đối chiếu

AOSP API 36 arm64, không GMS. Qua Android Share mở một video đã định trước (`eIho2S0ZahI`), nguồn trả 229 cue EN và 247 cue VI. Nghe một lần tới 16.086 ms, cuối cue 16.046 ms theo MediaSession. Tra nghĩa, lưu đúng một thẻ cùng nguồn và mốc, chấm Nhớ tạo đúng một sự kiện với lịch +1 ngày rồi mở lại nguồn tại 13.960 ms, đúng đầu cue. Một lần Share, một lần bấm Học, một lần xác nhận quay về YouTube. Đây là kiểm video trực tiếp, không phải phép đo âm thanh loa.

## Gói offline trên cặp APK CI ban đầu

AVD AOSP API 36 khác, 5/5 pha đạt. Tải hai gói audio/video qua UI từ fixture HTTPS, mở lạnh khi máy bay bật, phát/tua/tra/lưu/ôn và quiz. Gói thiếu file không báo sẵn sàng; xóa gói giữ thẻ. Khi tải, bộ đếm IPv4+IPv6 thấy 325 packet đi từ UID app; khi học từ gói với mạng bật có 0. P95 tra 30 lượt tới callback frame là 227,189 ms. Không thay phép p95 hay đo biên âm thanh trên Pad; kết quả vượt ngưỡng [trên snapshot trước](handoff-1c4a8ba.md) vẫn giữ.

Riêng phép mở lại nguồn: assertion API 35 trước đó báo 3.832 ms khi đọc vị trí hiện tại từ Room; log không ghi riêng mốc mở. Thí nghiệm trên AOSP API 36 cho thấy Room và Media3 mở đúng 3.200 ms rồi checkpoint tăng tới 4.167 ms; bài test mới đọc mốc mở bất biến thay vì vị trí đang thay đổi. Ba ca đạt; đối chứng cố tình mở sai tới 6.222 ms bị test mới bắt. Kết quả này không nới ngưỡng hay thay mã app.

## QA chạy song song trên AVD

**QA chạy song song với bản chính:** Trên AOSP API 36 ở chế độ máy bay, đã cài APK chính lưu trữ của đợt `560a942` và QA cũ, tạo lịch sử thử bằng UI riêng của từng app, rồi chỉ nâng cấp QA lên biến thể cục bộ `f701d4e`. SHA của APK chính đã cài, UID, thời điểm cài lần đầu và SHA của cả file Room lẫn WAL giữ nguyên. QA vẫn hiện bài trên trang Hôm nay sau mở lạnh và giữ mốc 2.048 ms. Hai UID đều bị từ chối khi đọc Room của app còn lại. Đây là dữ liệu thử trên AVD, không xác nhận trạng thái hiện tại hay thao tác cài đặt trên Xiaomi Pad Mini.

## Phần chưa nghiệm thu

- **G1 trên Pad:** dữ liệu QA cũ ghi 3/3 video có frame và AudioTrack và phiên phát nền đủ 60 phút với fixture offline. Hai phép tách riêng; còn kiểm nguồn live dài cùng khóa màn hình và đoạn khôi phục theo PRD.
- **G2 trên Pad:** p95 AVD không thay 30 lượt UI trên máy tham chiếu; còn đối chiếu biên âm thanh thực với ngưỡng 250 ms. Giữ cả lượt AVD vượt ngưỡng.
- **G4/G5 trên Pad:** AVD đã tải và học qua hai gói, nhưng chưa dùng kết quả đó để xác nhận tải qua UI, học khi mất mạng và kiểm trợ năng trên Pad.
- **G6 kỹ thuật:** [hai ngày lịch đã kiểm trên AVD](g6-real-calendar-avd.md). Nghiên cứu riêng chưa đo: cần cùng 5 người đồng thuận, ít nhất 4 người tự lưu trong 180 giây và tự tìm lại đúng câu buổi sau.

Đã dọn các AVD, không thay Pad và không phát hành.
