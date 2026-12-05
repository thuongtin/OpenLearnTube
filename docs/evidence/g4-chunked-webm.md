# G4: gói audio WebM bị cắt khi HTTPS kết thúc bình thường

Fixture tự tạo từ bài mẫu của dự án, mã hóa lại Opus trong WebM:

```sh
ffmpeg -i app/src/main/assets/sample/audio.m4a -map_metadata -1 -vn -c:a libopus -b:a 24k -fflags +bitexact -flags:a +bitexact -f webm app/src/androidTest/assets/g4/audio.webm
```

Máy chủ TLS loopback trả HTTP 200 chunked có terminal chunk, không gửi Content-Length; dữ liệu nguồn có header track và Segment khai báo kích thước. Trước sửa, MediaExtractor thấy track và app commit 8192/22857 byte vào gói âm thanh. Phép chỉ đọc kích thước Segment khai báo, không đổi chọn luồng, HTTP hay SHA hiện có; định dạng container theo [RFC 8794](https://www.rfc-editor.org/rfc/rfc8794.html#section-6) và [RFC 9559](https://www.rfc-editor.org/rfc/rfc9559.html).

Trên AVD API 36 arm64 ở chế độ máy bay, đúng 8192 byte bị từ chối, không có hàng Room hoặc gói tạm và không thay thẻ/gói cũ. Lần phục hồi tại cùng nguồn tải đủ 22857 byte khớp SHA, có lời VI, nút Học gói mở file cục bộ và Media3 chọn audio rồi phát. Hai lượt HTTP thuộc đúng server fixture; không gọi nguồn YouTube. Đối chứng unit chấp nhận cả Segment khai báo độ dài và Segment hợp lệ không khai báo độ dài. Khi không biết độ dài thì chưa có căn cứ để phát hiện mọi kiểu cắt ngắn; phép này cũng không thay kiểm đầu ra loa hoặc tải trên Pad.

Tái lập trên một AVD riêng với `OLT_DISPOSABLE_AVD=<name> tools/partial-transfer-avd.sh <explicit emulator serial> chunked-webm`.
