#!/usr/bin/env python3
"""Turn the CHANGELOG Unreleased section into release notes for a version.

Usage:
  prepare_release.py VERSION VERSION_CODE [--update-changelog] [--notes FILE]
"""
from __future__ import annotations

import argparse
import datetime as dt
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
CHANGELOG = ROOT / "CHANGELOG.md"
UNRELEASED = re.compile(r"^## \[Unreleased\]\s*\n(.*?)(?=\n## \[|\Z)", re.DOTALL | re.MULTILINE)


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("version")
    parser.add_argument("version_code", type=int)
    parser.add_argument("--update-changelog", action="store_true")
    parser.add_argument("--notes", default="")
    args = parser.parse_args()

    text = CHANGELOG.read_text(encoding="utf-8")
    match = UNRELEASED.search(text)
    if not match:
        raise SystemExit("CHANGELOG.md has no ## [Unreleased] section")
    content = match.group(1).strip()
    if not content:
        content = "### Changed\n\n- maintenance release."
    today = dt.datetime.now(dt.timezone.utc).date().isoformat()
    notes = f"{content}\n\nversionCode: {args.version_code}\n"

    if args.notes:
        Path(args.notes).write_text(notes, encoding="utf-8")
    if args.update_changelog:
        replacement = f"## [Unreleased]\n\n## [{args.version}] - {today}\n\n{content}\n"
        updated = text[: match.start()] + replacement + text[match.end():]
        CHANGELOG.write_text(updated, encoding="utf-8")
    print(f"prepared release notes for {args.version} (versionCode {args.version_code})")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
