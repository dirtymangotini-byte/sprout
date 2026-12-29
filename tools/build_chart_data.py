#!/usr/bin/env python3
"""Builds the bundled LMS growth table asset from official public sources.

The app never stores a centile or a z-score. It stores the published L, M and S
values and calculates the centile and z-score when shown. This script reads the
official WHO 2006, WHO 2007 and CDC 2000 files and writes
app/src/main/assets/charts/lms.json.

Sources:
- WHO child growth standards 0 to 5 years (2006), z-score expanded tables:
  weight-for-age, length/height-for-age, head circumference-for-age.
- WHO growth reference 5 to 19 years (2007): height-for-age, weight-for-age (5 to 10 years).
- CDC 2000 growth charts, LMS parameters: weight-for-age, stature-for-age,
  head circumference-for-age (24 to 36 months for the CDC segment).

The files are downloaded to a cache folder when it does not already have them.
This script is only for rebuilding the bundled data. The generated json file is
the data the app ships.
"""
from __future__ import annotations

import csv
import io
import json
import re
import sys
import urllib.request
import xml.etree.ElementTree as ET
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "app" / "src" / "main" / "assets" / "charts" / "lms.json"
CACHE = Path("/tmp/sprout-chart-cache")
CDN = "https://cdn.who.int/media/docs/default-source/child-growth/"

WHO_FILES = {
    "wfa_girls_0_5.xlsx": CDN + "child-growth-standards/indicators/weight-for-age/wfa_girls_0-to-5-years_zscores.xlsx?sfvrsn=4c03b8db_7",
    "wfa_boys_0_5.xlsx": CDN + "child-growth-standards/indicators/weight-for-age/wfa_boys_0-to-5-years_zscores.xlsx?sfvrsn=97a05331_9",
    "lhfa_girls_0_5.xlsx": CDN + "child-growth-standards/indicators/length-height-for-age/expandable-tables/lhfa-girls-zscore-expanded-tables.xlsx?sfvrsn=27f1e2cb_10",
    "lhfa_boys_0_5.xlsx": CDN + "child-growth-standards/indicators/length-height-for-age/expandable-tables/lhfa-boys-zscore-expanded-tables.xlsx?sfvrsn=7b4a3428_12",
    "hcfa_girls_0_5.xlsx": CDN + "child-growth-standards/indicators/head-circumference-for-age/expanded-tables/hcfa-girls-zscore-expanded-tables.xlsx?sfvrsn=3a34b8b0_8",
    "hcfa_boys_0_5.xlsx": CDN + "child-growth-standards/indicators/head-circumference-for-age/expanded-tables/hcfa-boys-zscore-expanded-tables.xlsx?sfvrsn=2ab1bec8_8",
    "who2007_hfa_girls.xlsx": CDN + "growth-reference-5-19-years/height-for-age-(5-19-years)/hfa-girls-z-who-2007-exp.xlsx",
    "who2007_hfa_boys.xlsx": CDN + "growth-reference-5-19-years/height-for-age-(5-19-years)/hfa-boys-z-who-2007-exp.xlsx",
    "who2007_wfa_girls.xlsx": CDN + "growth-reference-5-19-years/weight-for-age-(5-10-years)/hfa-girls-z-who-2007-exp_7ea58763-36a2-436d-bef0-7fcfbadd2820.xlsx",
    "who2007_wfa_boys.xlsx": CDN + "growth-reference-5-19-years/weight-for-age-(5-10-years)/hfa-boys-z-who-2007-exp_0ff9c43c-8cc0-4c23-9fc6-81290675e08b.xlsx",
}
CDC_FILES = {
    "wtage.csv": "https://www.cdc.gov/growthcharts/data/zscore/wtage.csv",
    "statage.csv": "https://www.cdc.gov/growthcharts/data/zscore/statage.csv",
    "hcageinf.csv": "https://www.cdc.gov/growthcharts/data/zscore/hcageinf.csv",
}
DAYS_PER_MONTH = 30.4375
NS = {"m": "http://schemas.openxmlformats.org/spreadsheetml/2006/main"}


def fetch(name: str, url: str) -> Path:
    CACHE.mkdir(parents=True, exist_ok=True)
    path = CACHE / name
    if not path.is_file() or path.stat().st_size == 0:
        request = urllib.request.Request(url, headers={"User-Agent": "sprout-chart-data-builder/1.0"})
        with urllib.request.urlopen(request, timeout=60) as response:
            path.write_bytes(response.read())
        print(f"downloaded {name}", file=sys.stderr)
    return path


def xlsx_rows(path: Path) -> list[list[str]]:
    with zipfile.ZipFile(path) as archive:
        shared: list[str] = []
        if "xl/sharedStrings.xml" in archive.namelist():
            root = ET.fromstring(archive.read("xl/sharedStrings.xml"))
            for si in root.findall("m:si", NS):
                shared.append("".join(t.text or "" for t in si.iter("{http://schemas.openxmlformats.org/spreadsheetml/2006/main}t")))
        root = ET.fromstring(archive.read("xl/worksheets/sheet1.xml"))
        rows: list[list[str]] = []
        for row in root.findall(".//m:sheetData/m:row", NS):
            values: list[str] = []
            for cell in row.findall("m:c", NS):
                value = cell.find("m:v", NS)
                text = "" if value is None else (value.text or "")
                if cell.attrib.get("t") == "s" and text:
                    text = shared[int(text)]
                values.append(text)
            rows.append(values)
        return rows


