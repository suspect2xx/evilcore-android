# Security & Transparency (Why EvilCore Is Not Malware)

**Languages:** English | [Русский](#безопасность-и-прозрачность-почему-evilcore--не-вирус)

---

## English

### What EvilCore Does
EvilCore is an open-source Android VPN client for **VLESS** (`tcp`, `grpc`, `ws`, `xhttp` with `none`, `tls`, `reality`) powered by **Xray-core** (`AndroidLibXrayLite` / `libv2ray.aar`).

It only does what a local VPN client is supposed to do:
1. Downloads your VLESS subscription URL that **you** provide (or import via clipboard / QR code / `evilcore://add`).
2. Creates an Android `VpnService` TUN interface (`EvilCoreVpnService`) and routes traffic through your selected server.
3. Stores your subscription URL locally in `EncryptedSharedPreferences` (`AES256_GCM`) and disables cloud backup (`android:allowBackup="false"`).
4. Contains **no** analytics, **no** ad SDKs, **no** trackers, and **no** telemetry.

### Why Antivirus / Play Protect Sometimes Flags Sideloaded VPN APKs
- **Sideloaded APK**: APKs installed outside Google Play (especially signed with a debug or custom release key) often trigger generic Play Protect warnings.
- **`VpnService` + native Go binary (`libgojni.so`)**: `AndroidLibXrayLite` compiles Xray-core into a stripped/packed Go shared library (`libgojni.so`), which heuristic scanners sometimes flag as "unknown native binary" or "suspicious network tool".
- **App list query (`<queries>`)**: Required by Android 11+ solely to display installed launcher apps in the **Bypass apps** picker.

### Permissions Used (`AndroidManifest.xml`)
| Permission | Purpose |
|---|---|
| `INTERNET`, `ACCESS_NETWORK_STATE` | Fetch subscriptions, run TCP/URL ping checks, and tunnel VPN traffic |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE` | Keep `EvilCoreVpnService` alive while VPN is active |
| `POST_NOTIFICATIONS` | Show live speed and Reconnect/Disconnect controls in the notification |
| `CAMERA` | Scan subscription QR codes (`zxing-android-embedded`) |
| `<queries>` (`ACTION_MAIN` + `CATEGORY_LAUNCHER`) | Populate the per-app VPN bypass list |

### Verify Yourself
You can inspect the entire source code, run `./gradlew testDebugUnitTest`, and build the APK yourself from this repository. See [CHECK.md](CHECK.md).

---

## Безопасность и прозрачность (Почему EvilCore — не вирус)

### Что делает приложение
EvilCore — это open-source Android VPN-клиент для протокола **VLESS** (`tcp`, `grpc`, `ws`, `xhttp` с `none`, `tls`, `reality`) на базе **Xray-core** (`AndroidLibXrayLite` / `libv2ray.aar`).

Приложение делает только то, что должен делать локальный VPN-клиент:
1. Загружает список серверов по **вашей** ссылке подписки (или из буфера обмена / QR-кода / диплинка `evilcore://add`).
2. Поднимает системный `VpnService` (TUN-интерфейс в `EvilCoreVpnService`) и направляет трафик через выбранный сервер.
3. Хранит ссылку подписки локально в `EncryptedSharedPreferences` (`AES256_GCM`) при отключённом облачном бэкапе (`android:allowBackup="false"`).
4. **Не содержит** рекламы, аналитики, трекеров и телеметрии.

### Почему антивирусы или Play Protect могут ругаться на APK
- **Установка не из Google Play (sideloading)**: любой APK с кастомной или debug-подписью может вызывать стандартное предупреждение Play Protect.
- **`VpnService` + нативная Go-библиотека (`libgojni.so`)**: ядро `AndroidLibXrayLite` собрано на Go через `gomobile`, что эвристические сканеры иногда помечают как неизвестный сетевой бинарник.
- **Запрос списка приложений (`<queries>`)**: нужен на Android 11+ только для выбора приложений в разделе **Обход VPN (Bypass)**.

### Зачем нужны разрешения (`AndroidManifest.xml`)
| Разрешение | Зачем используется |
|---|---|
| `INTERNET`, `ACCESS_NETWORK_STATE` | Загрузка подписки, проверка пинга и работа VPN-туннеля |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE` | Стабильная работа `EvilCoreVpnService` в фоне |
| `POST_NOTIFICATIONS` | Уведомление со скоростью и кнопками «Переподключить» / «Отключить» |
| `CAMERA` | Сканирование QR-кода подписки |
| `<queries>` (`ACTION_MAIN` + `CATEGORY_LAUNCHER`) | Список установленных приложений для исключения из VPN |

### Проверка исходников
Весь код открыт: вы можете изучить его, прогнать тесты `./gradlew testDebugUnitTest` и собрать APK самостоятельно по инструкции в [CHECK.ru.md](CHECK.ru.md).
