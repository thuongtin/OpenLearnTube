# Từ nghe câu đến tự sửa cách nói

Đối chiếu [Enjoy 3d79913](https://github.com/zuodaotech/everyone-can-use-english/tree/3d799132046993eade5a364ddd1e557906854eda/enjoy/src) với OpenLearnTube f45bacd, ngày 12/12/2026. Đọc PRD mục 1, execution-notes, mã nguồn hai bên. AVD API 36 riêng, bản debug mở lạnh 1.356 ms tới Hôm nay. Đây là kiểm khởi động, không phải nghiệm thu bài học trên Pad.

| Luồng Enjoy và dữ liệu | OpenLearnTube trước thay đổi | Giá trị, công sức, riêng tư |
|---|---|---|
| Phát đoạn, đổi tốc độ, lặp, thu theo đoạn (renderer/context/media-shadow-provider.tsx), không cần AI | Watch, CueStop có nghe/lặp và tô từ, thiếu thu | Tự nghe nhịp, vừa, mic nhạy cảm |
| WaveSurfer và so cao độ cục bộ, không phải AI | Chưa có | Nhìn nhịp nghỉ và lên giọng, lớn, giữ PCM trong RAM |
| main/azure-speech-sdk.ts dùng Azure Speech với audio và câu chuẩn, trả đánh giá từng từ | Không có điểm phát âm | Phản hồi chi tiết, lớn, rủi ro cao. Không suy điểm từ pitch hay lỗi ASR |
| use-transcribe: Whisper cục bộ hoặc audio tới OpenAI/Azure | Phụ đề YouTube, Cohere Transcribe 2 Nano cục bộ, căn từ | Giữ đường offline, thêm lựa chọn khi thiếu lời, lớn, audio cloud nhạy cảm |
| use-ai-command: dịch và phân tích câu, chat qua model cấu hình trong ai-settings-provider, gồm Enjoy /api/ai, OpenAI hoặc Ollama; nội dung tới endpoint được chọn | LookupUi tra từ/cụm, SenseRanking và nghĩa tự ghi, chưa giải thích bằng LLM | Hiểu nghĩa trong câu, vừa, lộ câu nếu bật cloud |
| Chat, hội thoại nhiều lượt và đọc lời bằng TTS (use-chat, use-speech, mặc định EnjoyAI openai/tts-1) | Giọng Android offline đọc từ, chưa chat | Luyện đối đáp, lớn, lịch sử và văn bản có thể rời máy |
| Vocabulary, notes gắn đối tượng, lưu bản thu để theo dõi luyện tập, không bắt buộc AI | Sổ từ gắn câu, SRS, quiz, tiếp tục video, thiếu nhật ký ghi âm và ghi chú riêng | Giữ lịch ôn hiện có, vừa, thấp khi lưu tại máy |

## So giọng

Enjoy src/utils.ts dùng Pitchfinder AMDF sensitivity 0.05 rồi bỏ điểm lệch quá 20% trung bình lân cận. media-current-recording.tsx lấy kênh 0, vẽ contour lên vùng câu gốc. Android nên dùng PCM mono 16 kHz, cùng trục thời gian để thấy nói nhanh/chậm, bỏ khoảng im lặng. Không gửi mic cho dịch vụ tạo phụ đề.

## Gemini cho phụ đề

[Audio](https://ai.google.dev/gemini-api/docs/audio) minh họa yêu cầu model sinh mốc MM:SS từng đoạn, không cam kết timestamp chính xác từng từ. Tối đa 9,5 giờ/prompt, 32 token/giây. [Files](https://ai.google.dev/gemini-api/docs/files): inline cho request nhỏ, trên 100 MB dùng Files API (2 GB/file, 20 GB/project, tự xóa sau 48 giờ). Ưu tiên WAV inline từng đoạn ngắn, kiểm mốc tăng và nằm trong đoạn, cộng offset rồi dùng căn từ tại máy, không thay track tốt khi lỗi. [Giá Standard Gemini 3.1 Flash-Lite](https://ai.google.dev/gemini-api/docs/pricing): 0,50 USD/triệu token audio, 1,50 USD/triệu token đầu ra gồm thinking. Một giờ khoảng 0,0576 USD riêng audio.

Khả thi cho bản nháp, không thay timing từ trực tiếp. Chưa có key và tập chuẩn nên chưa kết luận bên nào chính xác hơn. So cùng clip có lời chuẩn thủ công, tách caption tác giả và tự động, đo WER, sai số biên câu và từ trung vị/p95, tỷ lệ thiếu mốc. Cohere không mất phí API; YouTube không cần tải audio lên Google lần nữa.

## Ưu tiên

- P0: waveform câu gốc và ghi so giọng cục bộ, không lưu mic.
- P1: giải thích từ/cụm, dịch và ngữ pháp trong bảng tra qua OpenAI/Anthropic tự chọn; Gemini tạo lời nháp có xác nhận riêng.
- P2: hội thoại, ghi chú, gợi ý thẻ trước khi lưu; chỉ chấm phát âm khi có đánh giá đối chiếu người thật.

## Mở video và đọc bản dịch (18/12/2026)

Thiết kế dựa theo Enjoy: [use-transcribe.tsx tại 3d79913](https://github.com/zuodaotech/everyone-can-use-english/blob/3d799132046993eade5a364ddd1e557906854eda/enjoy/src/renderer/hooks/use-transcribe.tsx#L238-L330) dùng `setOutput` để gọi tên công việc đang chạy và báo lỗi theo thao tác. OpenLearnTube dùng tên bước thật thay vì phần trăm ước lượng. Không mô phỏng một lần chạy Whisper khi người học chỉ mở video.

- `Desk.openRequest` kiểm tra gói trên máy khi cần. Nếu không dùng được nguồn cục bộ hoặc luồng đang phát, ứng dụng mở bài mẫu hoặc lấy liên kết phát và danh sách phụ đề từ YouTube. Sau đó ứng dụng đọc dữ liệu bài, đợi trình phát, lưu lời có sẵn, cập nhật vị trí xem và phát. Bước nhanh có thể hoàn tất trong một khung hình.
- Sau khi mở, Media3 có thể đang đệm trong lúc chế độ Học tải các phụ đề được liệt kê. VI là phụ đề có sẵn, không phải yêu cầu dịch tự động. Tạo phụ đề trên máy là thao tác riêng. Lỗi nguồn bị giới hạn không kích hoạt yêu cầu lại ngay.
- `Transcript.translation` chọn một cue theo thời gian trùng, không ghép hai cue. `Transcript.parse` giữ ngắt dòng của TTML. Thẻ học dùng `oneLine` khi hiển thị VI, kể cả dữ liệu cũ, để chiều rộng thật quyết định ngắt dòng. Danh sách lời chỉ hiển thị EN. Màu secondary trên surfaceContainerLow đạt 5,90:1 ở giao diện sáng và 9,98:1 ở giao diện tối.
