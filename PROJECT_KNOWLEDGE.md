# PROJECT_KNOWLEDGE.md

## Назначение и платформа

`LenovoMotorolovichY70 v3.8` — набор системных твиков для Lenovo Legion Y70 2026 / Motorola Edge 70 Max (`XT2611-x`, кодовое имя `avr`). Работает через Shizuku или Root; часть функций использует обычные Android API.

Целевая платформа: Snapdragon 8 Gen 5 (`SM8845` / `canoe`), Adreno 829, экран `1440×3168`, нативный DPI `520`; подтверждено живыми проверками Android 17/API 37. Camera HAL этого аппарата: основной Sony IMX917 50 Мп (биннинг до 12,5 Мп, f/1.8), ультраширокоугольный OmniVision OV08F 8 Мп (f/2.2), фронтальный GC32E1 32 Мп (биннинг до 8 Мп, f/2.2). Манифест: `minSdk 26`, `targetSdk 34`, пакет `com.moto.resolutionmaster`.

## Стек

- Java, Android Views/XML, `SharedPreferences`, Binder/reflection, shell.
- Shizuku API/AIDL `13.1.5` из локальных JAR; AndroidX Annotation `1.2.0` используется только при компиляции.
- Python-сборка: `aapt2 → javac → D8 → упаковка assets/classes.dex → zipalign → apksig → проверка подписей и выравнивания`.
- JDK 17+, Python 3, Windows-инструменты в `build-tools/` и `platform-tools/`.
- Основной пакет: 63 Java-файла, около 20 тыс. строк. Gradle, Kotlin, NDK и автотестов нет.

## Карта каталогов

| Путь | Назначение |
|---|---|
| `ResolutionMasterApp/src/com/moto/resolutionmaster/` | Весь основной Java-код и генерируемый `R.java` |
| `ResolutionMasterApp/res/` | Layout, строки, стили, drawable |
| `ResolutionMasterApp/AndroidManifest.xml` | Версия, права, Activity, Service, Receiver, Instrumentation |
| `ResolutionMasterApp/assets/nfc-fix.dex` | Сборный NFC helper, запускаемый через `app_process` |
| `ResolutionMasterApp/assets/refresh-root.dex` | Root/Shizuku-probe helper для принудительных диапазонов SurfaceFlinger |
| `ResolutionMasterApp/assets/aod-fade.dex` | Короткоживущий SurfaceControl helper для плавного гашения AOD |
| `nfc_helper_source/` | Исходники `NfcFix` и reflection-backend для NFC |
| `refresh_helper_source/RefreshRoot.java` | Root daemon с backup/restore `DesiredDisplayModeSpecs` |
| `aod_helper_source/AodFade.java` | Чёрный буфер, alpha-анимация 800 мс, stop/cancel и автоочистка по `IPowerManager.isInteractive` |
| `build_apk.py`, `SignApk.java` | Сборка основного APK и подписание; автоматически вызывает сборку обоих helper |
| `compile_nfc_dex.py`, `compile_refresh_dex.py`, `compile_aod_dex.py` | Отдельная сборка вспомогательных DEX |
| `build-tools/` | `aapt2.exe`, `zipalign.exe`, `android.jar`, `r8.jar`, `apksig.jar` |
| `shizuku_libs/` | JAR/AAR Shizuku 13.1.5; `annotation-1.2.0.jar` только для `javac`, в D8 не передаётся |
| `platform-tools/` | Локальные `adb.exe` и `fastboot.exe` |
| `4pda_release/` | Игнорируемые Git каталоги релизов, BBCode и скриншоты |
| `A17/` | Два больших архива прошивок RETCN/RETEU Android 17 для исследований |
| `GCam_LegionY70/` | Отдельный исследовательский пакет GCam, конфиги, APK и скриншоты |
| Корневые APK/DEX/ZIP | Старые релизы и реверс-инжиниринг; не входят в сборку |

## Архитектура основного APK

Общий путь:

```text
Activity → модульный Helper → Android API / Binder / ShellHelper
                              ShellHelper → su → Shizuku.newProcess(sh -c)
```

- `ShellHelper.java` — единая точка Root/Shizuku, таймауты, `CommandResult`, параллельное чтение stdout/stderr, запись файлов, выдача `WRITE_SECURE_SETTINGS`.
- Настройки хранятся в отдельных `SharedPreferences` каждого модуля; системные значения по возможности читаются заново.
- `BootReceiver.java` восстанавливает сетевой оверлей, AOD-таймер, тач, IMS и расписания звука.
- Тяжёлые операции выносятся в потоки/JobService; foreground services управляют оверлеями и повторным применением режимов.

