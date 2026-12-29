#!/usr/bin/env python3
"""Builds the seed region packs.

The generated json files are the data the app ships. The reviewer edits the json files,
not this script. Run this script only when rebuilding the first seed data.
"""
from __future__ import annotations

import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
PACKS = ROOT / "app" / "src" / "main" / "assets" / "packs"
REVIEW_DATE = "2026-12-29"

DISCLAIMER = {
    "en": "parent-held summary. entered by a parent or carer. not an official medical record. confirm with the official record.",
    "en-US": "parent-held summary. entered by a parent or carer. not an official medical record. confirm with the official record.",
    "es": "resumen en poder de los padres. introducido por un padre, madre o cuidador. no es un historial médico oficial. confírmalo con el historial oficial.",
    "fr": "résumé conservé par les parents. saisi par un parent ou un proche. ce n’est pas un dossier médical officiel. vérifiez avec le dossier officiel.",
    "de": "zusammenfassung in elternhand. von einem elternteil oder einer betreuungsperson eingetragen. keine offizielle patientenakte. bitte mit der offiziellen akte abgleichen.",
    "pl": "podsumowanie prowadzone przez rodziców. wpisane przez rodzica lub opiekuna. to nie jest oficjalna dokumentacja medyczna. potwierdź w oficjalnej dokumentacji.",
    "ur": "والدین کے پاس رکھا گیا خلاصہ۔ والد یا نگہداشت کنندہ نے درج کیا۔ یہ سرکاری طبی ریکارڈ نہیں۔ سرکاری ریکارڈ سے تصدیق کریں۔",
    "ar": "ملخص يحتفظ به الوالدان. أدخله أحد الوالدين أو مقدم الرعاية. ليس سجلاً طبياً رسمياً. تحقق منه مع السجل الرسمي.",
}


def loc(**values: str) -> dict[str, str]:
    return {key.replace("_", "-"): value for key, value in values.items()}


def source(id_: str, title: str, publisher: str, url: str, source_date: str = REVIEW_DATE) -> dict:
    return {
        "id": id_,
        "title": title,
        "publisher": publisher,
        "url": url,
        "sourceDate": source_date,
        "reviewDate": REVIEW_DATE,
    }


def item(id_: str, title: str, min_days: int | None, max_days: int | None, sources: list[str],
         label: str = "", details: str = "", questions: list[str] | None = None,
         cohort: dict | None = None) -> dict:
    out = {
        "id": id_,
        "title": {"en": title},
        "ageRange": {
            "minDays": min_days,
            "maxDays": max_days,
            "label": {"en": label} if label else {},
        },
        "sourceIds": sources,
        "reviewDate": REVIEW_DATE,
    }
    if details:
        out["details"] = {"en": details}
    if questions:
        out["questions"] = [{"en": q} for q in questions]
    if cohort:
        out["cohortRule"] = cohort
    return out


def milestone_groups(source_id: str) -> list[dict]:
    disclaimer = {"en": "parent-recorded firsts. this is not a screening test and the app does not score development."}
    groups = [
        ("firsts-0-3-months", "firsts, 0 to 3 months", 0, 91, "0 to 3 months", [
            ("first-smile", "first smile"),
            ("holds-head-up", "holds head up for a short time"),
            ("follows-with-eyes", "follows you with their eyes"),
        ]),
        ("firsts-4-6-months", "firsts, 4 to 6 months", 92, 182, "4 to 6 months", [
            ("laughs", "laughs out loud"),
            ("reaches-for-toys", "reaches for a toy"),
            ("rolls-over", "rolls over"),
        ]),
        ("firsts-7-12-months", "firsts, 7 to 12 months", 183, 365, "7 to 12 months", [
            ("sits-without-support", "sits without support"),
            ("first-tooth", "first tooth"),
            ("first-word", "first word or babble"),
        ]),
        ("firsts-12-24-months", "firsts, 12 to 24 months", 366, 730, "12 to 24 months", [
            ("first-steps", "first steps"),
            ("points-to-ask", "points to ask for something"),
            ("walks-alone", "walks alone"),
        ]),
    ]
    return [
        {
            "id": group_id,
            "title": {"en": title},
            "ageRange": {"minDays": min_days, "maxDays": max_days, "label": {"en": label}},
            "items": [{"id": item_id, "label": {"en": item_label}} for item_id, item_label in items],
            "disclaimer": disclaimer,
            "sourceIds": [source_id],
            "reviewDate": REVIEW_DATE,
        }
        for group_id, title, min_days, max_days, label, items in groups
    ]


