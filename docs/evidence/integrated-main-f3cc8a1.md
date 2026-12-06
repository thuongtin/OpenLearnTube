# OpenLearnTube: bản tích hợp f3cc8a1 để kiểm thử

**Alpha, chưa nghiệm thu toàn bộ MVP và chưa phát hành.** Snapshot sản phẩm [`f3cc8a1a79f69abce6e10ca4fb799909405917cf`](https://github.com/thuongtin/OpenLearnTube/commit/f3cc8a1a79f69abce6e10ca4fb799909405917cf) thuộc `main`. [PR #93](https://github.com/thuongtin/OpenLearnTube/pull/93) đã merge sau 13/13 job CI, Devin không có finding và không còn luồng review mở. Checkout thực của [run 47660401229](https://github.com/thuongtin/OpenLearnTube/actions/runs/47660401229) là `4c40b8e85fc2143dccde6777f3cbe65b899d48ca`, cùng tree `b9a262d2167b61ab9c9771cf4d4811853de70875` với snapshot.

| Tệp | SHA-256 của APK, không phải ZIP |
|---|---|
| [APK debug CI](https://github.com/thuongtin/OpenLearnTube/actions/runs/47660401229/artifacts/15992655757) | `4cf70e085ecd3c041d135ca225489487031e02ff1635ed2d3b8aa6f43d636d12` |
| [APK instrumentation cùng CI run](https://github.com/thuongtin/OpenLearnTube/actions/runs/47660401229/artifacts/15991819980) | `3406d315e9a5dbeb4debf6fb6b6452866c92bb4dc77192d7b7759c35ff4f319c` |
| F-Droid unsigned cục bộ, không phát hành | `60b52656bb1d19313afc65cc0061dbbe2748b98191937a1457fb291c61363176` |

Hai ZIP khớp digest GitHub; kiểm chữ ký của đúng cặp APK CI. Không dùng chúng để ghi đè app đang cài trên Pad. [Build README](../../README.md) từ checkout sạch, JDK 17 và SDK 36, HOME/Gradle home/Android home trống: 76/76 tác vụ thực thi sau 146,73 giây, 33 unit test đạt, 1 live test opt-in bỏ qua. APK build cục bộ dùng chữ ký debug riêng; không trộn hai cặp APK. [Công thức F-Droid](../../packaging/fdroid/README.md) của cùng cây mã đã qua lint, kiểm chuẩn hóa metadata, scanner nguồn và build có quét APK; không ký hoặc gửi duyệt.

## Phép chạy trên đúng hai APK CI, AOSP API 36 arm64 không GMS

- **F1/F7, nguồn thử:** 14/14 ca, gồm truy vấn đang soạn không bị gửi qua callback Thử lại cũ, mở link qua Share, chuyển yêu cầu nguồn và quiz. AVD riêng ở chế độ máy bay.
- **G4/G5, fixture HTTPS do dự án sở hữu:** 5/5 pha. Kiểm thử bấm nút tải cả hai loại gói qua UI, sau mở lạnh trong máy bay cả hai gói vẫn phát đúng track, tua và tra được; quiz không đổi lịch. Đối chứng gói hỏng không hiện sẵn sàng và xóa gói không xóa thẻ. Ở lượt học từ gói với mạng bật: **0 packet** đi từ UID app; đối chứng tải HTTPS: **309 packet**. Cả hai AVD riêng đã dọn.
- **G2, đo UI trên AVD:** 30 lượt từ thao tác tra tới callback frame hiển thị, p95 **269,796 ms**. Không thay p95 bảng nghĩa và phép nghe từ loa trên Pad.
- **F1 YouTube live:** trên đúng APK debug CI của snapshot, một truy vấn từ UI và một lần chọn nút TED, lịch sử mở đúng ID `eIho2S0ZahI`. MediaSession tiến **2.945 → 5.944 ms**, track hình và tiếng được chọn. Không bật Học; không tính là phép phụ đề, frame trình chiếu hay nghe bằng tai. Lượt trước dừng trước khi mở vì bộ chọn UI không phân biệt được nút duy nhất; không coi đó là từ chối từ nguồn. Giữ [ca TED xuyên suốt của PR #86](pr86-live-study.md) theo đúng phiên bản đã đo.

## Chuẩn bị cập nhật QA, vẫn giữ nguyên Pad

Bản QA cục bộ từ cùng source chỉ thêm suffix package và nhãn, giữ đúng chữ ký QA trước. Cập nhật tại chỗ từ APK QA cũ đã lưu trên AOSP API 36 trong chế độ máy bay, dữ liệu hoàn toàn giả. Giữ UID và lần cài đầu, đủ 8 bảng Room và hash tệp hai gói; gói audio tiến 0 → 801 ms, gói video tiến 543 → 1459 ms sau mở lại. Không dùng APK CI thay bản QA, không kiểm cập nhật máy thật. Dọn cả hai AVD; không sao lưu dữ liệu Pad, không phát hành.

## Hạng mục còn mở

Dùng [ma trận nghiệm thu](../ACCEPTANCE.md), [phiếu thiết bị](../FIELD-TEST.md) và [bằng chứng từng bề mặt trước đó](integrated-main-08ce233.md). G1 còn phiên YouTube dài, khóa và phát nền trên Pad đúng bề mặt; G2 còn biên âm và 30 tra cứu đo ở máy tham chiếu; G4 còn tải hai gói qua UI rồi mở lạnh không mạng trên máy tham chiếu; G5 còn TalkBack, mất audio focus và trace theo phiếu trên Pad. [G6 qua hai ngày lịch](g6-real-calendar-avd.md) đã đạt kỹ thuật trên AVD, không thay buổi sau của người học.

Chưa có số liệu nghiên cứu: cần 5 người đồng thuận và ít nhất cùng 4 người tự lưu trong 180 giây, rồi tìm đúng câu ở buổi sau. Không cài, gỡ, khôi phục hoặc đổi app dữ liệu trên Pad trong phép này; không phát hành.
