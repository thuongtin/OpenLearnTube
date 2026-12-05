# CI: giới hạn kho tải plugin KSP

[Job G4 process-loss ở HEAD e27b4d9](https://github.com/thuongtin/OpenLearnTube/actions/runs/47530176843/job/145705361401) kết thúc trước khi chạy instrumentation: không resolve được marker của KSP `2.1.0-1.0.29`. Một lượt voice-lookup trên PR #29 từng dừng ở cùng tọa độ. Hai log không xác định repo nào gây lỗi, không chứng minh nguồn chính thức bị gián đoạn.

Giữ phiên bản và tọa độ đã ghim. Dùng [Gradle exclusive content filter](https://docs.gradle.org/current/userguide/filtering_repository_content.html) trong `pluginManagement` để cấp riêng nhóm `com.google.devtools.ksp` cho Maven Central, nơi có cả marker và implementation. Google, Maven Central và Plugin Portal vẫn dùng cho các plugin khác theo thứ tự cũ. Không thêm mirror, đổi TLS hoặc bỏ test.

- Đối chứng Gradle 8.13, JDK 17, Gradle home riêng rỗng ở từng lượt. Một Maven repo loopback chỉ trong fixture trả 503 cho marker duy nhất. Baseline gửi 3 yêu cầu tới repo đó và fail (exit 1); bản sửa gửi 0 yêu cầu và lấy marker từ Maven Central (exit 0). Rollback đúng byte khôi phục 3 yêu cầu và exit 1. Đây là lỗi phòng lab, không giả định CI đã nhận 503.
- Project thật, Gradle home rỗng: build APK app, APK instrumentation và unit test thành công, 76 task; 11 unit đạt, một phép live opt-in bỏ qua. Log ghi marker và JAR KSP tải từ Maven Central; JAR khớp byte lấy trực tiếp từ cùng tọa độ.
- Không thay bề mặt hoặc tiêu chí nghiệm thu Android. CI xác minh riêng các fixture dùng kho mới; kết quả đối chứng không bảo đảm Maven Central luôn sẵn sàng.
