import concurrent.futures
import html
import json
import pathlib
import re
import time
import urllib.parse
import urllib.request
import xml.etree.ElementTree as ET

ROOT = pathlib.Path(__file__).resolve().parent
APP = ROOT / "ResolutionMasterApp"
JAVA_DIR = APP / "src" / "com" / "moto" / "resolutionmaster"
OUT = APP / "assets" / "en_translations.json"
STRINGS = APP / "res" / "values" / "strings.xml"
STRINGS_EN = APP / "res" / "values-en" / "strings.xml"
CYRILLIC = re.compile(r"[А-Яа-яЁё]")
JAVA_STRING = re.compile(r'"(?:\\.|[^"\\])*"')
FORMAT = re.compile(r"%(?:\d+\$)?(?:\d+)?(?:\.\d+)?[a-zA-Z]")
TECHNICAL = re.compile(
    r"https?://[^\s\"']+|/[A-Za-z0-9_./:*+@=~-]+|"
    r"%(?:\d+\$)?(?:\d+(?:\.\d+)?)?[a-zA-Z]|"
    r"\b[A-Za-z_$][\w$-]*(?:\.[\w$-]+){2,}\b"
)

OVERRIDES = {
    "Назад": "Back",
    "Отмена": "Cancel",
    "Закрыть": "Close",
    "Открыть": "Open",
    "Скачать": "Download",
    "Обновить": "Update",
    "Установить": "Install",
    "Включить": "Enable",
    "Выключить": "Disable",
    "Вкл": "On",
    "Выкл": "Off",
    "Сток": "Stock",
    "Проверка...": "Checking...",
    "Требуется Root": "Root required",
    "Root активен": "Root active",
    "Герцовка": "Refresh rate",
    "Тач": "Touch",
    "Питание": "Power",
    "Твики": "Tweaks",
    "Применить": "Apply",
    "Сброс": "Reset",
    "Сохранить": "Save",
    "Удалить": "Delete",
    "Понятно": "OK",
    "Оставить": "Keep",
    "Позже": "Later",
    "Отлично": "Great",
    "Готово": "Done",
    "Ошибка": "Error",
    "Внимание": "Warning",
    "Да": "Yes",
    "Нет": "No",
    "Шрифт": "Font",
    " • Шрифт ": " • Font ",
    " (Фикс.)": " (Fixed)",
    "Запрос: ": "Request: ",
    " → фактически: ": " → actual: ",
    "Фактически: ": "Actual: ",
    "Запрошено системе: ": "Requested: ",
    " Гц • Сейчас на этом экране: ": " Hz • Current screen: ",
    " Гц\nПоддерживаемый максимум дисплея: ": " Hz\nDisplay maximum: ",
    "Поддерживаемый максимум дисплея: ": "Display maximum: ",
    "Режим: Авто • Сейчас на этом экране: ": "Mode: Auto • Current screen: ",
    "\nДругие приложения и игры могут сами ограничивать частоту экрана или FPS. Проверяйте режим внутри нужного приложения.": "\nOther apps and games may limit display refresh rate or FPS. Check the mode inside the target app.",
    "\nДругие приложения и игры могут самостоятельно ограничивать частоту экрана или FPS. Проверяйте режим внутри нужного приложения.": "\nOther apps and games may limit display refresh rate or FPS. Check the mode inside the target app.",
    "\nСистема и приложения могут динамически менять частоту.": "\nThe system and apps may change the refresh rate dynamically.",
    " (Сток)": " (Stock)",
    "Батарея: ": "Battery: ",
    "Громкость: ": "Volume: ",
    "Тайлы шторки": "Quick Settings tiles",
    "Плитки шторки": "Quick Settings tiles",
    "Секунды в часах": "Seconds in clock",
    "Экран и Разрешение": "Display & Resolution",
    "QHD+ / FHD+ / HD+, герцовка 144 Гц, DPI и таймеры": "QHD+ / FHD+ / HD+, 144 Hz refresh rate, DPI and timers",
    "Очистка приложений (Debloater)": "App Debloater",
    "Пресеты очистки: Авторский / AOSP": "Cleanup presets: Author / AOSP",
    "Тайлы шторки: Активны ✓": "Quick Settings tiles: Active ✓",
    "Тайлы шторки: Требуют права": "Quick Settings tiles: Permission required",
    "Твики: Секунды в часах ✓": "Tweaks: Seconds in clock ✓",
    " В)": " V)",
    " ГБ": " GB",
    " КБ": " KB",
    " МБ": " MB",
    " Гц": " Hz",
    " Гц\nИнтервал (мин / медиана / макс): ": " Hz\nInterval (min / median / max): ",
    " Гц • Пик: ": " Hz • Peak: ",
    " Гц • Профиль: ": " Hz • Profile: ",
    " Гц • Шаг (мед/мин): ": " Hz • Step (median/min): ",
    " Гц • Шрифт ": " Hz • Font ",
    " за ": " in ",
    " мА) • ": " mA) • ",
    " мВ (": " mV (",
    " мс": " ms",
    " мс • ": " ms • ",
    " с\nСредний отклик: ": " s\nAverage response: ",
    "Применено: ": "Applied: ",
    "Средн: ": "Avg: ",
    "Экран: ": "Display: ",
    "Пн": "Mon",
    "Вт": "Tue",
    "Ср": "Wed",
    "Чт": "Thu",
    "Пт": "Fri",
    "Сб": "Sat",
    "Вс": "Sun",
    "Гц": "Hz",
    "КБ": "KB",
    "МБ": "MB",
    "ГБ": "GB",
    "мА": "mA",
    "мВ": "mV",
    "мс": "ms",
    "mA (средн. ": "mA (avg. ",
    " mA (средн. ": " mA (avg. ",
    "%s: %d mA (средн. %d mA) • %.2f W": "%s: %d mA (avg. %d mA) • %.2f W",
    "\nНапряжение: %d mV (%.2f V)": "\nVoltage: %d mV (%.2f V)",
    "Клон": "Clone",
    "+ Клон": "+ Clone",
    "Автор приложения: nik.reneyj (тема на 4PDA ↗)": "App author: nik.reneyj (4PDA topic ↗)",
    "Тема на 4PDA (Форум)": "4PDA topic (forum)",
    "тема на 4PDA": "4PDA topic",
    "Сток ~130 Гц (0)": "Stock ~130 Hz (0)",
    "🔄 Сток ~130 Гц (0)": "🔄 Stock ~130 Hz (0)",
    "Root активен • Сток ~130 Гц (готов к 300+ Гц)": "Root active • Stock ~130 Hz (ready for 300+ Hz)",
}


