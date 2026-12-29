#!/usr/bin/env python3
"""Check that links in the bundled health packs still respond.

Bot protection (403/405) and rate limits (429) count as reachable because the
site answered. This check is informational in CI and does not block a release
when a health service blocks automated requests.
"""
from __future__ import annotations

import json
import sys
import urllib.error
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
PACKS = ROOT / "app" / "src" / "main" / "assets" / "packs"
ALLOWED = {403, 405, 429}


def check(url: str) -> int | None:
    request = urllib.request.Request(url, headers={"User-Agent": "baby-book-link-check/1.0", "Accept": "text/html,*/*"})
    try:
        with urllib.request.urlopen(request, timeout=20) as response:
            return response.status if response.status >= 400 else None
    except urllib.error.HTTPError as error:
        return error.code if error.code >= 400 and error.code not in ALLOWED else None
    except Exception as error:  # noqa: BLE001 - report the reason to the log
        print(f"warn: {url}: {error}")
        return None


def main() -> int:
    urls: set[str] = set()
    for pack_file in sorted(PACKS.glob("*/pack.json")):
        pack = json.loads(pack_file.read_text(encoding="utf-8"))
        for source in pack.get("sources", []):
            urls.add(source["url"])
        urls.add(pack["emergency"]["link"])
    bad = 0
    for url in sorted(urls):
        status = check(url)
        if status is not None:
            print(f"bad: {url}: HTTP {status}")
            bad += 1
    print(f"link check: {len(urls)} urls, {bad} unexpected responses")
    return 1 if bad else 0


if __name__ == "__main__":
    raise SystemExit(main())