def round_row(x: float, l: float, m: float, s: float) -> list[float]:
    return [round(x, 2), round(l, 5), round(m, 4), round(s, 5)]


def who_2006_table(path: Path, x_factor: float) -> list[list[float]]:
    rows = xlsx_rows(path)
    header = rows[0]
    idx = {name: i for i, name in enumerate(header)}
    out = []
    for row in rows[1:]:
        if not row or not row[0]:
            continue
        x = float(row[idx["Month" if "Month" in idx else "Day"]]) * x_factor
        out.append(round_row(x, float(row[idx["L"]]), float(row[idx["M"]]), float(row[idx["S"]])))
    return out


def who_2007_table(path: Path) -> list[list[float]]:
    rows = xlsx_rows(path)
    header = rows[0]
    idx = {name: i for i, name in enumerate(header)}
    out = []
    for row in rows[1:]:
        if not row or not row[0]:
            continue
        x = float(row[idx["Month"]]) * DAYS_PER_MONTH
        out.append(round_row(x, float(row[idx["L"]]), float(row[idx["M"]]), float(row[idx["S"]])))
    return out


def cdc_table(path: Path, min_age_months: float = 0.0) -> list[list[float]]:
    out = []
    for row in csv.DictReader(io.StringIO(path.read_text(encoding="utf-8-sig"))):
        age = float(row["Agemos"])
        if age < min_age_months - 0.001:
            continue
        out.append(round_row(age * DAYS_PER_MONTH, float(row["L"]), float(row["M"]), float(row["S"])))
    return out


def main() -> int:
    names = {name: fetch(name, url) for name, url in {**WHO_FILES, **CDC_FILES}.items()}

    def who06(name: str, factor: float) -> list[list[float]]:
        return who_2006_table(names[name], factor)

    def monthly(name: str) -> list[list[float]]:
        return who_2006_table(names[name], DAYS_PER_MONTH)

    def who07(name: str) -> list[list[float]]:
        return who_2007_table(names[name])

    tables: dict[str, dict] = {}
    for sex, suffix in (("female", "girls"), ("male", "boys")):
        tables[f"who-2006|weightForAge|{sex}"] = {"x": "ageDays", "lms": monthly(f"wfa_{suffix}_0_5.xlsx")}
        tables[f"who-2006|lengthForAge|{sex}"] = {"x": "ageDays", "lms": who06(f"lhfa_{suffix}_0_5.xlsx", 1.0)}
        tables[f"who-2006|headForAge|{sex}"] = {"x": "ageDays", "lms": who06(f"hcfa_{suffix}_0_5.xlsx", 1.0)}
        tables[f"who-2007|heightForAge|{sex}"] = {"x": "ageDays", "lms": who07(f"who2007_hfa_{suffix}.xlsx")}
        tables[f"who-2007|weightForAge|{sex}"] = {"x": "ageDays", "lms": who07(f"who2007_wfa_{suffix}.xlsx")}
        tables[f"cdc-2000|weightForAge|{sex}"] = {"x": "ageDays", "lms": cdc_table(names["wtage.csv"])}
        tables[f"cdc-2000|heightForAge|{sex}"] = {"x": "ageDays", "lms": cdc_table(names["statage.csv"])}
        tables[f"cdc-2000|headForAge|{sex}"] = {"x": "ageDays", "lms": cdc_table(names["hcageinf.csv"], 24.0)}

    payload = {
        "version": "2026-12-29",
        "note": "lms values only. the app calculates centiles and z-scores. no centile is stored.",
        "sources": {
            "who-2006": {
                "title": "WHO child growth standards, 0 to 5 years",
                "url": "https://www.who.int/tools/child-growth-standards/standards",
                "sourceDate": "2006",
                "license": "WHO child growth standards, free to use with attribution",
            },
            "who-2007": {
                "title": "WHO growth reference data, 5 to 19 years",
                "url": "https://www.who.int/tools/growth-reference-data-for-5to19-years",
                "sourceDate": "2007",
                "license": "WHO growth reference, free to use with attribution",
            },
            "cdc-2000": {
                "title": "CDC 2000 growth charts, LMS parameters",
                "url": "https://www.cdc.gov/growthcharts/zscore.htm",
                "sourceDate": "2000",
                "license": "public domain (US government work)",
            },
        },
        "tables": tables,
    }
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text(json.dumps(payload, separators=(",", ":"), ensure_ascii=False) + "\n", encoding="utf-8")
    rows = sum(len(table["lms"]) for table in tables.values())
    print(f"wrote {OUT.relative_to(ROOT)}: {len(tables)} tables, {rows} rows, {OUT.stat().st_size} bytes")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
