# OpenLearnTube: quyết định nghiệm thu PRD 2.0

**Alpha, chưa đủ điều kiện gọi MVP hoàn tất.** Mã ứng dụng của các lượt kiểm trước là [main sau PR #2, 06aaf9ff4c8da1def18b2170b33032d2391248b2](https://github.com/thuongtin/OpenLearnTube/commit/06aaf9ff4c8da1def18b2170b33032d2391248b2), 0.1.0-alpha (1). Không có tag/commit phát hành mới. Phép G4 bổ sung lấy [main sau PR #3](https://github.com/thuongtin/OpenLearnTube/commit/747a00137bc72536a8e99fbf1d9596efda32eaef) làm baseline. CI API 35 từng crash lúc dispose sau quiz; khi chạy lại đạt, chưa định vị nguyên nhân. Xem [biên bản và 15 lần tái hiện](docs/evidence/quiz-dispose-api35.md). Không thay app, dữ liệu hoặc cài đặt trên Pad và không lặp lại phiên một giờ.

Nguồn sự thật: [PRD](docs/PRD-OpenLearnTube.md), [tổng hợp gốc](docs/ACCEPTANCE.md), [ba ID trên Pad](docs/evidence/turner-playback.md), [AVD mới: UI, mạng, hiệu năng](docs/evidence/avd-release-journey.md). “Đạt” chỉ áp dụng cho phép thử ghi trên cùng hàng.

| Tính năng | Bằng chứng đang có | Phần không được suy ra |
|---|---|---|
| F1 Xem và tiếp tục | Ba ID cố định trong player QA trên Pad. [Phân loại lỗi sau khi vào player và thử phát lại đúng nguồn](docs/evidence/f1-player-errors.md) trên AVD. Fixture riêng: 60:09,357 nền, điều khiển hệ thống. Khôi phục lịch sử ngắn lệch 40 ms. | Không phải một phiên dài có đủ khóa, mạng, nghe và mở lại. |
| F2 Học theo câu | 20/20 mốc TTML; có seek, lặp/one-shot ở AVD; hai gói được mở lại có EN/VI đúng. Nguồn thiếu lời vẫn có thể phát. | Đầu ra số của Media3 trên AVD có cận sai số lớn nhất 210 ms (PCM) và 199 ms (AAC); chưa đo loa Pad; không thay caption bị 429 bằng dữ liệu giả. |
| F3 Tra và lưu | UI Pad chọn ticket/pick up; Compose tra và lưu nghĩa theo ngữ cảnh. Bộ 30 từ đo tới frame hiển thị trên AVD có cả lượt đạt và không đạt. [Ba cấu hình giọng EN trên AVD](docs/evidence/f3-voice-lookup.md): thiếu giọng vẫn chọn/lưu nghĩa và phát đúng câu mẫu từ media; đóng bảng giữ nguyên trạng thái và mốc phát. | Chưa có phép đo p95 UI Pad, chưa kết luận trải nghiệm TTS khi thiếu giọng cho mọi thiết bị. |
| F4 Sổ từ và ôn | Room đóng/mở vẫn giữ thẻ và lịch; trùng span cập nhật, khác cue tách. UI lật/chấm và SRS 1/6 ngày; Quên/reset, chống chấm hai lần. | Kiểm lịch bằng đồng hồ thử không chứng minh trí nhớ người học. |
| F5 Gói offline | Từ DB rỗng, bấm hai nút thật; HTTPS fixture gồm media và TTML. Mở lại airplane ở tiến trình mới: audio-only và video+audio đều tìm đúng câu, tra được; ngắt TLS giữa body và hủy qua UI không để lại gói giả hoặc mất thẻ. Trên AVD, UI từ chối khi tiền kiểm thiếu chỗ và dọn gói khi write thật trả ENOSPC. | Chưa có trọn chuỗi tải UI hai gói trên Pad. HTTPS dùng đầu vào nguồn cố định, không phải tải từ UI YouTube. |
| F6 Lịch sử và tiến độ | Trên Pad số lượt ôn và thẻ mới còn sau restart, có vị trí; trên AVD UI sau force-stop vẫn dùng thẻ, số lượt không tăng do quiz. | Chưa quan sát buổi hôm sau ngoài thực tế. |
| F7 Quiz ngắn | UI trả lời sai rồi đúng; so sánh lịch trước/sau. Logic có/thiếu nghĩa, đồng nghĩa và nhiễu được kiểm riêng. | Không phải dữ liệu học thật hay đo retention. |

| Gate | Quyết định | Bằng chứng hoặc phép tiếp theo |
|---|---|---|
| G1 | Đạt phát 3/3 và các phép thành phần; gate mở | Đã có 60 phút fixture, không chạy lại ở đây. Cần kiểm trên Pad lúc khóa tự nhiên, nguồn mạng dài, pause/play, mở lịch sử sai số ≤2 s trong điều kiện PRD; nghe trực tiếp nguồn online chưa được xác nhận. |
| G2 | Đạt 20/20; gate mở | UI p95 nearest-rank trên AVD 177,083 / 180,800 / **587,860** / 159,715 / 152,601 ms. Cần 30 từ trên Pad tới khi **bảng nghĩa hiển thị**, ≤300 ms; số Pad 0,146 ms chỉ tới Entry. Đã đo [tín hiệu số của chính app trên AVD](docs/evidence/g2-digital-summary.md), cả hai codec dưới 250 ms; còn tín hiệu âm thanh ở thiết bị thật. |
| G3 | Đạt các phép kỹ thuật đã nêu | Room + fake clock, UI lưu/ôn và restart trên Pad/AVD. Không yêu cầu một buổi nghiên cứu để công nhận test scheduler. |
| G4 | Đạt trên AVD trong phạm vi fixture | UI + hai loại track + song ngữ, process mới không mạng. Gói mất file bị vô hiệu đúng nút; xóa qua UI vẫn hiện câu trên thẻ. [Ngắt nguồn TLS, hủy trong UI, thử lại và học offline](docs/evidence/g4-partial-transfer.md) đã đo trên AVD. Sửa lỗi nhầm Hủy với lỗi mạng. [Thiếu chỗ thực trên mount 4 MiB](docs/evidence/g4-hard-space.md): tiền kiểm và ENOSPC khi đang ghi đều giữ nguyên thẻ/gói cũ; thử lại thành công sau mở lạnh. Pad có probe tải, không coi là Pad tải qua UI. |
| G5 | Đạt phép privacy có mạng trên AVD; gate mở | Đếm riêng UID ở IPv4+IPv6 khi học offline: 0 packet đi, đối chứng HTTPS 304 và 290 ở hai lượt. CI có lane API 24/35, AVD mất/lấy audio focus, Pad chạy core UI. [TalkBack thật trên AVD](docs/ACCEPTANCE.md#g5-talkback): 31 mốc accessibility focus, lưu từ/cụm, ôn, tìm lại câu, gồm chữ 200%. Chưa có người khiếm thị tự tìm bảng nghĩa; automation không thay người dùng. |
| G6 | Đạt logic/quiz trong phiên; gate mở | CI và Pad kiểm đồng nghĩa/thiếu nghĩa, sai/đúng và due không đổi. Còn lần quay lại buổi sau thực, không đổi giờ máy để pass. |
| Nghiên cứu | Chưa đo | Chưa có nhóm 5 người, không tuyển/không liên hệ; dùng [phiếu hiện có](docs/FIELD-TEST.md). Đếm ≥4/5 cùng người tự lưu trong 180 s **và** tự tìm lại câu ở buổi sau. |

### Năm sản phẩm bàn giao

1. **Mã nguồn:** [repo](https://github.com/thuongtin/OpenLearnTube) và commit app nêu trên.
2. **Build/cài:** [README](README.md); chạy archive sạch của commit với JDK 17, SDK 36 và cache dependency: assembleDebug + testDebugUnitTest đạt, 10 test chạy, 1 live opt-in bỏ qua. Không gọi đây là build không cần cache từ lần đầu.
3. **APK và gate:** debug đã cài/đo trên AVD SHA-256 `93fc6b465d70e9a816f6bbe54b21133da9b49f0c57769fdde2ace3a076985885`; debug từ archive sạch `d1ce86c7beeed3f9b4f3d3f94876a7bb106e190e72cf43db5130f1faf9510164`. Hai artifact local tách biệt; APK CI dùng checksum đi kèm artifact của đúng run. Đây không phải APK ổn định đã ký để cập nhật Pad. [Biên bản](docs/ACCEPTANCE.md).
4. **Kiến trúc và vận hành:** [kiến trúc/nâng Extractor/phục hồi nguồn](docs/ARCHITECTURE.md), [schema](app/schemas), [SAF restore](docs/LOCAL-RESTORE.md), [nguồn và license](docs/ATTRIBUTION.md). [Công thức F-Droid](packaging/fdroid/README.md) đã build/scan cục bộ, chưa gửi duyệt.
5. **Issue templates:** [phát](.github/ISSUE_TEMPLATE/playback.md), [lệch phụ đề](.github/ISSUE_TEMPLATE/captions.md), [mất dữ liệu](.github/ISSUE_TEMPLATE/study-data.md). Không đính kèm DB riêng, token, signed URL hoặc bản ghi học.
