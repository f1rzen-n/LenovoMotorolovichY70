# progress.md

## Текущая версия

- Локальный кандидат: **LenovoMotorolovichY70 v3.7**, `versionCode 37`, 61 Java-файл.
- APK: `LenovoMotorolovichY70_v3.7.apk`, 1 451 014 байта.
- SHA-256: `86cca297853d82c2ce08c89e91c3da8ee6940261007bc5c785388184c932024b`.
- Три копии APK совпадают. GitHub: `main`, тег `v3.7` и [релиз v3.7](https://github.com/f1rzen-n/LenovoMotorolovichY70/releases/tag/v3.7).

## Реализовано

- Shell: таймауты, `CommandResult`, параллельные stdout/stderr, завершение процессов; IMS 120 секунд и boot-job deadline 150 секунд.
- Главный экран: один executor, debounce ContentObserver и отмена устаревших запросов.
- Temp Root: строгие kernel-профили, версия Shark и пользовательское доверие SHA-256 сертификату.
- Material 3 Expressive: Dynamic Color, Day/Night по системе, adaptive padding, shared-axis и spring motion.
- Инструменты: JSON backup/import, диагностический ZIP с sanitize и share provider, история с откатом, игровые профили.
- RU/EN: 390 статических XML-строк в ресурсах, 1583 динамических перевода офлайн.
- Документация: `README.md` и `README.en.md`; посты и release notes v3.7 в `4pda_release/`.

## Проверено выполнением

```text
python generate_english_strings.py → missing 0, 1583 строки, 390 UI resources
python build_apk.py → exit 0; v1/v2/v3 и zipalign успешны
adb install -r -g LenovoMotorolovichY70_v3.7.apk → Success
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
```

## Следующие шаги

1. На Root-устройстве проверить фактические записи Bypass Charging, DC Dimming и `swipe_responsiveness 3→4/5`; текущий телефон не имеет `su`, а kernel `ab16880834` не поддерживается Shark.
2. Проверить Temp Root с установленным Shark на поддерживаемых r26/r59 и доверенным сертификатом. Внешний probe API у Shark отсутствует.
3. LineageOS: фоновая сборка `bash-ciebmkq4`; после неё проверить образы и аппаратный regression.
