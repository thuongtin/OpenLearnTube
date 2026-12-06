# F1: lỗi phát sau khi đã mở bài

**Phạm vi:** màn Xem/Học trên AVD riêng API 36, không phải bước tìm hoặc resolve video. Ở main `7eafa34`, Media3 đã có error code và HTTP status nhưng cả chín trường hợp trong bảng đều hiện cùng câu “Không phát được media. Kiểm tra kết nối hoặc gói đã tải.” và nút “Mở lại nguồn”.

| Tín hiệu từ Media3 và hệ thống | UI sau sửa |
|---|---|
| Chế độ máy bay, không có activeNetwork, tên miền fixture không phân giải được | Báo thiết bị không có kết nối mạng. Nếu vẫn có mạng, lỗi kết nối chỉ nói không kết nối được tới nguồn, không kết luận thiết bị offline. |
| HTTPS nhận GET nhưng không trả header trước read timeout | Báo hết thời gian chờ. |
| HTTP 404 / 410 | Báo **liên kết media** không khả dụng và đúng mã. Không suy rằng video đã bị xóa hoặc cả trang video bị chặn. |
| HTTP 401 / 403 | Báo nguồn media từ chối và mã. Không mời đăng nhập hay thử ngay trong player. |
| HTTP 429 với Retry-After | Báo giới hạn lượt phát, khuyên quay lại sau. Không đặt lịch retry, không mời bấm thử ngay. |
| HTTP 200, body không đọc được như media | Thông báo chung về lỗi phát, không gán lỗi mạng hoặc video đã xóa. |
| Đã mở gói cục bộ, Media3 không đọc được file | Báo lỗi media cục bộ, không đề nghị kiểm mạng. |

**Thử lại không đổi nguồn.** Với lỗi có thể thử lại, “Thử phát lại” chuẩn bị lại chính MediaSource bị lỗi, giữ vị trí hiện tại. Không resolve lại, không chuyển ngầm sang gói đã tải cùng bài hoặc quay sang mạng khi gói lỗi. Đây không phải làm mới link hết hạn. Chính sách Media3 dừng retry/fallback cho 401/403/429 vẫn giữ: origin ghi nhận một GET mỗi ca, cả trước và sau. Không ngoại suy sang toàn phiên hoặc các thao tác khác. Trước lần tinh chỉnh 410 dưới đây, 404/410 và timeout sinh bốn GET (gồm retry mặc định trước khi lỗi cuối được giao lên UI); không tính đây là bốn lần người dùng bấm.

**Lấy liên kết mới khi link cũ vẫn trả 404/410.** Trên bài trực tuyến, người dùng có thể bấm riêng “Lấy liên kết phát mới”. App chỉ resolve lại đúng ID đang mở, giữ vị trí cũ và dùng cùng player. Không tự gọi extractor, không đổi sang một bài/gói khác, và không hiện nút này khi nguồn trả 401/403/429 hoặc khi đọc gói cục bộ. “Thử phát lại” vẫn dùng nguyên link cho sự cố tạm thời.

Đối chứng AVD API 36: HTTPS loopback cũ luôn trả 410, kể cả sau “Thử phát lại”; baseline `ae6ad0c` không có nút lấy link mới. Trên bản sửa, một lần bấm tạo đúng một resolve bổ sung cho cùng ID; URL cũ không nhận thêm GET và URL mới phát cả hình lẫn tiếng, bắt đầu ở **3.204 ms** từ mốc 3.200 ms. Một hàng lịch sử, thẻ và lịch ôn được giữ. Test chỉ thay biên resolver bằng fixture; không gửi request tới YouTube.


**HTTP 410 kết thúc lần tải của URL đó.** Trên AVD API 36, khi HTTPS loopback luôn trả 410, trước sửa Media3 tự gửi **4 GET** cho một lần mở. Sau sửa chỉ có **1 GET**; bấm chủ động “Thử phát lại” thêm đúng **1 GET**. Bấm “Lấy liên kết phát mới” thực hiện đúng một resolve bổ sung, URL cũ không nhận GET nữa, hình và tiếng trở lại tại 3.204 ms từ mốc 3.200 ms. Không đổi thẻ hoặc lịch ôn. Đối chứng 404 vẫn có bốn GET, 429 vẫn có một GET. 5/5 ca player đạt trên cùng ứng viên; bản rollback khôi phục bốn GET. Không coi đây là phép YouTube live.

**Khi thao tác lấy link mới bị từ chối.** Nếu media hết hạn (410) rồi yêu cầu lấy link mới bị giới hạn (429), app báo giới hạn và không đưa lại nút lấy link, phát lại link cũ hoặc thử lại chung cho chính mục phát đó. Đóng thông báo không mở lại các nút. Lượt mở nguồn độc lập vẫn hoạt động; không áp một quy tắc chặn toàn app. Ca kiểm phát sinh HTTP 410 thật từ HTTPS loopback, sau đó callback resolve trả fixture `SourceDenied(429)`. Đây không phải HTTP 429 trực tiếp từ YouTube. Kiểm cùng `MediaItem`, checkpoint 3.200 ms, tổng hai lượt resolve gồm lượt mở ban đầu và lần bấm lấy link; không thêm GET cũ sau khi bị từ chối.

**Cách kiểm.** Cho người dùng mở bài mẫu; harness cung cấp URL HTTPS localhost vào player thật của app sau bước chọn bài. Origin gửi status thực, giữ kết nối không trả header, gửi bytes không phải media, hoặc trả MP4 hình và tiếng do dự án sở hữu. Không gọi extractor/YouTube, không dùng URL ký, không ném exception giả. Ca offline chạy sau force-stop với airplane mode trên chính AVD, kiểm không có activeNetwork; không dùng loopback làm bằng chứng mất mạng. Thẻ đối chứng và gói video tạo qua UI. Khôi phục origin sau 404, bấm nút thử lại: chọn cả track hình và tiếng, playhead tăng từ 3.200 ms trên URL mạng ban đầu, còn nguyên row lịch sử, thẻ và lịch ôn. Với gói đã qua kiểm manifest, dịch chuyển tạm file fixture **sau khi player mở gói** để tạo lỗi đọc thực; khôi phục file trước khi bấm thử lại. Không đưa lỗi kiểm manifest hoặc thiếu phụ đề vào nhóm lỗi player.

**Tái lập** trên AVD Google APIs/API 36 mới được dành riêng cho phép thử (JDK 17, Android SDK, OpenSSL). Anchor TLS chỉ có trong checkout debug tạm của harness. APK bình thường không thêm trust fixture.

```sh
OLT_DISPOSABLE_AVD=TEN_AVD_RIENG tools/partial-transfer-avd.sh emulator-PORT player-errors
```

Không phát hành, không chạy bài trên Pad hoặc dùng AVD của phép G6 hai ngày. Không suy lượt mở máy thật, khóa màn hình hay trải nghiệm người học từ phép này.
