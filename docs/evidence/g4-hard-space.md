# G4: thiếu chỗ thật ở hai thời điểm khác nhau

**Đạt trên AVD arm64/API 36.** App từ main sau PR #4 (`3b4e9435dfc7460bd59f6d85865220eee09ca30a`), không thay hàm kiểm tra dung lượng. Thẻ, lịch ôn và gói video tạo qua UI làm đối chứng. So sánh digest của cả ba, gồm từng file gói. Chỉ `no_backup/packs` được mount tmpfs 4.194.304 byte trên AVD riêng có SELinux Enforcing. Room, cache và toàn bộ phần còn lại của /data ở filesystem gốc.

| Thời điểm | Quan sát |
|---|---|
| Trước tiền kiểm | Có 1 thẻ và 1 gói video. Dung lượng trống 3.948.544 byte. File giữ chỗ của fixture để lại 524.288 byte. Bấm **Tải chỉ âm thanh** cho asset 42.554 byte: ngưỡng sản phẩm là trống **lớn hơn 1.091.130 byte**. UI báo “Không đủ dung lượng.”. Chỉ video hiện sẵn sàng, 0 staging, digest không đổi. Đóng file giữ chỗ: trở về 3.948.544 byte trống. |
| Sau tiền kiểm, đang ghi | Cũng media đó nhưng qua origin HTTPS localhost có Content-Length. Bấm tải trong UI, nhận prefix 8.192/42.554 byte, UI báo 8 KiB, thực có file .part/audio 8.192 byte và 0 row audio. Trống 3.940.352 byte. Giữ socket mở; fixture chiếm nốt đúng chỗ trống trong tmpfs rồi nguồn gửi phần còn lại. Không ngắt mạng hoặc ném exception giả. |
| Lúc ghi lỗi | Tại 0 byte trống, syscall đối chứng 1 byte của cùng UID trả errno 28. Riêng tracer theo tiến trình app thấy **write vào chính .part/audio, yêu cầu 8.192 byte, trả -1 ENOSPC**. UI báo “Tải bị gián đoạn hoặc hết chỗ. Chưa lưu gói.”. Dọn staging trả lại 8.192 byte khi file giữ chỗ vẫn mở. Thư viện chỉ hiện gói video sẵn sàng; 0 row audio, không file/thư mục mồ côi, digest giữ nguyên. |
| Giải phóng và tải lại | Chỉ đóng file giữ chỗ của fixture, trống trở lại 3.948.544 byte. Force-stop riêng app, PID mới xác minh digest và Thư viện chỉ có video. Bấm tải lại audio từ cùng URL fixture; 1 GET, 42.554 byte đúng SHA-256, 2 gói sẵn sàng trong UI, còn 3.899.392 byte trống, thẻ/lịch/gói cũ không đổi. |

**Tái lập** trên AVD Google APIs/API 36 userdebug **mới, chỉ dùng cho phép thử**, không dùng máy thật hoặc AVD có dữ liệu. Cần Android SDK, JDK 17, OpenSSL như [fixture HTTPS hiện có](g4-partial-transfer.md).

```sh
OLT_DISPOSABLE_AVD=TEN_AVD_RIENG tools/partial-transfer-avd.sh emulator-PORT hard-space
```

Runner kiểm tên, serial, qemu, API, trạng thái trống, mount riêng và SELinux. Test kiểm dung lượng trần và khác filesystem cha **trước khi** ghi file giữ chỗ; không dùng freeBytes giả, không giảm mức dự phòng 1 MiB của app. Chỉ nguồn audio của bài mẫu được thay bằng fixture HTTPS trong pha đang ghi; nút tải, OkHttp, filesystem, Room, UI trạng thái đều là luồng thật. Test tự kiểm errno của syscall đối chứng; bằng chứng syscall riêng của downloader trong bảng là quan sát bổ sung từ strace trên AVD local, không giả định CI có trace này. Lượt đầu gắn tracer từ bước chuẩn bị đối chứng bị timeout khi chờ nghĩa, chưa tới ca thiếu chỗ, không tính đạt. Lượt có số liệu gắn tracer sau khi đã tạo đối chứng.

Hai pha instrumentation đạt 1/1 mỗi pha ở lượt local. Đã unmount và xóa AVD sau đo; /data không bị đổ đầy. Không chạy lại bài học offline đầy đủ vốn đã có ở phép ngắt TLS. Không suy kết quả cho quota theo UID, mất điện, cạn toàn bộ điện thoại hoặc Pad.
