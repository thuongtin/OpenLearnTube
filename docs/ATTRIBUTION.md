# Nguồn và giấy phép

- Mã ứng dụng: GPL-3.0, xem LICENSE. [NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor/releases/tag/v0.27.1) GPL-3.0-or-later; [nanojson fork](https://github.com/TeamNewPipe/nanojson) MIT; jsoup MIT; Rhino MPL-2.0; Protobuf BSD-3-Clause. AndroidX/Media3, Kotlin và OkHttp: Apache-2.0. Gradle wrapper theo giấy phép Gradle. Xem thêm các notice gốc được đóng trong dependency.
- [Enjoy tại commit nguồn](https://github.com/thuongtin/everyone-can-use-english/tree/7b3ae1dd6500ea8adee3f32c79b1d8708b8ace05/enjoy/dictionaries): chỉ đóng gói archive EN→VI nguyên trạng. 118.926 khóa, SQLite 47.419.392 byte. Xem [NOTICE](../app/src/main/assets/dictionary/NOTICE.md), manifest, editorial-corrections.json và toàn văn CC BY-SA 4.0 cùng thư mục. Nguồn văn bản: cộng tác viên Wiktionary tiếng Việt; trích xuất Wiktextract/Kaikki; các thay đổi lọc và biên tập do Enjoy thực hiện. Ứng dụng hiển thị nguồn mục từ.
- Bài mẫu “At the station”: 3 câu do dự án viết, giọng tổng hợp bằng [Flite 2.2](https://github.com/festvox/flite/releases/tag/v2.2), hình testsrc2 tự sinh. Xem tools/make-sample.sh và assets/licenses/Flite.txt. Dự án cấp quyền phân phối mẫu này cùng mã GPL-3.0. Không đóng gói nội dung YouTube hoặc URL stream có hạn.

Archive giữ nguyên byte và SHA-256; tên asset en-vi.archive tránh AAPT tự giải nén file có hậu tố .gz.