### Модули

| Модуль | Ключевые файлы и механизм |
|---|---|
| Главное меню / сводка | `MainMenuActivity.java`, `activity_main_menu.xml`; компактная сводка, группы разделов, общие `MenuCard`/`HudStatus`, `ContentObserver`, асинхронная сводка состояния |
| Дисплей | `MainActivity.java`, `DisplayManagerHelper.java`, `RootRefreshHelper.java`; QHD/FHD/HD, DPI 240–600, `font_scale`, компактный селектор 60–144 Гц с `selected`, откат 15 с; readback `system/global/secure` + preferred rate, requested/actual и Root daemon `DesiredDisplayModeSpecs` |
| QS-плитки | `ResolutionTileService.java`, `RefreshRateTileService.java`; общие DPI-ключи `resolution_master_dpi` |
| OLED / Eye Care | `EyeCareActivity.java`, `EyeCareHelper.java`, `BlackFloorOverlayService.java`; DC sysfs, Night/ExtraDim, RGB, black-floor overlay/ColorMatrix |
| AOD | `AodActivity.java`, `AodTimeoutHelper.java`, `AodTimeoutService.java`, `AodFadeHelper.java`; `doze_always_on`, таймер 5–60 с, ограниченный WakeLock и отмена отдельным потоком. `ensureServiceRunning()` восстанавливает службу при открытии главного меню/AOD; `sStartRequested` исключает дубли. `aod_helper_source/AodFade.java` → `assets/aod-fade.dex`; SurfaceControl fade через Root/Shizuku, readback и очистка слоя |
| Питание | `PowerActivity.java`, `PowerHelper.java`; `IMotoExtendService` tx24 + `IBinder`, PMIC Glink sysfs, телеметрия батареи |
| Скорость сети | `NetworkSpeedActivity/Helper/Service.java`; WindowManager overlay, автозапуск, пересчёт позиции после DPI/разрешения |
| Звук / расписания | `AudioActivity.java`, `AudioHelper.java`, `SilentScheduleHelper.java`, `SilentScheduleReceiver.java`; BT volume и AVRCP-readback, DND/ringer, AlarmManager, KSU-модуль |
| Debloater | `DebloatActivity.java`, `PackageHelper.java`, `DebloatPreset.java`, `PackageDescriptions.java`; disable/suspend/AppOps и восстановление; умеренный пресет по умолчанию и предупреждения о последствиях |
| NFC | `NfcFixActivity.java`, `NfcFixHelper.java`, `nfc_helper_source/`; маршруты Empty AID/ISO-DEP/Tech A/B на DH `0x00`, обязательный readback apply/undo и Magisk ZIP |
| SystemUI / RETEU | `SystemTweaksActivity.java`, `SystemTweaksHelper.java`; icon blacklist, секунды, скрытые Activity, gesture pill |
| Клонатор | `AppCloneActivity.java`, `AppCloneHelper.java`, `CloneLaunchActivity.java`; профиль `CLONE`, install-existing, pinned shortcut |
| Game Downscale | `GameDownscaleActivity.java`, `GameDownscaleHelper.java`; per-app `am compat` + `moto_perf`, shell-first при Shizuku/Root; прямой Binder только без shell и с одной кэшированной проверкой |
| Тач | `TouchRateActivity.java`, `TouchRateHelper.java`, `TouchRateService.java`; Root `swipe_responsiveness` `3→4/5`, reapply, Live/getevent-тестер |
| Temp Root | `TempRootActivity.java`, `TempRootHelper.java`, `activity_temp_root.xml`; внешний Shark `com.shark.kty` 90+, точные kernel-профили, сертификат, проверка `su`/`uid=0`, журнал и разблокировка Root-функций |
| Инструменты | `ToolsActivity`, `BackupHelper/Activity`, `DiagnosticsHelper/Activity/Provider`, `HistoryHelper/Activity`; JSON backup, диагностический ZIP с device/display/battery/NFC snapshots, история и откат |
| Игровые профили | `GameProfileHelper.java`, `GameProfileActivity.java`; ручные профили масштаба, герцовки, тача и Bypass |
| Material 3 | Общие `values*`, `MaterialMotionHelper`, shared-axis anim, Dynamic Color, Day/Night и adaptive padding; единые стили карточек, HUD, селектора частоты и stepper-кнопок |
| RU/EN | `BaseActivity.java`, `LocalizationHelper.java`, `ResolutionMasterApplication.java`, `assets/en_translations.json`, `res/values-en/`; переключатель в шапке, идемпотентный `generate_english_strings.py`, 401 UI resource и 1665 динамических строк |
| IMS | `ImsTunerActivity.java`, `ImsTunerHelper.java`, `ImsTunerInstrumentation.java`, `ImsBootJobService.java`; CarrierConfig/ImsMmTelManager/APN через `am instrument` |