def add_string(strings, value):
    if value and ("(?!" in value or "(?<!" in value):
        return
    if value and CYRILLIC.search(value):
        strings.add(value)
        normalized = value.replace("\\n", "\n").replace("\\t", "\t")
        if normalized != value and CYRILLIC.search(normalized):
            strings.add(normalized)
        for part in FORMAT.split(value):
            if len(part.strip()) >= 2 and CYRILLIC.search(part):
                strings.add(part)
                normalized_part = part.replace("\\n", "\n").replace("\\t", "\t")
                if normalized_part != part and CYRILLIC.search(normalized_part):
                    strings.add(normalized_part)


def extract_strings():
    strings = set(OVERRIDES)
    for path in JAVA_DIR.glob("*.java"):
        if path.name == "R.java":
            continue
        text = path.read_text(encoding="utf-8")
        for match in JAVA_STRING.finditer(text):
            try:
                value = json.loads(match.group(0))
            except Exception:
                continue
            add_string(strings, value)
    for path in (APP / "res").rglob("*.xml"):
        if "values-en" in path.parts:
            continue
        try:
            root = ET.parse(path).getroot()
        except ET.ParseError:
            continue
        for element in root.iter():
            for value in element.attrib.values():
                add_string(strings, value)
            if element.text:
                add_string(strings, element.text.strip())
    return sorted(strings)


def protect(value):
    tokens = []

    def replace(match):
        token = f"ZXQ{len(tokens)}QXZ"
        tokens.append((token, match.group(0)))
        return token

    return TECHNICAL.sub(replace, value), tokens


def translate(value):
    if value in OVERRIDES:
        return OVERRIDES[value]
    protected, tokens = protect(value)
    query = urllib.parse.urlencode({
        "client": "gtx",
        "sl": "ru",
        "tl": "en",
        "dt": "t",
        "q": protected,
    })
    request = urllib.request.Request(
        "https://translate.googleapis.com/translate_a/single?" + query,
        headers={"User-Agent": "Mozilla/5.0"},
    )
    last_error = None
    for attempt in range(3):
        try:
            with urllib.request.urlopen(request, timeout=30) as response:
                data = json.load(response)
            result = "".join(part[0] for part in data[0])
            for token, original in tokens:
                if token not in result:
                    raise ValueError(f"Translation changed technical token {token}: {value}")
                result = result.replace(token, original)
            return result
        except Exception as exc:
            last_error = exc
            time.sleep(1.5 * (attempt + 1))
    raise RuntimeError(f"{value}: {last_error}")


def normalize_resource(value):
    value = re.sub(r"\\+n", "\n", value)
    value = re.sub(r"\\+t", "\t", value)
    value = re.sub(r"\\+r", "\r", value)
    return re.sub(r"\\+'", "'", value)


def read_resource_values(path):
    values = {}
    if path.exists():
        root = ET.parse(path).getroot()
        for element in root.findall("string"):
            values[element.attrib["name"]] = normalize_resource(element.text or "")
    return values


def escape_resource(value):
    value = normalize_resource(value)
    value = value.replace("\\", "\\\\").replace("\n", "\\n").replace("\t", "\\t")
    return html.escape(value.replace("'", "\\'"), quote=False)


