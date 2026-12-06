# F7: Nghe mẫu dừng ở câu đã lưu

Ngày 06/12/2026. AVD API 36 ARM64 riêng, không phải Pad và không dùng video hoặc dữ liệu người học. Fixture có media dài khoảng 9 s, cue cần nghe kết thúc ở 6.000 ms.

| Phép kiểm | Kết quả |
|---|---|
| Baseline `f32ff0d`, bài mẫu cục bộ ở chế độ máy bay | Nghe mẫu phát sang câu kế và tới EOF ở **9002 ms** (STATE_ENDED); bài hồi quy thất bại đúng assertion vị trí. |
| Bản sửa, APK debug thường | Bắt đầu trong cue, Media3 chọn track tiếng, rồi dừng tại **6026 ms** (STATE_READY và playWhenReady=false). Back về đúng câu và câu trả lời đang nhập; sửa sai rồi đúng mà lịch ôn không đổi, 0 sự kiện ôn. |
| Bản sửa, APK lab có trust riêng loopback ở AVD | Chọn Ở lại không gọi resolver hoặc HTTP. Chọn Mở YouTube mới gọi resolver fixture, URL đầu trả HTTP 410 sau đúng một GET. Bấm Lấy liên kết phát mới thì media chọn track tiếng và dừng tại **6053 ms**; lịch và thẻ giữ nguyên. Test khác xác nhận khi xác nhận mở lại một luồng HTTPS vẫn khỏe, giữ luồng đó và dừng ở đúng câu. |
| Rollback trên bản sao riêng | Tree sạch, APK app trùng từng byte với baseline. Cùng test phát lại tới EOF (**9004 ms**) và thất bại đúng assertion vị trí. |

APK debug thường có SHA-256 `3b3211ca84a2d8ee6d53cc646c79b33b78b9054f34db6112a6f0d527a7384752`, đối chiếu với byte APK cài trong AVD. Phép TLS dùng source sản phẩm cùng bản sửa `c642239`, chỉ thêm chứng chỉ riêng ở bản lab dùng một lần; không phải ca YouTube live. Suite chuẩn đạt 4 test, suite lỗi nguồn đạt 6 test. Số đo là playhead Media3, không phải đo âm thanh ở loa hay bằng chứng đóng gate G2 hoặc nghiên cứu G6.
