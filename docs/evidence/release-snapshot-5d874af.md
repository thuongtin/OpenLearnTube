# APK CI đã đối chiếu: main 5d874af

[Tải APK debug](https://github.com/thuongtin/OpenLearnTube/actions/runs/47533059382/artifacts/15937874365). Sau giải nén, `app-debug.apk` có SHA-256:

```text
c6034b8ff402f4480644a4aece6989afbb61a69d71ca6686f45c445528125820
```

Đối chiếu SHA-256 của ZIP với metadata của đúng workflow run trên GitHub, rồi kiểm checksum bên trong và chữ ký APK v2. Package `org.openlearntube.android` 0.1.0-alpha (1), API tối thiểu 24, target 35. HEAD CI `9e61ba8f7d1ed60882f597857611bc33ef20a3d1` và main `5d874af62fda26098f2cdc17a955f41e8978b673` có cùng Git tree `e6b1645a1823c60c458eb1848cdc568bd91caf2c`.

[PR #35](https://github.com/thuongtin/OpenLearnTube/pull/35): 11 job Android, gồm API 24/35/36, ba ca caption và [HTTPS chunked](g4-chunked-integrity.md); Devin xanh đúng HEAD, không còn thread mở. Snapshot debug này không cài trên Pad và không phải bản phát hành.