def charts(entries: list[tuple[str, str, str, int | None, int | None, float | None, float | None, str, list[str]]]) -> list[dict]:
    result = []
    for id_, measure, x_axis, min_age, max_age, min_x, max_x, source_id, lines in entries:
        for sex in ("female", "male"):
            chart = {
                "id": f"{id_}-{sex}",
                "measure": measure,
                "xAxis": x_axis,
                "sex": sex,
                "sourceId": source_id,
                "lineSet": lines,
                "startsAt50WeeksPma": True,
            }
            if x_axis == "ageDays":
                chart["minAgeDays"] = min_age
                chart["maxAgeDays"] = max_age
            else:
                chart["minX"] = min_x
                chart["maxX"] = max_x
                if min_age is not None:
                    chart["minAgeDays"] = min_age
                if max_age is not None:
                    chart["maxAgeDays"] = max_age
            result.append(chart)
    return result


GROWTH_LINES = ["0.4", "2", "9", "25", "50", "75", "91", "98", "99.6"]
WHO_2006_LINES = GROWTH_LINES
WHO_2007_LINES = GROWTH_LINES
CDC_2000_LINES = GROWTH_LINES

UK_NAME = loc(
    en="england (uk)", en_US="england (uk)", es="inglaterra (reino unido)",
    fr="angleterre (royaume-uni)", de="england (vereinigtes königreich)",
    pl="anglia (wielka brytania)", ur="انگلینڈ (برطانیہ)", ar="إنجلترا (المملكة المتحدة)",
)

USA_NAME = loc(
    en="united states", en_US="united states", es="estados unidos", fr="états-unis",
    de="vereinigte staaten", pl="stany zjednoczone", ur="ریاستہائے متحدہ", ar="الولايات المتحدة",
)

UK_BANNER = loc(
    en="this is the who standard, not the uk-who chart in your red book.",
    en_US="this is the who standard, not the uk-who chart in your red book.",
    es="este es el estándar de la oms, no la gráfica uk-who de tu libro rojo.",
    fr="il s’agit de la norme de l’oms, et non de la courbe uk-who de votre carnet de santé.",
    de="dies ist der who-standard, nicht die uk-who-kurve in ihrem roten buch.",
    pl="to jest standard who, a nie wykres uk-who z twojej czerwonej książeczki.",
    ur="یہ who کا معیار ہے، آپ کی سرخ کتاب والا uk-who چارٹ نہیں۔",
    ar="هذا هو معيار منظمة الصحة العالمية، وليس مخطط uk-who الموجود في كتابك الأحمر.",
)

USA_BANNER = loc(
    en="the who chart stops at 2 years. the cdc chart starts at 2 years. points are not joined across the change.",
    en_US="the who chart stops at 2 years. the cdc chart starts at 2 years. points are not joined across the change.",
    es="la gráfica de la oms termina a los 2 años. la gráfica de los cdc empieza a los 2 años. los puntos no se unen en el cambio.",
    fr="la courbe de l’oms s’arrête à 2 ans. celle des cdc commence à 2 ans. les points ne sont pas reliés lors du changement.",
    de="die who-kurve endet mit 2 jahren. die cdc-kurve beginnt mit 2 jahren. die punkte werden beim wechsel nicht verbunden.",
    pl="wykres who kończy się w wieku 2 lat. wykres cdc zaczyna się w wieku 2 lat. punkty nie są łączone przy zmianie.",
    ur="who چارٹ 2 سال پر ختم ہوتا ہے۔ cdc چارٹ 2 سال سے شروع ہوتا ہے۔ تبدیلی پر پوائنٹس نہیں جوڑے جاتے۔",
    ar="ينتهي مخطط منظمة الصحة العالمية عند عامين. يبدأ مخطط cdc عند عامين. لا تُوصل النقاط عبر التغيير.",
)


