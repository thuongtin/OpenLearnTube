# Xiaomi Pad Mini: nguồn media và phụ đề là hai kết quả độc lập

Ngày 05/12/2026, build gốc 560a942, APK CI đang cài có SHA-256 `368e3264450cc2cda64e4b303e2c05a28bad3f5a6e70a0af8f9b78985d3e2ebe`. Một lần mở ID đã chọn `jNQXAC9IVRw` bằng UI trên màn Mika riêng. Quan sát exception và mã HTTP bằng debugger của chính tiến trình app; không đổi trạng thái hoặc kết quả trả về tại breakpoint. Không ghi body, request URL, header hoặc thông tin tài khoản.

| Mốc | Chứng cứ gốc |
|---|---|
| Extractor v0.27.1 | Sáu response đầu trả HTTP 200; đường resolve đã chọn được stream dùng được rồi mới vào hàm phụ đề. HTTP 200 tự nó không chứng minh player đã phát. |
| Lần từ chối đầu | Response thứ bảy trả **HTTP 429** tại `YoutubeSource.get → resolve/track`, Source.kt:77. Đây là request phụ đề, không phải HTTP 429 quan sát từ stream media hay LOGIN_REQUIRED. |
| Kết quả app | Cờ thread-local được ném lại tại catch của track (:79), rồi operation (:56); UI báo nguồn từ chối, chưa vào trình phát. Không thử lại hoặc đổi ID. |
| Sửa | Phát media mặc định không yêu cầu phụ đề. Nạp phụ đề ở bước học hoặc chuẩn bị gói offline; phụ đề bị từ chối không làm hỏng stream đã resolve. Từ chối thật từ endpoint media vẫn là lỗi chặn. |
| Đối chứng | Unit test cho 401/403/429, trạng thái playability bắt buộc so với trường metadata, EN còn khi thiếu VI và dừng đọc caption sau 429. AVD API 36 dùng media được phép để kiểm vào player trước khi nạp lời và chính sách không retry/fallback lỗi media. Các kết quả này không thay cho phát mạng trên Pad. |
