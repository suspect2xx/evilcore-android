# EvilCore Android

**Language:** English | [Русский](README.ru.md) · [Security & Transparency](SECURITY.md) · [Verification Checklist](CHECK.md)

Minimalist open-source VLESS VPN client for Android built with Kotlin, Jetpack Compose, and `Xray-core` (`AndroidLibXrayLite`).

## Features

- **VLESS** over **TCP**, **gRPC**, **WebSocket**, and **XHTTP** (`none`, `tls`, `reality`)
- Subscription import via URL, clipboard, QR code, or `evilcore://add` deep link
- TCP ping, in-tunnel URL test, and automatic best-server selection
- Split tunneling: domain/IP/CIDR bypass + per-app bypass (`addDisallowedApplication`)
- Quick Settings tile and live traffic notification
- Dark/light theme, winter snowfall & garland overlay, RU/EN localization

## Requirements

- Android 8.0+ (API 26), target SDK 35
- JDK 17
- Android SDK Platform 35

## Build

1. Download `libv2ray.aar` into `app/libs/`:

```powershell
.\scripts\fetch-libxray.ps1
```

2. Run unit tests and build the debug APK:

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
```

### Release Signing

Configure signing in `local.properties` (never commit this file):

```properties
evilcore.keystorePath=keystore/your-release.jks
evilcore.keystorePassword=...
evilcore.keyAlias=...
evilcore.keyPassword=...
```

Or pass `EVILCORE_KEYSTORE`, `EVILCORE_KEYSTORE_PASSWORD`, `EVILCORE_KEY_ALIAS`, `EVILCORE_KEY_PASSWORD` via environment variables, then run:

```powershell
.\gradlew.bat assembleRelease -x lintVitalAnalyzeRelease -x lintVitalRelease
```

## License

MIT — see [LICENSE](LICENSE).
