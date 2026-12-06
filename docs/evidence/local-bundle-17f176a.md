# APK debug cục bộ của bản ghép 17f176a

**Build sạch và kiểm bản cài khớp checksum trên AOSP API 36 không GMS.**
Bản ghép cục bộ `17f176a8ce0bc44cae54edea434909ba2c242409` chưa push; đây không phải APK do GitHub CI, bản phát hành hay bản ký cập nhật Pad. Cây mã `c2c020811e885659cb23046c9c9fb78fcdd56493`, giữ nguyên cả 223 tệp trong bản sao dùng để build.

| Bước | Kết quả |
|---|---|
| Lệnh README Gradle, cache và Android home riêng trống, JDK 17, SDK 36 | Exit 0; 76 task được thực thi trong 129,42 s thực. JUnit unit: 27 đạt, 1 YouTube opt-in bỏ qua, 0 lỗi. Restore fixture và 11 ca bộ chấm tổng hợp cũng đạt trên host. |
| Cài mới cả hai APK trên AOSP API 36 riêng | Không GMS. SHA-256 của từng base.apk đã cài khớp file trước khi cài. Màn kiểm dùng dữ liệu thử. Cả hai APK đúng chứng chỉ debug dùng riêng cho phép đo. |
| Suite Android mặc định trên APK vừa tạo | Runner kết thúc `OK (48 tests)`, không bật các pha opt-in; không suy số đó thành mọi bài thuộc các lane tùy chọn. |
| Thử gọi trực tiếp ca F1 HTTPS lab trên APK chuẩn | Wrapper trả exit 1 vì thiếu resource `raw/g4_origin` ngay khi dựng origin, trước khi thử phát. Manifest/resource xác nhận test CA riêng không được đóng gói. Dùng [lane lab có TLS](g1-buffering-status-rc78.md) để kiểm F1; mã ứng dụng F1 của bản ghép trùng mã đã đạt 7/7 ca lab, hai APK không đồng nhất. |

- APK debug: `7a774909277f100bc71f92f2d6b3846c0445634a4320bb88e7fff6fdc8689181`.
- APK instrumentation: `7e2567b8012d5405b40456e701639f48931381562d128e0c7e428fb8ccff4323`.
- AVD riêng đã dọn. Không dùng APK này thay phiên YouTube thật, đo loa, kiểm Pad hoặc nghiên cứu người học. Không lấy chứng cứ APK của bản ghép để đổi cột CI của PR #78.

SHA-256 của biên bản tổng hợp cục bộ `VERIFICATION.txt`: `d9f504cf10c6757a887d78cd15f4ead274b0c4a7eb321ddb05f2d4460401d85b`.
