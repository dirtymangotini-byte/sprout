#!/usr/bin/env python3
"""Print the next release version and android versionCode.

Reads base=x.y from version.properties and the latest vX.Y.Z git tag. The next
version is the base version on the first release, otherwise the next patch
above both the latest tag and the base. The first line is versionName and the
second line is versionCode = major*1000000 + minor*1000 + patch.
"""
from __future__ import annotations

import re
import subprocess
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]


def base_version() -> tuple[int, int]:
    text = (ROOT / "version.properties").read_text(encoding="utf-8")
    match = re.search(r"^base\s*=\s*(\d+)\.(\d+)\s*$", text, re.MULTILINE)
    if not match:
        raise SystemExit("version.properties must contain base=major.minor")
    return int(match.group(1)), int(match.group(2))


def latest_tag() -> tuple[int, int, int] | None:
    try:
        output = subprocess.check_output(
            ["git", "tag", "-l", "v*", "--sort=-v:refname"],
            cwd=ROOT,
            text=True,
            stderr=subprocess.DEVNULL,
        )
    except Exception:
        return None
    for line in output.splitlines():
        match = re.fullmatch(r"v(\d+)\.(\d+)\.(\d+)", line.strip())
        if match:
            return int(match.group(1)), int(match.group(2)), int(match.group(3))
    return None


def main() -> int:
    major, minor = base_version()
    base = (major, minor, 0)
    latest = latest_tag()
    if latest is None:
        result = base
    else:
        result = (latest[0], latest[1], latest[2] + 1)
        if result < base:
            result = base
    name = f"{result[0]}.{result[1]}.{result[2]}"
    code = result[0] * 1_000_000 + result[1] * 1000 + result[2]
    print(name)
    print(code)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
