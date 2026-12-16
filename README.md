# EvilCore Android

Minimalist VLESS VPN client for Android built with Kotlin, Jetpack Compose, and `Xray-core` (`AndroidLibXrayLite`).

## Features

- **VLESS** over TCP, gRPC, WebSocket, and **XHTTP** (`none`, `tls`, `reality`)
- Subscription import via URL, clipboard, QR code, or `evilcore://add` deep link
- TCP ping and automatic best-server selection + in-tunnel URL test
- Split tunneling (domain/IP/CIDR bypass + per-app bypass)
- Quick Settings tile and live traffic notification
- Dark/light theme, RU/EN localization

## Requirements

- Android 8.0+ (API 26), target SDK 35
- JDK 17
- Android SDK Platform 35

## Build

Fetch `libv2ray.aar` into `app/libs/` and build:

```powershell
.\scripts\fetch-libxray.ps1
.\gradlew.bat assembleDebug
```

### Release signing

Configure signing in `local.properties` (never commit this file):

```properties
evilcore.keystorePath=keystore/your-release.jks
evilcore.keystorePassword=...
evilcore.keyAlias=...
evilcore.keyPassword=...
```

Or pass `EVILCORE_KEYSTORE`, `EVILCORE_KEYSTORE_PASSWORD`, `EVILCORE_KEY_ALIAS`, `EVILCORE_KEY_PASSWORD` via environment variables.

## License

MIT — see [LICENSE](LICENSE).