def write_ui_resources(defaults, english):
    for path, values in [
        (APP / "res" / "values" / "ui_strings.xml", defaults),
        (APP / "res" / "values-en" / "ui_strings.xml", english),
    ]:
        lines = ["<?xml version=\"1.0\" encoding=\"utf-8\"?>", "<resources>"]
        for name in sorted(values):
            lines.append(f'    <string name="{name}" formatted="false">{escape_resource(values[name])}</string>')
        lines.append("</resources>")
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text("\n".join(lines) + "\n", encoding="utf-8")


def migrate_layout_strings(translations):
    defaults = read_resource_values(APP / "res" / "values" / "ui_strings.xml")
    english = read_resource_values(APP / "res" / "values-en" / "ui_strings.xml")
    pattern = re.compile(r'android:(text|hint|contentDescription)="([^"]*)"')
    migrated = 0
    for path in (APP / "res" / "layout").glob("*.xml"):
        text = path.read_text(encoding="utf-8")
        prefix = re.sub(r"[^a-z0-9_]", "_", path.stem.lower())
        counter = 0

        def replace(match):
            nonlocal counter, migrated
            raw = html.unescape(match.group(2))
            if not CYRILLIC.search(raw):
                return match.group(0)
            counter += 1
            name = f"ui_{prefix}_{counter}"
            while name in defaults and defaults[name] != raw:
                counter += 1
                name = f"ui_{prefix}_{counter}"
            defaults[name] = raw
            normalized = raw.replace("\\n", "\n").replace("\\t", "\t")
            english[name] = translations.get(raw, translations.get(normalized, raw))
            migrated += 1
            return f'android:{match.group(1)}="@string/{name}"'

        updated = pattern.sub(replace, text)
        if updated != text:
            path.write_text(updated, encoding="utf-8")
    for name, raw in defaults.items():
        normalized = raw.replace("\\n", "\n").replace("\\t", "\t")
        translated = translations.get(raw, translations.get(normalized))
        if translated is not None:
            english[name] = translated
        elif not CYRILLIC.search(raw):
            english[name] = raw
    write_ui_resources(defaults, english)
    print(f"Migrated {migrated} static XML strings; total UI resources: {len(defaults)}", flush=True)


def write_resources(translations):
    source = ET.parse(STRINGS).getroot()
    lines = ["<?xml version=\"1.0\" encoding=\"utf-8\"?>", "<resources>"]
    for element in source.findall("string"):
        name = element.attrib["name"]
        value = element.text or ""
        normalized = value.replace("\\n", "\n").replace("\\t", "\t")
        translated = translations.get(value, translations.get(normalized, value))
        if not CYRILLIC.search(value):
            translated = value
        translated = normalize_resource(translated)
        translated = translated.replace("\\", "\\\\").replace("\n", "\\n").replace("\t", "\\t")
        translated = translated.replace("'", "\\'")
        translated = html.escape(translated, quote=False)
        lines.append(f'    <string name="{name}">{translated}</string>')
    lines.append("</resources>")
    STRINGS_EN.parent.mkdir(parents=True, exist_ok=True)
    STRINGS_EN.write_text("\n".join(lines) + "\n", encoding="utf-8")


def main():
    strings = extract_strings()
    translations = {}
    if OUT.exists():
        translations = json.loads(OUT.read_text(encoding="utf-8"))
    translations.update(OVERRIDES)
    for key, value in list(translations.items()):
        translations[key] = value.replace("w3bsit3-dns.com", "4PDA")
    missing = [value for value in strings if value not in translations]
    print(f"Russian strings: {len(strings)}; cached: {len(strings) - len(missing)}; missing: {len(missing)}", flush=True)
    failures = []
    completed = 0
    with concurrent.futures.ThreadPoolExecutor(max_workers=6) as executor:
        futures = {executor.submit(translate, value): value for value in missing}
        for future in concurrent.futures.as_completed(futures):
            value = futures[future]
            try:
                translations[value] = future.result()
            except Exception as exc:
                failures.append(str(exc))
            completed += 1
            if completed % 25 == 0 or completed == len(missing):
                print(f"Translated {completed}/{len(missing)}; failures: {len(failures)}", flush=True)
                OUT.write_text(json.dumps(translations, ensure_ascii=False, indent=2, sort_keys=True) + "\n", encoding="utf-8")
    selected = {value: translations[value] for value in strings if value in translations}
    OUT.write_text(json.dumps(selected, ensure_ascii=False, indent=2, sort_keys=True) + "\n", encoding="utf-8")
    migrate_layout_strings(selected)
    write_resources(selected)
    print(f"Wrote {len(selected)} translations to {OUT}", flush=True)
    print(f"Wrote {STRINGS_EN}", flush=True)
    if failures:
        print("\n".join(failures), flush=True)
        raise SystemExit(1)


if __name__ == "__main__":
    main()
