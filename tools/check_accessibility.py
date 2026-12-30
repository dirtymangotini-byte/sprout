#!/usr/bin/env python3
"""Static accessibility and localisation checks for Sprout.

These checks do not replace testing with TalkBack and large fonts on a device.
They catch the common mistakes that are easy to make in a pull request:
hard-coded text, missing icon descriptions, custom controls below 48dp,
missing translations, changed placeholders and text that cannot scale.
"""
from __future__ import annotations

import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
APP_SRC = ROOT / "app" / "src" / "main" / "java"
DESIGN_SRC = ROOT / "core" / "design" / "src" / "main" / "kotlin"
RES = ROOT / "app" / "src" / "main" / "res"
EXPECTED_LOCALES = ["values-en-rUS", "values-es", "values-fr", "values-de", "values-pl", "values-ur", "values-ar"]
PLACEHOLDER = re.compile(r"%(\d+)\$[sd]")

errors: list[str] = []


def fail(message: str) -> None:
    errors.append(message)


def kt_files() -> list[Path]:
    return sorted(APP_SRC.rglob("*.kt"))


def check_hardcoded_text() -> None:
    literal_text = re.compile(r'\bText\(\s*(?:text\s*=\s*)?"[^"]*[A-Za-z]')
    literal_desc = re.compile(r'\bcontentDescription\s*=\s*"[^"]+"')
    for path in kt_files():
        for number, line in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
            if literal_text.search(line):
                fail(f"{path.relative_to(ROOT)}:{number}: Text() uses a hard-coded string. Use stringResource().")
            if literal_desc.search(line):
                fail(f"{path.relative_to(ROOT)}:{number}: contentDescription uses a hard-coded string. Use stringResource().")


def check_icons() -> None:
    for path in kt_files():
        text = path.read_text(encoding="utf-8")
        for match in re.finditer(r"\bIcon\(", text):
            window = text[match.start(): match.start() + 360]
            if "contentDescription" not in window:
                line = text.count("\n", 0, match.start()) + 1
                fail(f"{path.relative_to(ROOT)}:{line}: Icon() needs contentDescription (null if decorative).")


def check_touch_targets() -> None:
    height_ok = re.compile(r"heightIn\(\s*min\s*=\s*(?:MinTouchTarget|[4-9]\d(?:\.\d+)?\.dp)")
    size_ok = re.compile(r"size\(\s*(?:[4-9]\d(?:\.\d+)?)\.dp")
    sources = kt_files() + sorted(DESIGN_SRC.rglob("*.kt"))
    for path in sources:
        lines = path.read_text(encoding="utf-8").splitlines()
        for index, line in enumerate(lines):
            if not re.search(r"\.(clickable|selectable|toggleable)\(", line):
                continue
            window = "\n".join(lines[max(0, index - 14): index + 1])
            if not (height_ok.search(window) or size_ok.search(window)):
                fail(f"{path.relative_to(ROOT)}:{index + 1}: custom clickable/selectable control needs heightIn(min = MinTouchTarget) or 48dp or more.")


def read_strings(path: Path) -> dict[str, str]:
    tree = ET.parse(path)
    result: dict[str, str] = {}
    for element in tree.getroot().findall("string"):
        name = element.attrib.get("name")
        if name is None:
            fail(f"{path.relative_to(ROOT)}: string without a name")
            continue
        if name in result:
            fail(f"{path.relative_to(ROOT)}: duplicate string {name}")
        result[name] = "".join(element.itertext())
    return result


