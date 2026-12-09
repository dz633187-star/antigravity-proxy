# Antigravity Proxy — документация проекта

Кроссплатформенный (Windows + Android) инструмент для работы с **Antigravity**, **Gemini**, **Google AI Studio**, **OpenCode**, **Telegram** и любыми другими приложениями через внешний HTTP/SOCKS5-прокси — как точечно (отдельные приложения), так и в режиме полноценного системного VPN (TUN).

---

## 1. Общая структура репозитория

| Директория / файл | Назначение |
|---|---|
| `client/` | Windows-клиент (`AntigravityProxy.cs`), сборка (`build.cmd`), инсталлятор (`Installer.cs`), деинсталлятор (`Uninstall.cs`), `version.json`. |
| `android/` | Android-приложение на Kotlin + Jetpack Compose (`com.antigravity.proxy`) в стиле Liquid Glass, `hev-socks5-tunnel.aar`, собранный APK (`AntigravityProxy-android.apk`). |
| `agdns/` | Опциональный локальный DoH DNS-резолвер (`agdns.py`) на порт `53` для обхода подмены DNS провайдером и конфликтов NRPT от AGUnlocker. |
| `tools/` | Вспомогательные PowerShell-скрипты диагностики и сетевых правил (`diag.ps1`, `block-quic.ps1`, `block-direct.ps1`, `unblock-direct.ps1`, `enable-log.ps1`). |
| `docs/` | Заметки по диагностике и истории сетевых проблем (`NOTES.md`). |
| `README.md`, `LICENSE` | Краткое описание проекта и лицензия MIT. |

---

## 2. Windows-клиент (`client/`)

### Стек и сборка
- **Язык и UI:** C# (.NET Framework 4.x), WinForms с собственной отрисовкой в стиле скруглённых карточек, тёмной и светлой темой (без сторонних NuGet-зависимостей).
- **Компиляция:** `client/build.cmd` через `C:\Windows\Microsoft.NET\Framework64\v4.0.30319\csc.exe` собирает:
  - `client/AntigravityProxy.exe` — основной клиент;
  - `client/Uninstall.exe` — деинсталлятор;
  - `client/AntigravityProxySetup.exe` — самодостаточный установщик со встроенными ресурсами (`AntigravityProxy.exe`, `Uninstall.exe`, `AntigravityProxy.ico`).
- **Версия:** `1.6.0` (актуальный метафайл: `client/version.json`, проверка обновлений с GitHub Releases).

