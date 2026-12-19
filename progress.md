# progress.md

## Изучено

- Структура корня и назначение основных/исследовательских каталогов.
- Основной Android-проект: манифест, ресурсы, 50 Java-файлов, сборка и подписание, Shizuku/Root, NFC DEX, IMS Instrumentation, RU/EN, сервисы и BootReceiver.
- Ключевые helpers всех модулей; подробно прочитаны `ShellHelper`, `DisplayManagerHelper`, `PowerHelper`, `TouchRateHelper`, `NfcFixHelper`, `ImsTunerHelper`, `BootReceiver`, главный экран и оба build-скрипта.
- `conversation_summaries.db`: 20 диалогов; схемы всех 20 conversation DB; 20 найденных transcript JSONL.
- Основной project transcript `0aafac4d…`: полная последовательность пользовательских решений, финальные отчёты по релизам, аудитам тача/NFC/Bypass/IMS/AOD и последний GitHub Release v3.5.
- Два коротких вспомогательных диалога `0db50f89…` и `e5d7c8af…`: иконка и 4PDA.
- Git: `fd612c7`, тег `v3.5`, `origin/main`; до создания памяти рабочее дерево было чистым.

## Проверено выполнением

```text
python generate_english_strings.py → 1464 строки, missing 0
python build_apk.py → exit 0
LenovoMotorolovichY70_v3.6.apk → 1 290 403 байта
SHA-256 → abe2ad4b5c6c701a2dbe7a7ec0c14f7125e92e320e3888f7fc64ffef35cef850
ApkVerifier → v1/v2/v3 успешно проверены с диапазоном от API 23
zipalign -c -p 4 signed APK → exit 0
Устройство → motorola edge 70 max / avr / Android 17 / API 37 / canoe / Adreno 829
adb install -r -g LenovoMotorolovichY70_v3.6.apk → Success
UI smoke → 13/13 основных разделов EN, 0 кириллических UI-строк
AppClone → открыт; кириллица только в названиях сторонних приложений
Temp Root → .15-55 / ab16880834 распознан, запуск и Root-кнопки заблокированы
Dialog EN → 0 кириллицы; EN → RU переключение успешно, выбор сохранён
AndroidRuntime:E / ResolutionMaster:E для текущего PID → пусто
Три копии v3.6 APK → SHA-256 совпадает
```

Первичная сборка дала 7 предупреждений `javac` об AndroidX metadata. После добавления compile-only `annotation-1.2.0.jar` эти предупреждения устранены; остаются только notes о deprecated API. Игнорируемые build-артефакты пересозданы штатным скриптом.

Главный экран визуально проверен по скриншоту: версия v3.5, Shizuku, разрешение/DPI/герцовка, NFC, IMS 2 SIM и сводка отображаются корректно. `AppCloneActivity` находится внутри «Твики SystemUI»; загрузил `Moto AppClone готов ✓ • Приложений: 77 • Клонировано: 0`. Прямой shell `am start` внутренних Activity ожидаемо запрещён из-за `exported=false`; проверка выполнена нажатиями UI.

## Создано и обновлено

- `AGENTS.md` — команды, правила, инварианты и критерии проверки.
- `PROJECT_KNOWLEDGE.md` — карта каталогов, модулей и потоков данных.
- `findings.md` — выводы по коду и истории, решённые/открытые вопросы.
- `progress.md` — текущий статус и следующие шаги.
- `README.md` — Snapdragon 8 Gen 5 и актуальный пайплайн сборки.
- `GCam_LegionY70/README.md`, `4PDA_POST_GCAM.txt` — характеристики по живому Camera HAL: IMX917/OV08F/GC32E1.
- `build_apk.py`, `SignApk.java` — zipalign, compile-only Annotation, проверка v1/v2/v3 и выравнивания.
- `GameDownscaleHelper.java` — shell-first backend и однократный кэшированный Binder-probe без повторных SELinux denial.
- `shizuku_libs/annotation-1.2.0.jar` — compile-only зависимость; в DEX/APK не упаковывается.
- `build-tools/zipalign.exe` — официальный бинарник Build-Tools 35.
- `4pda_release/4PDA_POST_v3.5.txt` — финальный BBCode-пост v3.5.
- v3.6: `TempRootActivity.java`, `TempRootHelper.java`, `activity_temp_root.xml`, `ic_cat_temp_root.xml`; внешний Shark, строгие профили, `uid=0` readback и журнал.
- v3.6: `BaseActivity.java`, `LocalizationHelper.java`, `ResolutionMasterApplication.java`, `assets/en_translations.json`, `res/values-en/strings.xml`, `generate_english_strings.py`; 1464 строки RU/EN и переключатель в шапке.
- `LenovoMotorolovichY70_v3.6.apk`, `4pda_release/LenovoMotorolovichY70_v3.6.apk`, `4pda_release/4PDA_POST_v3.6.txt`.
- `E:\lineage_24_avr\device\motorola\avr` — подготовленное дерево LineageOS 24.0; `bootstrap-lineage.sh` — установка зависимостей и source sync. Старый scaffold сохранён, донор `blanc` зафиксирован. Проверены 136 XML, fstab, ARM64 kernel и `bash -n`.
- `C:\Users\N\.wslconfig` — 12 ГБ RAM, 10 CPU, 96 ГБ swap на `E:`. Ubuntu 24.04.5 зарегистрирована как `LineageOS`, ext4 содержит 605 ГБ свободного места.

## Следующие шаги

1. Выполнить функциональный regression с сохранением/восстановлением исходных значений: разрешение/DPI/герцовка, плитки, NFC status, IMS query/apply/reset, overlay и reboot для IMS/расписаний. Smoke-тест этих операций не переключал.
2. На Root-устройстве отдельно проверить Bypass Charging, `swipe_responsiveness 3→4/5`, DC Dimming и повторное применение после screen-off; без такого прогона считать эти ветки исторически реализованными, но не подтверждёнными текущей проверкой.
3. Отозвать старые GitHub PAT из истории; при необходимости обновить авторизацию `gh`. Текущий рабочий Git Credential Manager не менять.
4. LineageOS: `repo sync` успешно завершён (1241 проект, 203 ГБ), `breakfast avr userdebug` принят. Две попытки остановлены на Soong memory thrashing; выяснено, что `soong_build` не получал Go-лимиты. Добавлен проброс `GOGC/GOMEMLIMIT/GOMAXPROCS` в `build/soong/ui/build/soong.go`. Перезапуск с `-j2` — задача `bash-ciebmkq4`.

## Осталось за пределами этого прохода

- Построчный аудит всех ~17 тыс. строк основного пакета и всех вспомогательных GCam-скриптов.
- Функциональное переключение настроек, смена DPI/разрешения, reboot и Root-only операции: выполнялся только неинвазивный smoke-тест навигации.
- LineageOS: ожидание фоновой компиляции `bash-ciebmkq4`, затем проверка образов, загрузка и аппаратный regression.
- Temp Root: фактический запуск Shark, ветки поддерживаемых r26/r59, установленный провайдер и разблокировка после реального Root не проверялись на текущем неподдерживаемом `ab16880834`.
- Проверка опубликованного GitHub Release по сети; статус взят из финального отчёта истории и локальных commit/tag.
