# EvilCore Android

**Язык:** [English](README.md) | Русский · [Безопасность и прозрачность](SECURITY.md) · [Чек-лист проверки](CHECK.ru.md)

Минималистичный open-source VLESS VPN-клиент для Android на Kotlin, Jetpack Compose и `Xray-core` (`AndroidLibXrayLite`).

## Возможности

- **VLESS** поверх **TCP**, **gRPC**, **WebSocket** и **XHTTP** (`none`, `tls`, `reality`)
- Импорт подписки по ссылке, из буфера обмена, по QR-коду или через deep link `evilcore://add`
- TCP-пинг, проверка задержки внутри туннеля (`URL test`) и автовыбор лучшего узла
- Раздельное туннелирование: обход по доменам/IP/CIDR и обход выбранных приложений (`addDisallowedApplication`)
- Плитка быстрых настроек (Quick Settings) и уведомление со скоростью и кнопками управления
- Тёмная/светлая тема, зимнее оформление (снег и гирлянда), языки RU/EN

## Требования

- Android 8.0+ (API 26), target SDK 35
- JDK 17
- Android SDK Platform 35

## Сборка

1. Скачайте `libv2ray.aar` в `app/libs/`:

```powershell
.\scripts\fetch-libxray.ps1
```

2. Запустите юнит-тесты и соберите debug APK:

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
```

### Релизная подпись

Укажите параметры ключа в `local.properties` (не добавляйте этот файл в git):

```properties
evilcore.keystorePath=keystore/your-release.jks
evilcore.keystorePassword=...
evilcore.keyAlias=...
evilcore.keyPassword=...
```

Либо передайте переменные окружения `EVILCORE_KEYSTORE`, `EVILCORE_KEYSTORE_PASSWORD`, `EVILCORE_KEY_ALIAS`, `EVILCORE_KEY_PASSWORD` и выполните:

```powershell
.\gradlew.bat assembleRelease -x lintVitalAnalyzeRelease -x lintVitalRelease
```

## Лицензия

MIT — см. [LICENSE](LICENSE).