### Отдельные потоки

- NFC: APK копирует `assets/nfc-fix.dex` в `/data/local/tmp/nfc-fix.dex`; shell запускает `CLASSPATH=... app_process /system/bin NfcFix status|apply|undo`.
- Root refresh: APK копирует `assets/refresh-root.dex` в `/data/local/tmp/refresh-root.dex`; после `su` запускает daemon `RefreshRoot`. Тот получает physical display token через проверенные AIDL tx6/tx7, вызывает Java-wrapper `SurfaceControl.get/setDesiredDisplayModeSpecs`, удерживает четыре диапазона и восстанавливает backup через `stop` control-файл.
- AOD fade: `AodFadeHelper` разворачивает `assets/aod-fade.dex` через Root/Shizuku и запускает `app_process`. Helper рисует один чёрный буфер, меняет alpha 800 мс и ждёт stop-файл или полное пробуждение через `IPowerManager.isInteractive`. Fade стартует через 2 секунды после блокировки, чтобы завершиться до `DOZE_SUSPEND` Moto (~4,5 секунды). `mDisableAtElapsed` отдельно задаёт выбранное время отключения AOD; после записи `doze_always_on=0` WakeLock освобождается, а чёрный слой остаётся, потому что Moto продолжает показывать часы в `DOZE_SUSPEND`. Helper через Binder `IPowerManager.isInteractive` удаляет слой при полном пробуждении. `key_aod_await_user_present` запрещает восстановление до `USER_PRESENT`, но не запрещает новые fade-циклы. Activity восстанавливает AOD только при снятом keyguard.
- IMS: `ImsTunerHelper` запускает собственную `ImsTunerInstrumentation` через Shizuku/Root; результат возвращается строкой `INSTRUMENTATION_RESULT: result=...`, сохранённые SIM-профили применяются отложенным JobService.

## Сборка

`build_apk.py` сначала вызывает `compile_refresh_dex.py` и `compile_aod_dex.py`, обновляет `assets/refresh-root.dex` и `assets/aod-fade.dex`, затем очищает `ResolutionMasterApp/bin/`, пересобирает ресурсы и `R.java`, компилирует только Java-файлы верхнего уровня пакета, создаёт DEX с `min-api 26` и добавляет assets. AndroidX Annotation `1.2.0` участвует только в `javac`; в D8 передаются лишь приложение и Shizuku JAR. Затем `zipalign -f -p 4` выравнивает APK до подписания, `SignApk` подписывает v1/v2/v3 и проверяет все три схемы через `ApkVerifier` с диапазоном от API 23. Финальный `zipalign -c -p 4` подтверждает выравнивание подписанного APK.

Команды и релизные инварианты: `AGENTS.md`. Найденные несоответствия и история решений: `findings.md`.

## Отдельный порт LineageOS 24.0

- Дерево `E:\lineage_24_avr\device\motorola\avr` подготовлено на основе `zorrobyte/android_device_motorola_blanc` (`694e0073…`), рассчитано на первую сборку `system`, `system_ext`, `product` со стоковыми boot/vendor/odm.
- Проверенные параметры: system Android 17/API 37, vendor Android 16/API 36, board API 202504, Virtual A/B, GKI 6.12/4 KiB, 64-bit, DPI 520, super `21474836480` байт. Fstab и 134 VINTF-файла получены с телефона.
- `E:\lineage_24_avr\bootstrap-lineage.sh` настраивает Ubuntu, зависимости, `repo sync -j4` и копирование дерева в `/home/builder/android/lineage`. Конфигурация WSL: 12 ГБ RAM, 10 CPU, 96 ГБ swap, VHD/swap на `E:`.
- Прежний scaffold сохранён в `E:\lineage_24_avr\original-scaffold`; донор — в `E:\lineage_24_avr\reference\android_device_motorola_blanc`.
- Ubuntu 24.04.5 запущена в WSL2 на `E:`: 10 CPU, 12 ГБ RAM, 96 ГБ swap. `repo sync` успешно завершён: 1241 проект, 203 ГБ занято, 404 ГБ свободно. Для 16 ГБ RAM хоста использовались `GOMAXPROCS=4 GOGC=20 GOMEMLIMIT=9GiB`, `m -j2`. Локальный патч `build/soong/ui/build/soong.go` передаёт эти переменные в `soong_build`. Задача `bash-ciebmkq4` остановлена после ~13 часов memory thrashing; готовых образов нет.
