#!/usr/bin/env python3
"""Prints failing unit test names and lint errors as GitHub annotations."""
from __future__ import annotations

import glob
import xml.etree.ElementTree as ET


def annotate(message: str, path: str | None = None) -> None:
    msg = message.replace("\n", " ").replace("%", "%25").replace("\r", "")
    if path:
        print(f"::error file={path}::{msg}")
    else:
        print(f"::error::{msg}")


def tests() -> None:
    seen = 0
    for report in sorted(glob.glob("**/build/test-results/**/TEST-*.xml", recursive=True)):
        try:
            root = ET.parse(report).getroot()
        except ET.ParseError:
            continue
        for case in root.iter("testcase"):
            for failure in list(case.findall("failure")) + list(case.findall("error")):
                seen += 1
                text = (failure.get("message") or failure.text or "").strip()
                annotate(f"{case.get('classname')}.{case.get('name')}: {text[:600]}", path=report)
    if seen == 0:
        annotate("unit tests failed but no failure was found in the test reports")


def lint() -> None:
    for name in ("app/build/reports/lint-results-debug.txt", "build/reports/lint-results-debug.txt"):
        try:
            with open(name, encoding="utf-8", errors="replace") as handle:
                text = handle.read()
        except OSError:
            continue
        lines = [line for line in text.splitlines() if ": Error:" in line or line.startswith("Error:")]
        for line in lines[:40]:
            annotate(f"lint: {line[:600]}", path=name)
        if not lines:
            annotate("lint failed but no error line was found in the lint report", path=name)


if __name__ == "__main__":
    tests()
    lint()
