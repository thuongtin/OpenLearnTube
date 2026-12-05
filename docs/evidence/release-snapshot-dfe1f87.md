# Snapshot dfe1f87: APK CI sau sửa vị trí phát

**Alpha.** [Tải APK debug](https://github.com/thuongtin/OpenLearnTube/actions/runs/47511930594/artifacts/15929402874). Tệp sau giải nén `app-debug.apk` có SHA-256 `39148af9b0daa40ece329bb9f86ebfd3602258e2f142c2a90f8e7844bee3e433`; đã kiểm bằng `shasum -a 256 -c SHA256SUMS`. Không phải APK cập nhật bản chính đã cài trên Pad.

[CI](https://github.com/thuongtin/OpenLearnTube/actions/runs/47511930594) đạt 9/9 job lần đầu, gồm instrumentation API 24/35/36. Devin Review đạt và không còn luồng review mở trên HEAD `7c8d663388b592405088134c4a27a8fd25334a43` của [PR #20](https://github.com/thuongtin/OpenLearnTube/pull/20). Git tree của HEAD này và main sau merge `dfe1f87893bacbc16c53d05cb37e9a917271f269` cùng là `ea443e9d02f54bfc5de119042b8538bd3328183a`. Merge không tạo Release/tag mới.

[Biên bản race checkpoint](g1-checkpoint-race.md) mô tả dòng Room bị luồng cũ ghi đè từ 3.200 thành 6.200 ms và phép kiểm sau sửa vẫn giữ đúng 3.200 ms. Phép học ngoại tuyến đầu-cuối và p95 bảng nghĩa ở [snapshot e83d7ae](release-journey-e83d7ae.md) dùng chính binary cũ; không chuyển kết quả đó sang APK mới, máy Pad hoặc người học.
