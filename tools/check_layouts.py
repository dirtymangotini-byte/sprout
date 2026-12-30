#!/usr/bin/env python3
"""Static layout and text scaling checks for Sprout.

Checks that every screen can scroll at large text sizes, that headings and the
active child are present, that layouts use start/end (not left/right), that
controls are not given fixed heights, that font sizes come from the theme, and
that the activity asks for resize-on-keyboard and right-to-left support.
"""
from __future__ import annotations

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
APP_SRC = ROOT / "app" / "src" / "main" / "java"
MANIFEST = ROOT / "app" / "src" / "main" / "AndroidManifest.xml"
MAIN_ACTIVITY = APP_SRC / "com" / "dirtymangotini" / "babybook" / "MainActivity.kt"

errors: list[str] = []


def fail(message: str) -> None:
    errors.append(message)


def screen_files() -> list[Path]:
    return sorted(p for p in APP_SRC.rglob("*Screen.kt")) + sorted(APP_SRC.rglob("TodayScreen.kt"))


def check_screens() -> None:
    for path in screen_files():
        rel = path.relative_to(ROOT)
        text = path.read_text(encoding="utf-8")
        if "verticalScroll" not in text and "LazyColumn" not in text:
            fail(f"{rel}: screen needs verticalScroll or LazyColumn so 200% text can be reached")
        if "ScreenTitle(" not in text and "ScreenHeader(" not in text:
            fail(f"{rel}: screen needs a ScreenTitle heading")
        onboarding = "Onboarding" in path.name
        if not onboarding and "ActiveChildBar(" not in text and "ActiveChildHeader(" not in text:
            fail(f"{rel}: screen needs the active child at the top")
    print(f"layouts: {len(screen_files())} screens checked")


def check_patterns() -> None:
    fixed_size = re.compile(r"\.(?:height|width)\(")
    for path in sorted(APP_SRC.rglob("*.kt")):
        rel = path.relative_to(ROOT)
        for number, line in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
            if "fontSize =" in line:
                fail(f"{rel}:{number}: font size must come from MaterialTheme.typography so it scales")
            if re.search(r"maxLines\s*=\s*1\b", line):
                fail(f"{rel}:{number}: maxLines = 1 can clip translated text at 200% font scale")
            if fixed_size.search(line) and "Spacer(" not in line and "Icon(" not in line and "size(" not in line:
                fail(f"{rel}:{number}: fixed height/width on a control or text container; use heightIn/minimum sizes")
            for bad in ("LayoutDirection.Ltr", "TextDirection.Ltr", "absolutePadding(", "AbsoluteArrangement"):
                if bad in line and path != MAIN_ACTIVITY:
                    fail(f"{rel}:{number}: {bad} breaks right-to-left layouts")


def check_growth_and_records() -> None:
    app = APP_SRC / "com" / "dirtymangotini" / "babybook"
    chart = app / "GrowthChart.kt"
    growth = app / "GrowthScreen.kt"
    records = app / "RecordListScreen.kt"
    for path in (chart, growth, records):
        if not path.is_file():
            fail(f"missing {path.name}")
    if chart.is_file():
        text = chart.read_text(encoding="utf-8")
        if "aspectRatio" not in text:
            fail("GrowthChart.kt: chart canvas needs aspectRatio so it scales without a fixed height")
        if "testTag(\"growth_chart_" not in text:
            fail("GrowthChart.kt: chart canvas needs a stable test tag for tests")
        if ".clickable(" in text:
            fail("GrowthChart.kt: use chart tap handling, not clickable, on the canvas")
    if growth.is_file():
        text = growth.read_text(encoding="utf-8")
        for needle in ("GrowthChartCard", "growth_corrected_note", "growth_centile_label", "growth_z_label", "growth_sex_needed"):
            if needle not in text:
                fail(f"GrowthScreen.kt is missing {needle}")
        if ".height(" in text:
            fail("GrowthScreen.kt: fixed height on a control or container")
    if records.is_file():
        text = records.read_text(encoding="utf-8")
        for needle in ("RecordListContent", "EmptyState(", "ChoiceChip", "Checkbox"):
            if needle not in text:
                fail(f"RecordListScreen.kt is missing {needle}")
        if "BackButton" not in text and "ScreenBackBar(" not in text:
            fail("RecordListScreen.kt is missing BackButton")
        if ".height(" in text:
            fail("RecordListScreen.kt: fixed height on a control or container")


def check_platform_settings() -> None:
    manifest = MANIFEST.read_text(encoding="utf-8")
    if 'android:supportsRtl="true"' not in manifest:
        fail("AndroidManifest.xml needs android:supportsRtl=\"true\"")
    if 'android:windowSoftInputMode="adjustResize"' not in manifest:
        fail("AndroidManifest.xml needs android:windowSoftInputMode=\"adjustResize\" so imePadding works")
    activity = MAIN_ACTIVITY.read_text(encoding="utf-8")
    if "LocalLayoutDirection provides" not in activity or "isRtlTag" not in activity:
        fail("MainActivity.kt must provide LocalLayoutDirection for right-to-left languages")


def main() -> int:
    check_screens()
    check_patterns()
    check_growth_and_records()
    check_platform_settings()
    if errors:
        print("LAYOUT CHECKS FAILED", file=sys.stderr)
        for error in errors:
            print(f" - {error}", file=sys.stderr)
        return 1
    print("layout checks passed")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
