# Verification & Self-Check Guide

**Language:** English | [Русский](CHECK.ru.md)

Use this checklist to verify the repository contents, build the APK from source, and test core functionality.

## 1. Repository & Privacy Check
- [ ] Confirm `local.properties`, `keystore/`, and `*.jks` are not committed (`git ls-files`).
- [ ] Inspect `app/src/main/AndroidManifest.xml` — only VPN, network, notifications, camera (QR), and launcher app queries are declared.
- [ ] Inspect `app/build.gradle.kts` — no analytics, ad SDKs, or third-party telemetry dependencies.

## 2. Build & Unit Tests
```powershell
.\scripts\fetch-libxray.ps1
.\gradlew.bat testDebugUnitTest assembleDebug
```
- [ ] All unit tests in `SubscriptionAndCacheTest` pass.
- [ ] Debug APKs are generated in `app/build/outputs/apk/debug/`.

## 3. Device Functional Check
- [ ] **Subscription import**: paste URL, scan QR, or open `evilcore://add?url=...`.
- [ ] **Node connection**: test VLESS (`tcp` / `ws` / `grpc` / `xhttp`) with `tls` or `reality`.
- [ ] **Per-app bypass**: add an app in Settings → Bypass, verify it reconnects if active and routes directly outside the VPN.
- [ ] **Domain/IP bypass**: verify `.ru` / custom CIDR rules bypass the tunnel when enabled.
- [ ] **Quick Settings tile**: toggle VPN from the Android notification shade.
- [ ] **UI & Theme**: switch Dark/Light theme, RU/EN language, and check snowfall + garland rendering.
