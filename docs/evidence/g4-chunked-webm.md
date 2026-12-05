# G4: gói audio WebM bị cắt khi HTTPS kết thúc bình thường

Fixture tự tạo từ bài mẫu của dự án, mã hóa lại Opus trong WebM:

```sh
ffmpeg -i app/src/main/assets/sample/audio.m4a -map_metadata -1 -vn -c:a libopus -b:a 24k -fflags +bitexact -flags:a +bitexact -f webm app/src/androidTest/assets/g4/audio.webm
```

Máy chủ TLS loopback trả HTTP 200 chunked có terminal chunk, không gửi Content-Length; dữ liệu nguồn có header track và Segment khai báo kích thước. Trước sửa, MediaExtractor thấy track và app commit 8192/22857 byte vào gói âm thanh. Phép chỉ đọc kích thước Segment khai báo, không đổi chọn luồng, HTTP hay SHA hiện có; định dạng container theo [RFC 8794](https://www.rfc-editor.org/rfc/rfc8794.html#section-6) và [RFC 9559](https://www.rfc-editor.org/rfc/rfc9559.html).

Trên AVD API 36 arm64 ở chế độ máy bay, đúng 8192 byte bị từ chối, không có hàng Room hoặc gói tạm và không thay thẻ/gói cũ. Lần phục hồi tại cùng nguồn tải đủ 22857 byte khớp SHA, có lời VI, nút Học gói mở file cục bộ và Media3 chọn audio rồi phát. Hai lượt HTTP thuộc đúng server fixture; không gọi nguồn YouTube. Đối chứng unit chấp nhận cả Segment khai báo độ dài và Segment hợp lệ không khai báo độ dài. Khi không biết độ dài thì chưa có căn cứ để phát hiện mọi kiểu cắt ngắn; phép này cũng không thay kiểm đầu ra loa hoặc tải trên Pad.

Tái lập trên một AVD riêng với `OLT_DISPOSABLE_AVD=<name> tools/partial-transfer-avd.sh <explicit emulator serial> chunked-webm`.

## Segment không khai báo độ dài, Cluster vẫn khai báo

Ngày 06/12/2026, dùng cùng fixture và chỉ đổi trường độ dài Segment 8 byte sang unknown size. Cluster đầu tiên khai báo payload byte 453–13865; đầu vào kết thúc sạch ở byte 8192 nằm bên trong Cluster. HTTP 200 có terminal chunk, không có Content-Length hoặc byte length từ metadata. Không gọi YouTube.

- Trước sửa, AVD API 36 arm64 commit 8.192/22.857 byte và test thất bại đúng assertion gói bị cắt.
- Sau sửa, 1/1 test cho Segment unknown và 1/1 cho Segment có độ dài đều loại gói thiếu. Lượt đủ 22.857 byte khớp SHA, giữ nguyên lịch/thẻ/gói cũ, mở bằng nút Học gói, chọn audio từ file cục bộ và playhead tiến khi chế độ máy bay. Hai phiên dùng máy ảo riêng.
- Kiểm phạm vi các con trực tiếp có kích thước khai báo theo [EBML §6.2](https://www.rfc-editor.org/rfc/rfc8794.html#section-6.2), tối đa 4.096 header. Không suy ra mất phần đuôi nếu nguồn kết thúc đúng ranh giới phần tử; phần tử con unknown size vẫn do extractor xử lý. Kiểm không thay cho nghe qua loa, tải trên Pad hay chứng minh nguồn gửi đủ mọi phần.

Tái lập ca mới với `OLT_DISPOSABLE_AVD=<name> tools/partial-transfer-avd.sh <explicit emulator serial> chunked-webm-stream`.