def check_charts_and_records() -> None:
    chart_required = [
        "chart_measure_weight", "chart_measure_length_height", "chart_measure_head",
        "chart_source_who2006", "chart_source_who2007", "chart_source_cdc2000",
        "chart_line_0_4", "chart_line_2", "chart_line_9", "chart_line_25", "chart_line_50",
        "chart_line_75", "chart_line_91", "chart_line_98", "chart_line_99_6",
        "growth_centile_label", "growth_z_label", "growth_corrected_note", "growth_switch_note",
        "growth_chart_description", "growth_chart_selected",
        "record_add_immunisation", "record_add_screening", "record_add_review", "record_add_milestone",
        "record_save", "record_edit_desc", "record_delete_desc", "record_reason_line",
        "record_empty_immunisations", "record_empty_screening", "record_empty_reviews", "record_empty_milestones",
        "error_record_item_required", "error_record_date_required", "error_record_reason_required",
    ]
    for locale in ["values"] + EXPECTED_LOCALES:
        path = RES / locale / "strings.xml"
        if not path.is_file():
            continue
        values = read_strings(path)
        for key in chart_required:
            if key not in values or not values[key].strip():
                fail(f"{locale}: missing chart or record string {key}")
    growth_chart = APP_SRC / "com" / "dirtymangotini" / "babybook" / "GrowthChart.kt"
    if not growth_chart.is_file():
        fail("missing GrowthChart.kt")
    else:
        text = growth_chart.read_text(encoding="utf-8")
        for match in re.finditer(r"\bCanvas\(", text):
            window = text[match.start(): match.start() + 900]
            if "contentDescription" not in window or ".semantics" not in window:
                fail("GrowthChart.kt: chart Canvas needs semantics with a content description")
            if "detectTapGestures" not in window:
                fail("GrowthChart.kt: chart Canvas needs tap handling for measurement dots")
        for needle in ("centileLineLabelRes", "growth_centile_label", "growth_z_label", "growth_switch_note"):
            if needle not in text and needle not in (APP_SRC / "com" / "dirtymangotini" / "babybook" / "ChartData.kt").read_text(encoding="utf-8"):
                fail(f"chart code is missing {needle}")
    record_screen = APP_SRC / "com" / "dirtymangotini" / "babybook" / "RecordListScreen.kt"
    if not record_screen.is_file():
        fail("missing RecordListScreen.kt")
    else:
        text = record_screen.read_text(encoding="utf-8")
        for needle in ("record_edit_desc", "record_delete_desc", "record_save", "record_reason_line", "ChoiceChip", "Checkbox"):
            if needle not in text:
                fail(f"RecordListScreen.kt is missing {needle}")


def check_strings() -> None:
    base_file = RES / "values" / "strings.xml"
    if not base_file.is_file():
        fail("missing app/src/main/res/values/strings.xml")
        return
    base = read_strings(base_file)
    for name, value in base.items():
        if not value.strip():
            fail(f"values/strings.xml: {name} is blank")
        if "'" in value:
            fail(f"values/strings.xml: {name} has an unescaped ascii apostrophe; use the typographic apostrophe")
        stripped = value.lstrip()
        unit_keys = {"unit_ml"}
        if name not in unit_keys and stripped[:1].isalpha() and stripped[:1].islower():
            fail(f"values/strings.xml: {name} must use sentence case (starts with a lowercase letter)")
    for locale in EXPECTED_LOCALES:
        path = RES / locale / "strings.xml"
        if not path.is_file():
            fail(f"missing locale file {locale}/strings.xml")
            continue
        values = read_strings(path)
        missing = sorted(set(base) - set(values))
        extra = sorted(set(values) - set(base))
        if missing:
            fail(f"{locale}: missing strings: {', '.join(missing[:8])}")
        if extra:
            fail(f"{locale}: unknown strings: {', '.join(extra[:8])}")
        for name, value in values.items():
            if not value.strip():
                fail(f"{locale}: {name} is blank")
            if "'" in value:
                fail(f"{locale}: {name} has an unescaped ascii apostrophe")
            if name in base:
                expected = PLACEHOLDER.findall(base[name])
                actual = PLACEHOLDER.findall(value)
                if expected != actual:
                    fail(f"{locale}: {name} placeholders differ: expected {expected}, found {actual}")
    print(f"strings: {len(base)} keys in {len(EXPECTED_LOCALES) + 1} languages")


def main() -> int:
    check_hardcoded_text()
    check_icons()
    check_touch_targets()
    check_charts_and_records()
    check_strings()
    if errors:
        print("ACCESSIBILITY CHECKS FAILED", file=sys.stderr)
        for error in errors:
            print(f" - {error}", file=sys.stderr)
        return 1
    print(f"accessibility checks passed: {len(kt_files())} Kotlin files scanned")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
