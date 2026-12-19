# PROJECT_KNOWLEDGE.md

## Назначение и платформа

`LenovoMotorolovichY70 v3.7` — набор системных твиков для Lenovo Legion Y70 2026 / Motorola Edge 70 Max (`XT2611-x`, кодовое имя `avr`). Работает через Shizuku или Root; часть функций использует обычные Android API.

Целевая платформа: Snapdragon 8 Gen 5 (`SM8845` / `canoe`), Adreno 829, экран `1440×3168`, нативный DPI `520`; подтверждено живыми проверками Android 17/API 37. Camera HAL этого аппарата: основной Sony IMX917 50 Мп (биннинг до 12,5 Мп, f/1.8), ультраширокоугольный OmniVision OV08F 8 Мп (f/2.2), фронтальный GC32E1 32 Мп (биннинг до 8 Мп, f/2.2). Манифест: `minSdk 26`, `targetSdk 34`, пакет `com.moto.resolutionmaster`.

## Стек

- Java, Android Views/XML, `SharedPreferences`, Binder/reflection, shell.
- Shizuku API/AIDL `13.1.5` из локальных JAR; AndroidX Annotation `1.2.0` используется только при компиляции.
- Python-сборка: `aapt2 → javac → D8 → упаковка assets/classes.dex → zipalign → apksig → проверка подписей и выравнивания`.
- JDK 17+, Python 3, Windows-инструменты в `build-tools/` и `platform-tools/`.
- Основной пакет: 61 Java-файл, около 20 тыс. строк. Gradle, Kotlin, NDK и автотестов нет.

## Карта каталогов

| Путь | Назначение |
|---|---|
| `ResolutionMasterApp/src/com/moto/resolutionmaster/` | Весь основной Java-код и генерируемый `R.java` |
| `ResolutionMasterApp/res/` | Layout, строки, стили, drawable |
| `ResolutionMasterApp/AndroidManifest.xml` | Версия, права, Activity, Service, Receiver, Instrumentation |
| `ResolutionMasterApp/assets/nfc-fix.dex` | Сборный NFC helper, запускаемый через `app_process` |
| `nfc_helper_source/` | Исходники `NfcFix` и reflection-backend для NFC |
| `build_apk.py`, `SignApk.java` | Сборка основного APK и подписание |
| `compile_nfc_dex.py` | Отдельная сборка `nfc-fix.dex` |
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

- `ShellHelper.java` — единая точка Root/Shizuku, чтение stdout, запись файлов, выдача `WRITE_SECURE_SETTINGS`.
- Настройки хранятся в отдельных `SharedPreferences` каждого модуля; системные значения по возможности читаются заново.
- `BootReceiver.java` восстанавливает сетевой оверлей, AOD-таймер, тач, IMS и расписания звука.
- Тяжёлые операции выносятся в потоки/JobService; foreground services управляют оверлеями и повторным применением режимов.

### Модули

