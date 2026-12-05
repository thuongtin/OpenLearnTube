# F1: Android Share sở hữu trạng thái của liên kết đang mở

Trên bản `ec36925`, trước hết mở lời nhắc xác nhận nguồn trực tuyến cho một câu chưa có gói offline. Gửi Android ACTION_SEND text/plain thật tới Activity đang chạy, với liên kết cố định không phải YouTube. UI đã cập nhật lỗi liên kết nhưng vẫn để một lời nhắc "Mở nguồn trực tuyến?" của yêu cầu trước. Probe offline thất bại ở assertion lời nhắc phải biến mất, không bấm xác nhận hay gọi nguồn.

Bản sửa chuyển xử lý Share về cùng ViewModel với yêu cầu nguồn: bỏ prompt và kết quả cũ, kết thúc bảng tra theo đúng đường điều hướng, và khi liên kết không hợp lệ hủy request cũ cùng quyền ghi tiến độ/lỗi hoặc thử lại. Liên kết hợp lệ vẫn dùng đường `open` hiện có. Không đổi parser nguồn, không thử lại tự động, không ảnh hưởng phiên phát đang giữ.

AVD API 36 riêng, chế độ máy bay: **5/5 instrumentation** gồm lời nhắc cũ, đóng bảng tra để trở về đúng phiên phát, lỗi của request cũ hoàn tất muộn, cùng hai ca cạnh tranh request đã có. Không thay bằng chứng YouTube live hoặc Pad.
