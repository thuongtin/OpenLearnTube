# Android Share và phụ đề YouTube trực tiếp, 05/12/2026

Main `c5ce144`, NewPipe Extractor v0.27.1, APK debug build từ checkout này trên AVD API 36 mới. Android Share truyền một ID định trước `jNQXAC9IVRw`. Dữ liệu học trống và không có gói tải của video này.

| Bước | Kết quả |
| --- | --- |
| Mở lúc 22:41:19 +07 | Media HTTPS vào player, chọn cả track hình và tiếng, vị trí 538 ms lúc 22:41:23, không có lỗi player ở mốc này. Không đo đầu ra loa. |
| Bật Học đúng một lần | Request EN đầu tiên trả HTTP 429, adapter ghi CAPTION_EN / req=1 / DENIED. Không gửi thêm request lời VI. UI báo chưa tải được lời EN. |
| Phần chưa đạt | Không có cue EN để nghe theo câu, tra/lưu, ôn hoặc mở lại đoạn. Không thử lại và không đổi ID. Vẫn giữ kết quả phát của lượt này riêng với kết quả học bằng bài mẫu. |

Probe chỉ ở androidTest cục bộ, không sửa mã ứng dụng. Build thành công; instrumentation báo một ca chưa đạt, runner exit 10; AVD đã dọn. SHA-256 APK debug `cda8ba15331ee417f6df2940a420180f5e43d4bd957984df961096a5a9519263`. Manifest chứng cứ cục bộ `g1-live-study-c5ce144-20261205/SHA256SUMS`: `28c07c7df55d38fe76c405c3ab498d983974909f5976fe72ab4919ceeac2ab89`. Không đính kèm URL media ký, bản sao lời video hay log thô.