def build_uk() -> dict:
    sources = [
        source("nhs-reviews", "baby reviews and the red book", "nhs", "https://www.nhs.uk/baby/babys-development/height-weight-and-reviews/baby-reviews"),
        source("nhs-newborn-screening", "newborn screening overview", "nhs", "https://www.nhs.uk/baby/newborn-screening/overview"),
        source("govuk-immunisation-schedule", "complete routine immunisation schedule from 1 july 2026", "gov.uk", "https://www.gov.uk/government/publications/the-complete-routine-immunisation-schedule/complete-routine-immunisation-schedule-from-1-july-2026", "2026-07-01"),
        source("nhs-vitamin-d", "vitamin d", "nhs", "https://www.nhs.uk/conditions/vitamins-and-minerals/vitamin-d"),
        source("nhs-baby-development", "baby and toddler development", "nhs", "https://www.nhs.uk/baby/babys-development/"),
        source("who-2006", "who child growth standards", "world health organization", "https://www.who.int/tools/child-growth-standards"),
        source("who-2007", "who growth reference data for 5 to 19 years", "world health organization", "https://www.who.int/tools/growth-reference-data-for-5to19-years"),
        source("rcpch-0-4", "uk-who growth charts 0 to 4 years", "rcpch", "https://www.rcpch.ac.uk/resources/uk-who-growth-charts-0-4-years"),
        source("rcpch-2-18", "uk-who growth charts 2 to 18 years", "rcpch", "https://www.rcpch.ac.uk/resources/uk-who-growth-charts-2-18-years"),
        source("rcpch-licensing", "growth references and licensing", "rcpch", "https://growth.rcpch.ac.uk/clinician/growth-references"),
    ]

    reviews = [
        item("new-baby", "new baby review", 10, 14, ["nhs-reviews"], "10 to 14 days",
             questions=["how are feeds going?", "how are you feeling?", "what would you like to ask?"]),
        item("six-to-eight-weeks", "6 to 8 week review", 42, 56, ["nhs-reviews"], "6 to 8 weeks",
             questions=["how are feeds and weight gains going?", "how is sleep?", "what would you like to ask?"]),
        item("nine-to-twelve-months", "9 to 12 month review", 270, 365, ["nhs-reviews"], "9 to 12 months",
             questions=["how is your baby moving and communicating?", "what foods are they trying?", "what would you like to ask?"]),
        item("two-to-two-and-a-half-years", "2 to 2.5 year review", 730, 913, ["nhs-reviews"], "2 to 2.5 years",
             questions=["how is your child talking and playing?", "how are they eating and sleeping?", "what would you like to ask?"]),
        item("school-entry", "school entry review", 1460, 1826, ["nhs-reviews"], "4 to 5 years",
             details="the school health service usually carries this out. this app stores a parent note only."),
    ]

    immunisations = [
        item("8-weeks", "8 week immunisations", 56, 56, ["govuk-immunisation-schedule"], "8 weeks",
             details="ask your clinic which vaccines are offered at this visit."),
        item("12-weeks", "12 week immunisations", 84, 84, ["govuk-immunisation-schedule"], "12 weeks",
             details="ask your clinic which vaccines are offered at this visit."),
        item("16-weeks", "16 week immunisations", 112, 112, ["govuk-immunisation-schedule"], "16 weeks",
             details="ask your clinic which vaccines are offered at this visit."),
        item("1-year", "immunisations at 1 year", 365, 365, ["govuk-immunisation-schedule"], "1 year",
             details="ask your clinic which vaccines are offered at this visit."),
        item("18-months", "immunisations at 18 months", 547, 547, ["govuk-immunisation-schedule"], "18 months",
             details="ask your clinic which vaccines are offered at this visit."),
        item("3-years-4-months", "immunisations at 3 years 4 months", 1216, 1247, ["govuk-immunisation-schedule"], "3 years 4 months",
             details="the pre-school booster is offered around this age. ask your clinic for the current offer."),
        item("annual-flu", "annual flu offer from age 2", 730, None, ["govuk-immunisation-schedule"], "from age 2, each autumn",
             details="the offer can change each season. ask your clinic."),
        item("hpv", "hpv immunisation", 4383, 4745, ["govuk-immunisation-schedule"], "12 to 13 years",
             details="usually offered through the school immunisation programme."),
        item("3-in-1-menacwy", "3-in-1 and menacwy immunisations", 5113, 5479, ["govuk-immunisation-schedule"], "14 years",
             details="usually offered through the school immunisation programme."),
    ]

    screening = [
        item("newborn-physical-exam", "newborn physical examination", 0, 3, ["nhs-newborn-screening"], "within 72 hours",
             details="the clinician checks the baby and records the result."),
        item("six-to-eight-week-exam", "physical examination at 6 to 8 weeks", 42, 56, ["nhs-newborn-screening"], "6 to 8 weeks",
             details="a second physical examination is usually offered."),
        item("blood-spot", "newborn blood spot test", 5, 8, ["nhs-newborn-screening"], "day 5, between days 5 and 8",
             details="the result comes from the newborn screening service."),
        item("hearing", "newborn hearing test", 0, 28, ["nhs-newborn-screening"], "by 4 weeks",
             details="a hearing screen is offered soon after birth."),
        item("pulse-oximetry", "pulse oximetry", 0, 2, ["nhs-newborn-screening"], "soon after birth, where offered",
             details="this check is done where the local service provides it."),
        item("vision-school-entry", "vision check at school entry", 1460, 1826, ["nhs-reviews"], "4 to 5 years",
             details="record the result as a parent note or ask your clinic where it was done."),
    ]

    vitamin_d = [
        item("vitamin-d-baby", "vitamin d for babies", 0, 365, ["nhs-vitamin-d"], "birth to 1 year",
             details="8.5 to 10 micrograms daily for breastfed babies, and for formula-fed babies who have less than 500 ml a day. show the nhs source. the app does not calculate a dose."),
        item("vitamin-d-child", "vitamin d from age 1", 365, 1826, ["nhs-vitamin-d"], "1 to 5 years",
             details="10 micrograms daily. show the nhs source. the app does not calculate a dose."),
    ]

    growth = {
        "notice": {"en": "who charts only. the licensed uk-who and uk 1990 charts are not included. who 2007 weight-for-age ends at 10 years; later weight stays in the table."},
        "banner": UK_BANNER,
        "correctionWindowYears": 2,
        "links": [
            {"id": "rcpch-0-4", "title": {"en": "official rcpch uk-who chart, 0 to 4 years"}, "url": "https://www.rcpch.ac.uk/resources/uk-who-growth-charts-0-4-years", "reviewDate": REVIEW_DATE},
            {"id": "rcpch-2-18", "title": {"en": "official rcpch chart, 2 to 18 years"}, "url": "https://www.rcpch.ac.uk/resources/uk-who-growth-charts-2-18-years", "reviewDate": REVIEW_DATE},
            {"id": "nhs-red-book", "title": {"en": "nhs page about reviews and the red book"}, "url": "https://www.nhs.uk/baby/babys-development/height-weight-and-reviews/baby-reviews", "reviewDate": REVIEW_DATE},
        ],
        "charts": charts([
            ("who2006-wfa", "weightForAge", "ageDays", 0, 1826, None, None, "who-2006", WHO_2006_LINES),
            ("who2006-lhfa", "lengthForAge", "ageDays", 0, 1826, None, None, "who-2006", WHO_2006_LINES),
            ("who2006-hcfa", "headForAge", "ageDays", 0, 1826, None, None, "who-2006", WHO_2006_LINES),
            ("who2006-bmifa", "bmiForAge", "ageDays", 0, 1826, None, None, "who-2006", WHO_2006_LINES),
            ("who2006-wfl", "weightForLength", "lengthCm", 0, 730, 45.0, 110.0, "who-2006", WHO_2006_LINES),
            ("who2006-wfh", "weightForHeight", "heightCm", 730, 1826, 65.0, 120.0, "who-2006", WHO_2006_LINES),
            ("who2007-hfa", "heightForAge", "ageDays", 1826, 6574, None, None, "who-2007", WHO_2007_LINES),
            ("who2007-bmifa", "bmiForAge", "ageDays", 1826, 6574, None, None, "who-2007", WHO_2007_LINES),
            ("who2007-wfa", "weightForAge", "ageDays", 1826, 3652, None, None, "who-2007", WHO_2007_LINES),
        ]),
    }

    return {
        "schemaVersion": 1,
        "id": "uk-eng",
        "name": UK_NAME,
        "version": "2026.12-seed",
        "effectiveFrom": REVIEW_DATE,
        "labels": {
            "nappy": loc(en="nappy", en_US="nappy", es="pañal", fr="couche", de="windel", pl="pielucha", ur="ڈائپر", ar="حفاض"),
            "centile": loc(en="centile", en_US="centile", es="percentil", fr="centile", de="perzentile", pl="centyl", ur="سینٹائل", ar="مئين"),
            "healthProfessional": loc(en="health visitor", en_US="health visitor", es="enfermera de salud infantil", fr="infirmière puéricultrice", de="kinderkrankenschwester", pl="położna środowiskowa", ur="ہیلتھ وزیرٹر", ar="ممرضة صحة الطفل"),
            "recordBook": loc(en="red book", en_US="red book", es="libro rojo", fr="carnet de santé", de="rotes buch", pl="czerwona książeczka", ur="سرخ کتاب", ar="الكتاب الأحمر"),
        },
        "units": {"defaultSystem": "metric"},
        "sources": sources,
        "reviews": reviews,
        "reviewCorrectionRules": [
            {"maxGestationWeeks": 31, "years": 2},
            {"maxGestationWeeks": 36, "years": 1},
        ],
        "immunisations": immunisations,
        "screening": screening,
        "milestones": milestone_groups("nhs-baby-development"),
        "vitaminD": vitamin_d,
        "guides": [],
        "signposts": [],
        "growth": growth,
        "poo": {},
        "emergency": {
            "number": "999",
            "wording": {"en": "call 999 or go to a&e for an emergency.", "es": "llama al 999 o ve a urgencias en una emergencia.", "ar": "اتصل بالرقم 999 أو اذهب إلى قسم الطوارئ في الحالات الطارئة."},
            "link": "https://www.nhs.uk/nhs-services/urgent-and-emergency-care-services/",
        },
        "export": {
            "pageSize": "a4",
            "title": {"en": "parent-held summary", "es": "resumen para el personal clínico", "fr": "résumé pour le soignant", "de": "zusammenfassung für die behandlung", "pl": "podsumowanie dla lekarza", "ur": "طبی عملے کے لیے خلاصہ", "ar": "ملخص لمقدم الرعاية الصحية"},
            "disclaimer": DISCLAIMER,
        },
    }