| Модуль | Ключевые файлы и механизм |
|---|---|
| Главное меню / сводка | `MainMenuActivity.java`, `activity_main_menu.xml`; карточки модулей, `ContentObserver`, асинхронная сводка состояния |
| Дисплей | `MainActivity.java`, `DisplayManagerHelper.java`; QHD/FHD/HD, DPI 240–600, `font_scale`, 60–144 Гц, откат 15 с |
| QS-плитки | `ResolutionTileService.java`, `RefreshRateTileService.java`; общие DPI-ключи `resolution_master_dpi` |
| OLED / Eye Care | `EyeCareActivity.java`, `EyeCareHelper.java`, `BlackFloorOverlayService.java`; DC sysfs, Night/ExtraDim, RGB, black-floor overlay/ColorMatrix |
| AOD | `AodActivity.java`, `AodTimeoutHelper.java`, `AodTimeoutService.java`; `doze_always_on`, таймер 5–60 с, capability checks прошивки |
| Питание | `PowerActivity.java`, `PowerHelper.java`; `IMotoExtendService` tx24 + `IBinder`, PMIC Glink sysfs, телеметрия батареи |
| Скорость сети | `NetworkSpeedActivity/Helper/Service.java`; WindowManager overlay, автозапуск, пересчёт позиции после DPI/разрешения |
| Звук / расписания | `AudioActivity.java`, `AudioHelper.java`, `SilentScheduleHelper.java`, `SilentScheduleReceiver.java`; BT volume, DND/ringer, AlarmManager, KSU-модуль |
| Debloater | `DebloatActivity.java`, `PackageHelper.java`, `DebloatPreset.java`, `PackageDescriptions.java`; disable/suspend/AppOps и восстановление |
| NFC | `NfcFixActivity.java`, `NfcFixHelper.java`, `nfc_helper_source/`; маршруты Empty AID/ISO-DEP/Tech A/B на DH `0x00`, undo и Magisk ZIP |
| SystemUI / RETEU | `SystemTweaksActivity.java`, `SystemTweaksHelper.java`; icon blacklist, секунды, скрытые Activity, gesture pill |
| Клонатор | `AppCloneActivity.java`, `AppCloneHelper.java`, `CloneLaunchActivity.java`; профиль `CLONE`, install-existing, pinned shortcut |
| Game Downscale | `GameDownscaleActivity.java`, `GameDownscaleHelper.java`; per-app `am compat` + `moto_perf`, shell-first при Shizuku/Root; прямой Binder только без shell и с одной кэшированной проверкой |
| Тач | `TouchRateActivity.java`, `TouchRateHelper.java`, `TouchRateService.java`; Root `swipe_responsiveness` `3→4/5`, reapply, Live/getevent-тестер |
| Temp Root | `TempRootActivity.java`, `TempRootHelper.java`, `activity_temp_root.xml`; внешний Shark `com.shark.kty` 90+, точные kernel-профили, сертификат, проверка `su`/`uid=0`, журнал и разблокировка Root-функций |
| Инструменты | `ToolsActivity`, `BackupHelper/Activity`, `DiagnosticsHelper/Activity/Provider`, `HistoryHelper/Activity`; JSON backup, диагностический ZIP, история и откат |
| Игровые профили | `GameProfileHelper.java`, `GameProfileActivity.java`; ручные профили масштаба, герцовки, тача и Bypass |
| Material 3 | Общие `values*`, `MaterialMotionHelper`, shared-axis anim, Dynamic Color, Day/Night и adaptive padding |
| RU/EN | `BaseActivity.java`, `LocalizationHelper.java`, `ResolutionMasterApplication.java`, `assets/en_translations.json`, `res/values-en/`; переключатель в шапке, локализация Activity/диалогов/Toast/уведомлений |
| IMS | `ImsTunerActivity.java`, `ImsTunerHelper.java`, `ImsTunerInstrumentation.java`, `ImsBootJobService.java`; CarrierConfig/ImsMmTelManager/APN через `am instrument` |

### Отдельные потоки

- NFC: APK копирует `assets/nfc-fix.dex` в `/data/local/tmp/nfc-fix.dex`; shell запускает `CLASSPATH=... app_process /system/bin NfcFix status|apply|undo`.
- IMS: `ImsTunerHelper` запускает собственную `ImsTunerInstrumentation` через Shizuku/Root; результат возвращается строкой `INSTRUMENTATION_RESULT: result=...`, сохранённые SIM-профили применяются отложенным JobService.

## Сборка

`build_apk.py` очищает `ResolutionMasterApp/bin/`, пересобирает ресурсы и `R.java`, компилирует только Java-файлы верхнего уровня пакета, создаёт DEX с `min-api 26` и добавляет assets. AndroidX Annotation `1.2.0` участвует только в `javac`; в D8 передаются лишь приложение и Shizuku JAR. Затем `zipalign -f -p 4` выравнивает APK до подписания, `SignApk` подписывает v1/v2/v3 и проверяет все три схемы через `ApkVerifier` с диапазоном от API 23. Финальный `zipalign -c -p 4` подтверждает выравнивание подписанного APK.

Команды и релизные инварианты: `AGENTS.md`. Найденные несоответствия и история решений: `findings.md`.

## Отдельный порт LineageOS 24.0

- Дерево `E:\lineage_24_avr\device\motorola\avr` подготовлено на основе `zorrobyte/android_device_motorola_blanc` (`694e0073…`), рассчитано на первую сборку `system`, `system_ext`, `product` со стоковыми boot/vendor/odm.
- Проверенные параметры: system Android 17/API 37, vendor Android 16/API 36, board API 202504, Virtual A/B, GKI 6.12/4 KiB, 64-bit, DPI 520, super `21474836480` байт. Fstab и 134 VINTF-файла получены с телефона.
- `E:\lineage_24_avr\bootstrap-lineage.sh` настраивает Ubuntu, зависимости, `repo sync -j4` и копирование дерева в `/home/builder/android/lineage`. Конфигурация WSL: 12 ГБ RAM, 10 CPU, 96 ГБ swap, VHD/swap на `E:`.
- Прежний scaffold сохранён в `E:\lineage_24_avr\original-scaffold`; донор — в `E:\lineage_24_avr\reference\android_device_motorola_blanc`.
- Ubuntu 24.04.5 запущена в WSL2 на `E:`: 10 CPU, 12 ГБ RAM, 96 ГБ swap. `repo sync` успешно завершён: 1241 проект, 203 ГБ занято, 404 ГБ свободно. Для 16 ГБ RAM хоста используются `GOMAXPROCS=4 GOGC=20 GOMEMLIMIT=9GiB`, `m -j2`. Локальный патч `build/soong/ui/build/soong.go` передаёт эти переменные в `soong_build`; задача — `bash-ciebmkq4`.
