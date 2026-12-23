# AGENTS.md

## Основной проект

`LenovoMotorolovichY70` — Android-приложение `com.moto.resolutionmaster`, чистый Java/XML, без Gradle. Актуальная версия: `3.8` (`versionCode 38`), исходники: `ResolutionMasterApp/`.

Окружение: Windows + Git Bash, JDK 17+, Python 3. Android SDK/ADB и Shizuku API 13.1.5 лежат локально в `build-tools/`, `platform-tools/`, `shizuku_libs/`.

## Команды

Запускать из корня `C:\myandroid`:

```bash
# Полная сборка, zipalign и проверка подписей APK v1/v2/v3
python build_apk.py

# После изменения отображаемых строк обновить английский словарь и values-en
python generate_english_strings.py

# Только после изменения NFC helper; затем повторить build_apk.py
python compile_nfc_dex.py

# Оба helper пересобираются автоматически в build_apk.py
# Отдельная пересборка после изменения refresh_helper_source/RefreshRoot.java:
python compile_refresh_dex.py
# Отдельная пересборка после изменения aod_helper_source/AodFade.java:
python compile_aod_dex.py

# Подключение, установка и запуск
./platform-tools/adb.exe devices
./platform-tools/adb.exe install -r -g LenovoMotorolovichY70_v3.8.apk
./platform-tools/adb.exe shell am start -n com.moto.resolutionmaster/.MainMenuActivity

# При нескольких устройствах добавить -s SERIAL
./platform-tools/adb.exe -s SERIAL install -r -g LenovoMotorolovichY70_v3.8.apk

# Базовая диагностика
./platform-tools/adb.exe shell logcat -s AndroidRuntime:E ResolutionMaster:D NfcFixHelper:I ImsTuner:I
```

Результат сборки:
- `ResolutionMasterApp/ResolutionMaster_signed.apk`
- `LenovoMotorolovichY70_v3.8.apk`
- `4pda_release/LenovoMotorolovichY70_v3.8.apk`

Автоматических тестов и Gradle-задач нет. Проверка — сборка, установка и ручной ADB-прогон на целевом телефоне. Настольного запуска приложения нет.

## Обязательные правила

- Сохранять текущую Java-архитектуру: `Activity` для UI, `*Helper` для операций, `Service`/`Receiver` для фона. Не переводить проект на Rust или Gradle без отдельного запроса.
- Новые классы основного APK размещать непосредственно в `ResolutionMasterApp/src/com/moto/resolutionmaster/`: `build_apk.py` не собирает вложенные пакеты автоматически.
- Новые Activity наследовать от `BaseActivity`; для диалогов использовать `LocalizationHelper.dialogBuilder`, для Toast — `LocalizationHelper.toast`. После изменения видимых строк запускать `python generate_english_strings.py` и проверять RU/EN. Внутренние ключи настроек и названия сторонних приложений не переводить.
- Соблюдать приоритет доступа `Root → Shizuku` из `ShellHelper`. Долгие shell/Binder/пакетные операции выполнять вне UI-потока.
- Не сообщать об успехе без подтверждения системой: читать состояние после записи, обрабатывать отказ SELinux/прав. Root-only функции явно помечать в UI.
- Сохранять безопасные механизмы: откат разрешения через 15 секунд, откат NFC/Debloater, отложенный `ImsBootJobService`, повторное применение тача после включения экрана.
- При изменении версии синхронно обновлять `ResolutionMasterApp/AndroidManifest.xml`, `build_apk.py`, `ResolutionMasterApp/res/layout/activity_main_menu.xml`, `README.md`, `README.en.md` и имя релизного APK.
- Сохранять русские названия и указание авторства `nik.reneyj`; сторонние алгоритмы атрибутировать по `README.md` и `README.en.md`.
- Не добавлять токены, пароли и другие учётные данные в Git, документацию или файлы памяти. Публикацию GitHub выполнять только по запросу пользователя.
- Temp Root реализуется через внешний Shark (`com.shark.kty`), без эксплойта в основном APK. Разрешать запуск только для явно перечисленных точных `uname -r`; новые профили добавлять только после проверки источника и read-only probe. Не запускать провайдер автоматически из BootReceiver/Service. Root-функции активировать только после readback `su` с `uid=0`.
- Root-удержание частоты использует `refresh-root.dex` и `get/setDesiredDisplayModeSpecs` только после явного действия пользователя и проверки `su`. Не добавлять автозапуск после reboot; сохранять backup/restore specs, PID/range readback и остановку через control-файл. Не заменять бинарники SurfaceFlinger и не ослаблять SELinux.
- AOD fade использует короткоживущий `aod-fade.dex` через Root/Shizuku и SurfaceControl; обычный `TYPE_APPLICATION_OVERLAY` скрывается на Moto lockscreen. `FADE_START_DELAY_MS=2000` нужен для завершения анимации до `DOZE_SUSPEND` (~4,5 с на Moto); выбранный таймер задаёт отдельный момент отключения через `mDisableAtElapsed`. После отключения `key_aod_await_user_present` удерживает AOD выключенным до `USER_PRESENT`, но не блокирует новые fade-циклы. `SCREEN_ON` только отменяет fade/off и не восстанавливает AOD. Чёрный SurfaceControl-слой сохраняется после off, поскольку Moto продолжает показывать часы в `DOZE_SUSPEND`; helper проверяет `PowerManager.isInteractive` и удаляет слой при полном пробуждении. WakeLock освобождается после off, helper и слой должны отсутствовать после `SCREEN_ON`. Activity под lockscreen также не должна включать AOD. `AodTimeoutHelper.ensureServiceRunning()` восстанавливает службу при открытии главного меню/AOD без дублей через `sStartRequested`. После изменений проверять видимые кадры, readback, удержание чёрного слоя, очистку при пробуждении и повторный цикл. Реальный Root и `keepOnCharging=true` пока не проверены.