def build_usa() -> dict:
    sources = [
        source("aap-periodicity", "aap periodicity schedule", "american academy of pediatrics", "https://publications.aap.org/pediatriccare/pages/periodicity-schedule"),
        source("cdc-milestones", "cdc milestones", "cdc", "https://www.cdc.gov/act-early/milestones/index.html"),
        source("cdc-schedule", "child and adolescent immunisation schedule", "cdc", "https://www.cdc.gov/vaccines/hcp/imz-schedules/index.html"),
        source("hrsa-newborn-screening", "newborn screening process", "hrsa", "https://newbornscreening.hrsa.gov/newborn-screening-process"),
        source("cdc-vitamin-d", "vitamin d", "cdc", "https://www.cdc.gov/infant-toddler-nutrition/vitamins-minerals/vitamin-d.html"),
        source("who-2006", "who child growth standards", "world health organization", "https://www.who.int/tools/child-growth-standards"),
        source("cdc-2000", "cdc growth charts", "cdc", "https://www.cdc.gov/growth-chart-training/hcp/overview/recommended.html"),
        source("state-newborn-screening", "state newborn screening links", "hrsa", "https://newbornscreening.hrsa.gov/your-state"),
    ]

    reviews = [
        item("3-to-5-days", "newborn visit", 3, 5, ["aap-periodicity"], "3 to 5 days"),
        item("1-month", "1 month visit", 28, 45, ["aap-periodicity"], "1 month"),
        item("2-months", "2 month visit", 56, 75, ["aap-periodicity"], "2 months"),
        item("4-months", "4 month visit", 112, 140, ["aap-periodicity"], "4 months"),
        item("6-months", "6 month visit", 168, 200, ["aap-periodicity"], "6 months"),
        item("9-months", "9 month visit", 260, 300, ["aap-periodicity"], "9 months"),
        item("12-months", "12 month visit", 350, 395, ["aap-periodicity"], "12 months"),
        item("15-months", "15 month visit", 440, 480, ["aap-periodicity"], "15 months"),
        item("18-months", "18 month visit", 525, 565, ["aap-periodicity"], "18 months"),
        item("24-months", "24 month visit", 720, 760, ["aap-periodicity"], "24 months"),
        item("30-months", "30 month visit", 900, 940, ["aap-periodicity"], "30 months"),
        item("3-years", "3 year visit", 1080, 1130, ["aap-periodicity"], "3 years"),
        item("4-years", "4 year visit", 1440, 1490, ["aap-periodicity"], "4 years"),
        item("5-years", "5 year visit", 1800, 1850, ["aap-periodicity"], "5 years"),
        item("6-to-18-years", "yearly visits from 6 to 18 years", 2190, 6574, ["aap-periodicity"], "yearly from 6 to 18 years",
             details="the 11 to 12 year and 16 year visits are key points. this app stores reviews and parent notes, not checklists."),
    ]

    immunisations = [
        item("birth-to-2-years", "childhood immunisations, birth to 2 years", 0, 730, ["cdc-schedule"], "birth to 2 years",
             details="follow the current cdc child schedule and your clinic. the app does not calculate doses or catch-up schedules."),
        item("2-to-6-years", "childhood immunisations, 2 to 6 years", 730, 2190, ["cdc-schedule"], "2 to 6 years",
             details="follow the current cdc child schedule and your clinic."),
        item("7-to-10-years", "immunisations, 7 to 10 years", 2555, 4015, ["cdc-schedule"], "7 to 10 years",
             details="follow the current cdc schedule and your clinic."),
        item("11-to-12-years", "immunisations, 11 to 12 years", 4015, 4748, ["cdc-schedule"], "11 to 12 years",
             details="follow the current cdc adolescent schedule and your clinic."),
        item("13-to-15-years", "immunisations, 13 to 15 years", 4748, 5844, ["cdc-schedule"], "13 to 15 years",
             details="follow the current cdc adolescent schedule and your clinic."),
        item("16-to-18-years", "immunisations, 16 to 18 years", 5844, 6574, ["cdc-schedule"], "16 to 18 years",
             details="follow the current cdc adolescent schedule and your clinic."),
    ]

    screening = [
        item("newborn-blood-spot", "newborn blood spot screening", 0, 2, ["hrsa-newborn-screening", "state-newborn-screening"], "before discharge",
             details="the panel varies by state. use the link for your state's screening programme."),
        item("newborn-pulse-oximetry", "newborn pulse oximetry screening", 0, 2, ["hrsa-newborn-screening"], "before discharge",
             details="usually done before discharge. the hospital records the result."),
        item("newborn-hearing", "newborn hearing screening", 0, 30, ["hrsa-newborn-screening"], "by 1 month",
             details="a hearing screen is usually done before discharge or soon after."),
        item("developmental-9-months", "developmental screening at 9 months", 270, 300, ["aap-periodicity"], "9 months",
             details="a clinician check. the app stores the date and your note."),
        item("developmental-18-months", "developmental screening at 18 months", 540, 570, ["aap-periodicity"], "18 months",
             details="a clinician check. the app stores the date and your note."),
        item("autism-18-months", "autism screening at 18 months", 540, 570, ["aap-periodicity"], "18 months",
             details="a clinician check. the app stores the date and your note."),
        item("autism-24-months", "autism screening at 24 months", 720, 760, ["aap-periodicity"], "24 months",
             details="a clinician check. the app stores the date and your note."),
        item("developmental-30-months", "developmental screening at 30 months", 900, 940, ["aap-periodicity"], "30 months",
             details="a clinician check. the app stores the date and your note."),
    ]

    vitamin_d = [
        item("vitamin-d-under-12-months", "vitamin d under 12 months", 0, 365, ["cdc-vitamin-d"], "birth to 12 months",
             details="400 iu daily. cdc says exclusively formula-fed babies who drink 32 oz or more a day do not need a supplement. show the cdc source. the app does not calculate a dose."),
        item("vitamin-d-12-to-24-months", "vitamin d from 12 to 24 months", 365, 730, ["cdc-vitamin-d"], "12 to 24 months",
             details="600 iu daily. show the cdc source. the app does not calculate a dose."),
    ]

    growth = {
        "notice": {"en": "who 2006 from birth to 2 years and cdc 2000 from 2 to 18 years. the two charts are not joined. head size on the cdc chart is from 2 to 3 years only. bmi is charted only from 2 years."},
        "banner": USA_BANNER,
        "correctionWindowYears": 2,
        "links": [],
        "charts": charts([
            ("who2006-wfa", "weightForAge", "ageDays", 0, 730, None, None, "who-2006", WHO_2006_LINES),
            ("who2006-lfa", "lengthForAge", "ageDays", 0, 730, None, None, "who-2006", WHO_2006_LINES),
            ("who2006-hcfa", "headForAge", "ageDays", 0, 730, None, None, "who-2006", WHO_2006_LINES),
            ("who2006-wfl", "weightForLength", "lengthCm", 0, 730, 45.0, 110.0, "who-2006", WHO_2006_LINES),
            ("cdc2000-wfa", "weightForAge", "ageDays", 730, 6574, None, None, "cdc-2000", CDC_2000_LINES),
            ("cdc2000-hfa", "heightForAge", "ageDays", 730, 6574, None, None, "cdc-2000", CDC_2000_LINES),
            ("cdc2000-hcfa", "headForAge", "ageDays", 730, 1095, None, None, "cdc-2000", CDC_2000_LINES),
            ("cdc2000-bmifa", "bmiForAge", "ageDays", 730, 6574, None, None, "cdc-2000", CDC_2000_LINES),
        ]),
    }

    return {
        "schemaVersion": 1,
        "id": "usa",
        "name": USA_NAME,
        "version": "2026.12-seed",
        "effectiveFrom": REVIEW_DATE,
        "labels": {
            "nappy": loc(en="diaper", en_US="diaper", es="pañal", fr="couche", de="windel", pl="pielucha", ur="ڈائپر", ar="حفاض"),
            "centile": loc(en="percentile", en_US="percentile", es="percentil", fr="centile", de="perzentile", pl="centyl", ur="پرسنٹائل", ar="مئين"),
            "healthProfessional": loc(en="pediatrician", en_US="pediatrician", es="pediatra", fr="pédiatre", de="kinderarzt", pl="pediatra", ur="بچوں کا ڈاکٹر", ar="طبيب أطفال"),
            "recordBook": loc(en="record book", en_US="record book", es="libro de registro", fr="carnet de suivi", de="vorsorgeheft", pl="książeczka zdrowia", ur="ریکارڈ بک", ar="دفتر السجلات"),
        },
        "units": {"defaultSystem": "imperial"},
        "sources": sources,
        "reviews": reviews,
        "reviewCorrectionRules": [{"maxGestationWeeks": 36, "years": 2}],
        "immunisations": immunisations,
        "screening": screening,
        "milestones": milestone_groups("cdc-milestones"),
        "vitaminD": vitamin_d,
        "guides": [],
        "signposts": [],
        "growth": growth,
        "poo": {},
        "emergency": {
            "number": "911",
            "wording": {"en": "call 911 for an emergency.", "es": "llama al 911 en una emergencia.", "ar": "اتصل بالرقم 911 في الحالات الطارئة."},
            "link": "https://www.911.gov/",
        },
        "export": {
            "pageSize": "letter",
            "title": {"en": "parent-held summary", "es": "resumen para el personal clínico", "fr": "résumé pour le soignant", "de": "zusammenfassung für die behandlung", "pl": "podsumowanie dla lekarza", "ur": "طبی عملے کے لیے خلاصہ", "ar": "ملخص لمقدم الرعاية الصحية"},
            "disclaimer": DISCLAIMER,
        },
    }


def main() -> None:
    for pack in (build_uk(), build_usa()):
        folder = PACKS / pack["id"]
        folder.mkdir(parents=True, exist_ok=True)
        path = folder / "pack.json"
        path.write_text(json.dumps(pack, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
        print(path)


if __name__ == "__main__":
    main()