### Сетевая архитектура (Windows)
Локальным ядром выступает **`xray.exe`** (`Xray 26.10.31`, хранится в `%LocalAppData%\XrayNL\`), который поднимает:
- `127.0.0.1:10809` — локальный HTTP-прокси;
- `127.0.0.1:10808` — локальный SOCKS5-прокси (TCP + UDP);
- `AntigravityTUN` (`172.19.0.1/30`) — виртуальный сетевой интерфейс через **`wintun.dll`** в режиме **«VPN на всё (TUN)»**.

Поддерживаемые режимы проксирования на Windows:
1. **Точечный запуск приложений:**
   - **Antigravity:** автопоиск установки, запуск с `AG_LS_PROXY=http://127.0.0.1:10809`, переменными прокси и автоматической передачей аргументов ярлыка (включая `--remote-debugging-port=0` при обнаружении Obsidian Prism).
   - **AI Studio (Web):** запуск Chrome/Edge в изолированном профиле `%LocalAppData%\AntigravityProxy\BrowserProfile` с `--proxy-server=http://127.0.0.1:10809`.
   - **Telegram (SOCKS5):** запуск Telegram Desktop через `127.0.0.1:10808`.
   - **OpenCode (GUI / CLI)** и **любые пользовательские приложения** (`.exe`, `.cmd`, `.bat`), которые можно сохранять и закреплять на главном экране.
2. **Умный локальный PAC-сервер (`PacServer`):**
   - При выключенном системном прокси проксирует в системных браузерах только домены входа Google / Antigravity OAuth, не трогая остальной трафик ПК.
3. **Системный прокси Windows:**
   - Включает/выключает WinINet-прокси `127.0.0.1:10809` в реестре (`HKCU\Software\Microsoft\Windows\CurrentVersion\Internet Settings`).
4. **VPN на всё (TUN):**
   - Включается кнопкой **«VPN на всё»** на главном экране или во вкладке **«Службы»**.
   - При отсутствии прав администратора автоматически перезапускает `AntigravityProxy.exe` с повышением прав (UAC, аргумент `--enable-tun`).
   - Конфигурирует Xray с `tun` inbound (`autoSystemRoutingTable: ["0.0.0.0/0"]`, `autoOutboundsInterface: "auto"`), перехватывает DNS (`53`) через встроенный резолвер (`tcp://1.1.1.1`, `tcp://8.8.8.8`) поверх прокси, блокирует UDP/443 (QUIC) при HTTP-апстриме для мгновенного перехода браузеров на TCP HTTPS, исключает локальные подсети и IP прокси-сервера от зацикливания, а при выключении или закрытии программы аккуратно возвращает обычный конфиг Xray без TUN.

### Основные функции интерфейса (Windows)
- **Главная:** переключение профилей прокси, проверка выхода/пинга/скорости (через Cloudflare CDN), настраиваемые кнопки быстрого запуска, карточка патча `language_server.exe` (в 1 клик), кнопки «Системный прокси» и «VPN на всё».
- **Приложения:** запуск произвольных программ через прокси, список сохранённых программ и закрепление их на главном экране.
- **Службы:** живой статус `Xray :10809`, `Xray :10808`, системного прокси, Google Auth PAC, `AGDNS :53`, патча Antigravity, режима TUN VPN, активных процессов и конфликтов окружения (`AGUnlocker`, глобальные `HTTP_PROXY`/`HTTPS_PROXY`).
- **Настройки и Отладка (встроенные панели):** управление списком серверов (HTTP / SOCKS5, с проверкой напрямую), переключение тёмной/светлой темы, просмотр диагностического лога.
- **Оптимизации и надёжность:** кэш GDI-шрифтов (`UiFonts`), кэш проверки патча `language_server.exe` по размеру/mtime, однопроходный снимок процессов и параллельная проверка портов в `CollectServices()`, асинхронный сброс stderr `xray.exe` без блокировки пайпа, неблокирующий запуск Antigravity.
- **Трей:** минимизация в системный трей и векторная иконка с цветным индикатором состояния прокси.

### Пути хранения на Windows
- Настройки приложения: `%LocalAppData%\AntigravityProxy\settings.json`
- Конфигурация и бинарники Xray: `%LocalAppData%\XrayNL\config.json`, `xray.exe`, `wintun.dll`
- Профиль браузера: `%LocalAppData%\AntigravityProxy\BrowserProfile`
- Лог-файл: `%TEMP%\antigravity-proxy.log`

---

## 3. Android-приложение (`android/`)

### Стек и конфигурация
- **Язык и UI:** Kotlin, Jetpack Compose (Material 3), Coroutines; дизайн в стиле **Liquid Glass** (полупрозрачные стеклянные карточки, индикатор-сфера подключения, тёмная и светлая тема).
- **ID и SDK:** `com.antigravity.proxy`, `versionName = "1.0.0"`, `minSdk = 29` (Android 10+), `targetSdk = 35`, `compileSdk = 36`.
- **Сборка:** Gradle `8.14.3` (`gradle -p android assembleDebug`, в `gradle.properties` включён `android.overridePathCheck=true` для кириллицы в пути). Выходной APK копируется в `android/AntigravityProxy-android.apk`.

### Сетевая архитектура (Android)
- **`ProxyVpnService` (`VpnService`):** поднимает интерфейс `tun0` (`10.10.10.2/30`, MTU `8500`, DNS `8.8.8.8` и `1.1.1.1`, маршрут `0.0.0.0/0`) и передаёт файловый дескриптор в нативный движок **`hev-socks5-tunnel.aar`** (`hev.htproxy.TProxyService`).
- **`LocalHttpToSocksBridge`:** если активный профиль использует протокол **HTTP**, локально поднимается SOCKS5→HTTP мост (`127.0.0.1:<port>`):
  - TCP-подключения проксируются через `HTTP CONNECT` с заголовком `Proxy-Authorization: Basic ...` и корутинным пайпингом;
  - UDP/53 DNS-запросы (приходящие через `UDP ASSOCIATE`) преобразуются в **DNS-over-HTTPS** (`POST /dns-query` на `1.1.1.1` / `8.8.8.8`) поверх `Socket` + `HTTP CONNECT` + `SSLSocket` с предвычисленным заголовком авторизации и встроенным TTL-кэшем DNS-ответов (до 256 записей).
- Если активный профиль — **SOCKS5**, `hev-socks5-tunnel` подключается к нему напрямую (с логином/паролем при наличии).

### Режимы и возможности (Android)
- **Два режима маршрутизации:**
  - **Выбранные приложения** (`routeAllApps = false`): split tunneling через `addAllowedApplication(pkg)` (по умолчанию автоподхват `Gemini`, `Google`, `Chrome`, также в пресетах `ChatGPT`, `Claude`, `Telegram`, плюс полный поиск по всем установленным приложениям устройства).
  - **VPN на всё** (`routeAllApps = true`): туннелирование всего трафика устройства через `addDisallowedApplication(packageName)` (исключается только само приложение `Antigravity Proxy` во избежание петли). Переключение на главном экране сразу перезапускает активный VPN.
- **Профили и проверка:** создание/редактирование/удаление HTTP и SOCKS5 профилей, проверка внешнего IP, страны, города, пинга и скорости (`ProxyTester`).
- **Мониторинг и Quick Settings:** счётчики трафика `↓ / ↑` в реальном времени (`TProxyGetStats()`), кнопки быстрого запуска выбранных приложений, системная плитка быстрых настроек (`ProxyTileService`), кэш иконок приложений (`AppIconCache`) и отключение пульсации кнопки в состоянии простоя.
- **Хранение настроек:** `SharedPreferences` (`antigravity_proxy_prefs` -> `settings_json`).

---

## 4. AGDNS (`agdns/`) и утилиты (`tools/`)

- **`agdns/`:** локальный Python DoH-сервер (`agdns.py`) на `127.0.0.1:53` с кэшем, фильтрацией поддельных ответов провайдера (`127.x.x.x`, `0.0.0.0`), автоустановкой службы и `watchdog.ps1`. Создавался на раннем этапе диагностики (до перехода на проксирование всего трафика через Xray); в основной работе с Xray-прокси необязателен, но отслеживается во вкладке «Службы».
- **`tools/`:** набор скриптов для ручной диагностики и правил Windows Firewall / QUIC при отладке сети на ПК.