## Что нельзя менять без миграции и явного запроса

- Пакет `com.moto.resolutionmaster` и подпись из `debug.keystore`: замена сломает обновление поверх установленных версий.
- Имена `SharedPreferences` и их ключи, имена компонентов манифеста и intent action `com.moto.resolutionmaster.ACTION_SILENT_SCHEDULE`.
- Приоритет Root/Shizuku, коды Binder-транзакций и аппаратные пути без проверки на целевой прошивке.
- `ResolutionMasterApp/src/com/moto/resolutionmaster/R.java`: генерируется `aapt2`, вручную не редактировать.
- `ResolutionMasterApp/assets/nfc-fix.dex`: генерируется из `nfc_helper_source/NfcFix.java` и `AndroidNfcBackend.java`, вручную не править бинарник.
- `ResolutionMasterApp/assets/refresh-root.dex`: генерируется `compile_refresh_dex.py` из `refresh_helper_source/RefreshRoot.java`, вручную не править бинарник.
- `ResolutionMasterApp/assets/aod-fade.dex`: генерируется `compile_aod_dex.py` из `aod_helper_source/AodFade.java`, вручную не править бинарник.
- Не включать в основной APK материалы `A17/`, `GCam_LegionY70/`, `4pda_release/`, старые APK и исследовательские DEX.

## Проверка изменений

1. `python build_apk.py` должен завершиться кодом 0.
2. Установить полученный APK, открыть главное меню и затронутые экраны, проверить `AndroidRuntime:E`.
3. Проверить фактическое системное состояние через `settings`, `dumpsys`, sysfs или Binder-readback, а не только текст UI.
4. Для затронутых модулей проверить перезагрузку/смену DPI/разрешения и ветки Shizuku/Root. Если устройство или Root недоступны, прямо записать непроверенные сценарии в `progress.md`.

## LineageOS 24.0 (`avr`)

- Отдельное дерево: `E:\lineage_24_avr\device\motorola\avr`; исходный экспериментальный каркас сохранён в `E:\lineage_24_avr\original-scaffold`. Донор `blanc` и зафиксированный commit указаны в README дерева.
- Исходники и вывод сборки должны находиться в ext4 WSL2 на диске `E:`, не в `C:\myandroid`. WSL2 требует включённый SVM/AMD-V в BIOS.
- После установки дистрибутива `LineageOS`: `wsl -d LineageOS -u root bash /mnt/e/lineage_24_avr/bootstrap-lineage.sh`. Скрипт ставит зависимости, синхронизирует `lineage-24.0` и копирует дерево в `/home/builder/android/lineage`.
- Первая цель: `systemimage productimage systemextimage` для `lineage_avr-userdebug`; стоковые boot/vendor/odm сохраняются. MotCamera5, GameMode и `AvrParts` подключаются только после базовой загрузки.
- На хосте с 16 ГБ RAM: `GOMAXPROCS=4 GOGC=20 GOMEMLIMIT=9GiB SOONG_UNBUFFERED_OUTPUT=1`, затем `m -j2 ...`. Запуск `-j6` без Go-лимитов привёл к 8-часовому memory thrashing на `soong_build`.
- Локальный патч `build/soong/ui/build/soong.go` в WSL передаёт `GOGC`, `GOMEMLIMIT`, `GOMAXPROCS` через `PrimaryBuilderInvocation.Env`: обычный export фильтруется оболочкой Soong. Сохранять патч при обновлении `build/soong`.
- Не прошивать телефон автоматически: сначала собрать образы, проверить соответствие стоковой базы, разблокировку загрузчика, резервную копию и откат; прошивку выполнять только по отдельному подтверждению пользователя.
