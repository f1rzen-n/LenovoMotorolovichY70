# progress.md

## Текущая версия

- Локальный кандидат: **LenovoMotorolovichY70 v3.8**, `versionCode 38`, 63 Java-файла; AOD fade реализован через SurfaceControl + Root/Shizuku.
- APK: `LenovoMotorolovichY70_v3.8.apk`, 1 520 780 байт, SHA-256 `737ffe8bef47ac6e2b383435157fc3b478ef9e0cae6202967c5c0a33fae284ae`.
- Три копии APK совпадают; сборка, v1/v2/v3, zipalign и установка успешны. Основной fade и отмена проверены на телефоне; Root-ветка и `keepOnCharging=true` не проверены.
- [GitHub Release v3.8](https://github.com/f1rzen-n/LenovoMotorolovichY70/releases/tag/v3.8) опубликован как Latest: commit `7c1f41f`, тег `v3.8`, APK и release notes прикреплены. Скачанный из Release APK совпадает с локальным по размеру и SHA-256.
- Для 4PDA подготовлен полный BBCode-пост `4pda_release/4PDA_POST_v3.8.txt` (разделы 0–17, установка и changelog до v2.0); на форум не публиковался.
- Телефон: Smart Fade включён на 5 секунд, служба активна. Чёрный слой сохраняется после off до полного пробуждения; после `SCREEN_ON` helper и слой отсутствуют, AOD остаётся `0`. Повторный `SCREEN_OFF` запускает новый fade. В текущем цикле блокировки helper и слой активны по дизайну и удалятся при полном пробуждении. Восстановление предусмотрено после `USER_PRESENT`/открытия разблокированного приложения. Подробности: `findings.md`.

## Реализовано

- Shell: таймауты, `CommandResult`, параллельные stdout/stderr, завершение процессов; IMS 120 секунд и boot-job deadline 150 секунд.
- Главный экран: один executor, debounce ContentObserver и отмена устаревших запросов.
- Temp Root: строгие kernel-профили, версия Shark и пользовательское доверие SHA-256 сертификату; явная блокировка `15-55` в v3.8.
- v3.8: readback герцовки и preferred rate, «запрошено → фактически», безопасные Debloater-пресеты, обязательный NFC readback, AVRCP и точные BT-статусы.
- Root-удержание SurfaceFlinger: `RootRefreshHelper` + `refresh-root.dex`, 60/90/120/144, PID/range readback, backup/restore specs, ручной запуск без автозагрузки.
- AOD: `AodFadeHelper` + `aod-fade.dex`, видимый SurfaceControl fade 800 мс через Root/Shizuku, точный WakeLock-таймер, потокобезопасная отмена, verified write и очистка. Ошибки backend/службы/записи показаны в UI.
- Диагностика v3.8: ограниченные `display/battery/NFC` snapshots, sanitize MAC/IP, проверенный share provider.
- Material 3 Expressive: Dynamic Color, Day/Night по системе, adaptive padding, shared-axis и spring motion.
- Инструменты: JSON backup/import, диагностический ZIP с sanitize и share provider, история с откатом, игровые профили.
- UI v3.8: компактная главная сводка, группы разделов, общие MenuCard/HudStatus-стили, один селектор частоты с `selected`, исправленные stepper-кнопки.
- RU/EN: 401 статическая XML-строка, 1665 динамических переводов офлайн; идемпотентный генератор без накопления слэшей.
- Документация: `README.md` и `README.en.md`; посты и release notes опубликованных версий в `4pda_release/`.

## Проверено выполнением

```text
python generate_english_strings.py → missing 0, 1665 строк, 401 UI resource; повторный запуск идемпотентен
python build_apk.py → exit 0; v1/v2/v3 и zipalign успешны
adb install -r -g LenovoMotorolovichY70_v3.8.apk → Success
Backup export → schema 1, 8 preference-файлов, 45 значений
Backup import через recent URI → восстановлено 45 значений
Diagnostics → ZIP создан; backend shizuku; timeout self-test=true; share sheet открыт
Refresh regression → 120 → 90 → History undo → 120 Гц
Resolution regression → QHD 480 DPI → History undo → 1080×2376 / 320 DPI
NFC regression → apply/undo/restore → исходный DH,DH,DH,eSE1
Game profile → 90% применено → undo 100% → тестовый профиль удалён
IMS → apply/reset/reapply; после reboot Зарегистрирован ✓ и CarrierConfig активен
Финальный IMS apply v3.7 → Зарегистрирован ✓, TimeoutException отсутствует
NetworkSpeedService → start → stop, исходное выключенное состояние восстановлено
Schedule → профиль создан и удалён; существующие профили сохранены
Day/Night → оба режима визуально проверены; исходная dark восстановлена
EN smoke новых инструментов → 0 русских UI-строк
AndroidRuntime финального процесса → ошибок нет
v3.8 Refresh UI → 144/120/90 записаны в system/global/secure + preferred; readback mismatch отображается
v3.8 SurfaceFlinger test → Settings/touchrate 144; Chrome/OneMe ограничены category High 120/90
v3.8 NFC → DH → eSE1 → DH, оба успеха подтверждены readback
v3.8 Diagnostics → ZIP 88 659 байт, shizuku, timeout self-test=true, share sheet открыт
v3.8 Debloater → Баланс по умолчанию; авторский диалог с реальными последствиями отменён
v3.8 BT → 0/3 → 1/1 → восстановлено 0/3
v3.8 Temp Root → 15-55/ab16880834 заблокированы на UI
v3.8 EN smoke main/display → 0 кириллических UI-строк, readback без артефактов
v3.8 Root daemon final DEX → Chrome/OneMe 144 Гц; stop → process stopped + specs 24–90 restored
v3.8 Root no-su branch → отказ без control directory/daemon, UI остаётся выключенным
Packaged refresh-root.dex → SHA-256 ee2f31ec…0977037eecd, байты совпадают с проверенным asset
v3.8 UI selector → 120/90 selected переключается, системные 90 Гц восстановлены
v3.8 Visual → RU dark/light + EN light/selector, 0 кириллицы EN, клиппинга и literal \\n нет
Финальное восстановление → RU, dark, 90 Гц, preferred 120, 1080×2376 / 320 DPI, NFC DH, BT 0/3
AOD final → таймер 5.002 с, видимые кадры fade, readback 1→0, stop/cancel, отсутствие helper/слоя/активного WakeLock, AndroidRuntime ошибок нет
AOD relaunch → force-stop → MainMenu → служба восстановлена, fade 5.000 с, readback 0; после wake AOD 1 и служба активна
AOD visible → DOZE_SUSPEND около 4.5 с; fade 2.001 с при mState=ON, off 5.003 с; отмена во время fade и перед off прошла
AOD re-enable guard → `SCREEN_ON` не восстанавливает AOD; повторный `SCREEN_OFF` запускает новый fade
AOD persistence → 2 цикла; слой остаётся >12 с полностью чёрным, при полном пробуждении `result=screen_on`, helper и слой удалены
Final APK → 1 520 780 байт, три SHA-256 совпадают: 737ffe8b…fae284ae
```

## Следующие шаги

1. При возможности отдельно проверить `keepOnCharging=true`, graceful `onDestroy` во время fade и AOD fade через реальный `su`; в этом прогоне backend — Shizuku. Текущие Smart Fade `true` и 5 секунд сохранены по выбору пользователя.
2. На Root-устройстве проверить фактические записи Bypass Charging, DC Dimming и `swipe_responsiveness 3→4/5`; текущий телефон не имеет `su`, а kernel `ab16880834` не поддерживается Shark.
3. Проверить Temp Root с установленным Shark на поддерживаемых r26/r59 и доверенным сертификатом. Внешний probe API у Shark отсутствует.
4. На rooted-телефоне проверить запуск/остановку `RootRefreshHelper` именно через `su`; DEX и daemon проверены через shell. GameManager FPS override интегрировать только с безопасным backup/restore существующих конфигураций.
5. LineageOS: задача `bash-ciebmkq4` остановлена по запросу после ~13 часов Soong memory thrashing; образов нет. Следующая попытка — Linux host с 32 ГБ RAM или отдельная переработка памяти Soong.
