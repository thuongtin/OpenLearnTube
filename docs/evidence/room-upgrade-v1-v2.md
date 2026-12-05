# Room 1 → 2: cập nhật tại chỗ, 05/12/2026

**Đạt trên AVD API 36, không qua SAF.** SQLite của app v1 có dữ liệu học thật sự do fixture tạo. Sau cập nhật APK cùng chữ ký và lần mở lạnh đầu tiên, nội dung cả bảy bảng cũ và hai file của gói giống trước cập nhật; bảng mới `Bookmark` ban đầu rỗng.

| APK debug đã cài (org.openlearntube.android, 0.1.0-alpha, versionCode 1) | SHA-256 của base.apk | Room identity hash trên máy |
|---|---|---|
| [Commit v1 cuối trước migration](https://github.com/thuongtin/OpenLearnTube/commit/7f7fa60e8974078bd95be72a7d77223d9df08731) | `cb389acf9fc33e63e4addd5c66d93413681723428fcc72f6ba84959499890a5f` | `3a5f8bff33fbd7d58cd14aefbc59df94` |
| [Main 5bfa945](https://github.com/thuongtin/OpenLearnTube/commit/5bfa945195b48f70aa0827da5a6db4205115a7c3) | `06d281249da2cf783f1860597d4febf5e64f6cb408ebeed6157e65425ed5ea34` | `ae459a6d96fea250671f0e1f0f18642f` |

**Quy trình và đối chứng**

1. Build riêng từng commit bằng JDK 17 và `:app:assembleDebug`, chỉ cấu hình chữ ký thử cho hai APK. Kiểm bằng apksigner: cùng fingerprint SHA-256 `66261e83cb16452358c8642b91c8f3e2204498fdd97dc5c3069319da3f6ff9d3`. Không phân phối các APK thử.
2. Cài v1 lần đầu trên AVD riêng, không mạng. Qua UI bài mẫu, chọn cụm, nhập nghĩa fixture, lưu, tải gói **video có tiếng** kèm EN/VI, lật thẻ và chấm Nhớ. Harness đặt player tạm dừng ở 3.300 ms để có mốc không bằng 0. Lần đầu harness yêu cầu cuộn nút Hôm nay vốn không cuộn được; phần chấm được thực hiện qua UI từ thẻ và gói đã lưu, không xóa/seed lại.
3. Force-stop riêng app; đọc bản sao DB kèm WAL nếu có và hash file trong thư mục gói. Cài `adb -s SERIAL install -r --user 0 v2.apk`, **không gỡ hoặc clear**, mở lạnh qua launcher. UID và firstInstallTime giữ nguyên, lastUpdateTime và SHA của base.apk đổi. Home hiển thị 0 đến hạn / 1 lượt ôn / 1 mới. Dừng và đối chiếu trước khi mở lại bài (player sẽ cập nhật checkpoint khi phát).
4. Cả hai bản: `PRAGMA integrity_check=ok`, không có vi phạm khóa ngoại. `user_version` đi từ 1 sang 2, identity, cột, chỉ mục và khóa ngoại khớp [schema export](../../app/schemas/org.openlearntube.StudyDb) tương ứng. So hàng theo **toàn bộ cột**: Lesson 1 (3.300 ms), CaptionTrack 2, Cue 6, Card 1, ReviewState 1 (revision 1), ReviewEvent 1, OfflinePack 1. SHA-256 từng tập hàng giống nhau, không chỉ trùng số đếm. Hai file giữ nguyên: video `7e4e70e6ca54bc9bed2740c0d1157b4aed2f26fbea0d923f4d38c2721aca1b73`, lesson.json `e4afabd33b7b16d8ddd0a1758707711b458e4e38caf6d0a68a02de9dbdc0edd5`.
5. Kiểm chức năng mới riêng: Thư viện báo gói sẵn sàng, mở **Học gói**, bấm **Đánh dấu bài**; nút chuyển thành **Bỏ đánh dấu bài**. Sau mở lạnh, Thư viện vẫn có bookmark, nghĩa đã lưu và gói hợp lệ. DB có 1 bookmark đúng bài; thẻ, lịch, sự kiện và file gói không đổi. Vị trí lúc này đã tiến do chủ động mở gói, không dùng mốc này để đánh giá migration.

**Regression CI:** [StudyMigrationTest](../../app/src/androidTest/java/org/openlearntube/StudyMigrationTest.kt) tạo DB riêng từ export v1 với dữ liệu ở từng bảng, chạy migration production bằng Room MigrationTestHelper, xác minh schema v2, dữ liệu, khóa ngoại và bảng Bookmark ghi được. Assets schema và thư viện helper chỉ nằm trong androidTest. Đây là regression ở tầng DB, không thay phép cập nhật APK nêu trên. Chưa suy rộng sang app khác chữ ký, downgrade, thiết bị thật hay dữ liệu cá nhân.
