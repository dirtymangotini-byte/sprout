#!/usr/bin/env python3
"""One-off copy refresh: sentence case everywhere, add the new UI strings, refresh packs.

Runs from the repository root. It rewrites the eight strings.xml files and the two
region packs in place. Arabic and Urdu text is never case-folded: only Latin brand
names and language names are fixed there.
"""
from __future__ import annotations

import json
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path
from xml.sax.saxutils import escape

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "app" / "src" / "main" / "res"
PACKS = ROOT / "app" / "src" / "main" / "assets" / "packs"

LANGS = ["en", "en-US", "es", "fr", "de", "pl", "ur", "ar"]
LOCALE_DIRS = {
    "en": "values",
    "en-US": "values-en-rUS",
    "es": "values-es",
    "fr": "values-fr",
    "de": "values-de",
    "pl": "values-pl",
    "ur": "values-ur",
    "ar": "values-ar",
}

# New UI strings. English first, then each translation with matching placeholders.
NEW_STRINGS = {
    "restored": {
        "en": "Restored", "en-US": "Restored", "es": "Restaurado", "fr": "Restauré",
        "de": "Wiederhergestellt", "pl": "Przywrócono", "ur": "بحال کر دیا گیا", "ar": "تمت الاستعادة",
    },
    "settings_group_child": {
        "en": "Child and region", "en-US": "Child and region", "es": "Niño y región",
        "fr": "Enfant et région", "de": "Kind und Region", "pl": "Dziecko i region",
        "ur": "بچہ اور علاقہ", "ar": "الطفل والمنطقة",
    },
    "settings_group_app": {
        "en": "App", "en-US": "App", "es": "Aplicación", "fr": "Application", "de": "App",
        "pl": "Aplikacja", "ur": "ایپ", "ar": "التطبيق",
    },
    "settings_group_data": {
        "en": "Data and about", "en-US": "Data and about", "es": "Datos e información",
        "fr": "Données et à propos", "de": "Daten und Über", "pl": "Dane i informacje",
        "ur": "ڈیٹا اور تعارف", "ar": "البيانات وحول التطبيق",
    },
    "settings_updates_summary": {
        "en": "Check for updates and see what’s new", "en-US": "Check for updates and see what’s new",
        "es": "Buscar actualizaciones y ver novedades",
        "fr": "Rechercher les mises à jour et voir les nouveautés",
        "de": "Nach Updates suchen und Neuigkeiten ansehen",
        "pl": "Sprawdzaj aktualizacje i nowości",
        "ur": "اپ ڈیٹس دیکھیں اور نیا کیا ہے",
        "ar": "التحقق من التحديثات ورؤية الجديد",
    },
    "settings_data_summary": {
        "en": "Share, back up and import data", "en-US": "Share, back up and import data",
        "es": "Compartir, copiar e importar datos",
        "fr": "Partager, sauvegarder et importer des données",
        "de": "Daten teilen, sichern und importieren",
        "pl": "Udostępniaj, backupuj i importuj dane",
        "ur": "ڈیٹا شیئر، بیک اپ اور درآمد کریں",
        "ar": "مشاركة البيانات ونسخها الاحتياطي واستيرادها",
    },
    "settings_about_summary": {
        "en": "Privacy, sources and version", "en-US": "Privacy, sources and version",
        "es": "Privacidad, fuentes y versión", "fr": "Confidentialité, sources et version",
        "de": "Datenschutz, Quellen und Version", "pl": "Prywatność, źródła i wersja",
        "ur": "رازداری، ذرائع اور ورژن", "ar": "الخصوصية والمصادر والإصدار",
    },
    "today_quick_title": {
        "en": "Quick log", "en-US": "Quick log", "es": "Registro rápido", "fr": "Saisie rapide",
        "de": "Schnell erfassen", "pl": "Szybki wpis", "ur": "فوری اندراج", "ar": "تسجيل سريع",
    },
    "today_quick_growth": {
        "en": "Growth chart", "en-US": "Growth chart", "es": "Gráfica de crecimiento",
        "fr": "Courbe de croissance", "de": "Wachstumskurve", "pl": "Wykres wzrostu",
        "ur": "نمو کا چارٹ", "ar": "مخطط النمو",
    },
}

EN_REPLACEMENTS = [
    (r"\buk-who\b", "UK-WHO"),
    (r"\buk\b", "UK"),
    (r"\bwho\b(?=\s+(?:2006|2007|standard|charts?|chart\b|child))", "WHO"),
    (r"\bgithub\b", "GitHub"),
    (r"\bpdf\b", "PDF"),
    (r"\bcsv\b", "CSV"),
    (r"\bgp\b", "GP"),
    (r"\bnhs\b", "NHS"),
    (r"\bcdc\b", "CDC"),
    (r"\brcpch\b", "RCPCH"),
    (r"\(uk\)", "(UK)"),
    (r"\(us\)", "(US)"),
    (r"\benglish\b", "English"),
    (r"\bunited states\b", "United States"),
    (r"\bworld health organization\b", "World Health Organization"),
    (r"\bvitamin d\b", "vitamin D"),
    (r"\bvitamin k\b", "vitamin K"),
]

ES_REPLACEMENTS = [
    (r"\buk-who\b", "UK-WHO"),
    (r"\bwho\b", "WHO"),
    (r"\bgithub\b", "GitHub"),
    (r"\bpdf\b", "PDF"),
    (r"\bcsv\b", "CSV"),
    (r"\boms\b", "OMS"),
    (r"\bcdc\b", "CDC"),
    (r"\(uk\)", "(UK)"),
    (r"\benglish\b", "English"),
    (r"\breino unido\b", "Reino Unido"),
    (r"\bestados unidos\b", "Estados Unidos"),
]

FR_REPLACEMENTS = [
    (r"\buk-who\b", "UK-WHO"),
    (r"\bwho\b", "WHO"),
    (r"\bgithub\b", "GitHub"),
    (r"\bpdf\b", "PDF"),
    (r"\bcsv\b", "CSV"),
    (r"\boms\b", "OMS"),
    (r"\bcdc\b", "CDC"),
    (r"\benglish\b", "English"),
    (r"\broyaume-uni\b", "Royaume-Uni"),
    (r"\bétats-unis\b", "États-Unis"),
]

PL_REPLACEMENTS = [
    (r"\buk-who\b", "UK-WHO"),
    (r"\bwho\b", "WHO"),
    (r"\bgithub(ie|u|a)?\b", lambda m: "GitHub" + (m.group(1) or "")),
    (r"\bpdf\b", "PDF"),
    (r"\bcsv\b", "CSV"),
    (r"\bcdc\b", "CDC"),
    (r"\bwielka brytania\b", "Wielka Brytania"),
    (r"\bstany zjednoczone\b", "Stany Zjednoczone"),
]

DE_NOUNS = """
abo abschnitt abschnitte abschnitten absturzberichte akte allergen allergie allergieart buch
allergien allergienotiz alter alterschecklisten altersgruppen analyse anzeigeeinheiten app art
arzt aufzeichnungen beginn begleitung beispiel bereich betreuung betreuungsperson
betreuungspersonen build builds changelog datei dateien daten datenbank datenschutz datum dauer
details deutsch diagnose diagnosen diagramme diagrammhinweis dosen dosierungen durchführung
zeichen werbung termins
einheit einheiten einstellungen eintrag einträge eltern elternaufzeichnung elternnotiz
elternteil ende endzeit england entlassung entlassungsdatum ernährung erkrankungen fläschchen
fotos fragen gabe geburt geburtsdaten geburtsdatum geburtsort geräte geschlecht gesundheit
gewicht grenzen grund größe haken handy handys hausarzt hebamme heft id impfung impfungen import
inhalt jahre kind kinder kinderarzt kinderarztpraxis kinderdaten kindes klinik kliniker konto
kopfumfang kopie kurve kurvendaten lebensmittel länge mahlzeit mahlzeiten maß medikament
meilenstein meilensteine menge messtabelle messung messungen minuten monate nachname name namen
neugeborenenchecks neugeborenennotizen neugeborenenuntersuchung neuigkeiten notfallplan notiz
notizen ordner ort pack packs packabschnitt packeinträge packungsversion packupdate pakets
passphrase passphrasen perzentil perzentillinien praxis prüfdaten prüfdatum pulsoxymetrie punkt
punkte quelle quellen quellspalte reaktion region regionsbegriffe regionspaket regionspakets
regionsverlauf release repository schwangerschaftswoche schweregrad screening screenings seite
seiten sicherung sicherungsdatei sicherungspassphrase spalte spalten sprache staaten staatsheft
stapel status synchronisierung tabelle tabellenexport tage termin termine test uhrzeit
untersuchung untersuchungen update updates version vitamin vorname vornamen vorschau vorsorge
vorsorgeheft vorsorgejahren vorsorgeuntersuchungen wachstum wachstumsdiagramme wachstumskurven
wechsel windel windeln wochen wert werte zeitfenster zeitplan zahnstatus zusammenfassung ärztin
""".split()
DE_NOUN_RE = re.compile(r"\b(" + "|".join(sorted(DE_NOUNS, key=len, reverse=True)) + r")\b")

DE_REPLACEMENTS = [
    (r"\buk-who\b", "UK-WHO"),
    (r"\bwho\b", "WHO"),
    (r"\bgithub\b", "GitHub"),
    (r"\bpdf\b", "PDF"),
    (r"\bcsv\b", "CSV"),
    (r"\bcdc\b", "CDC"),
    (r"\bnhs\b", "NHS"),
    (r"\benglish\b", "English"),
    (r"vereinigtes königreich", "Vereinigtes Königreich"),
    (r"vereinigte staaten", "Vereinigte Staaten"),
    (r"WHO-standard", "WHO-Standard"),
    (r"WHO-kurve", "WHO-Kurve"),
    (r"an ihre hebamme oder ihren kinderarzt", "an Ihre Hebamme oder Ihren Kinderarzt"),
    (r"ihres kindes", "Ihres Kindes"),
    (r"ihren namen ein", "Ihren Namen ein"),
    (r"folgen ihrem regionspaket", "folgen Ihrem Regionspaket"),
    (r"fragen an ihre ärztin oder ihren arzt", "Fragen an Ihre Ärztin oder Ihren Arzt"),
    (r"damit sie und ihr kliniker", "damit Sie und Ihr Kliniker"),
    (r"geben sie dann ihre passphrase ein", "geben Sie dann Ihre Passphrase ein"),
    (r"datum und ihre notiz", "Datum und Ihre Notiz"),
    (r"datum des termins und ihre notizen", "Datum des Termins und Ihre Notizen"),
    (r"aus ihrem regionspaket", "Aus Ihrem Regionspaket"),
]

NO_CASE_REPLACEMENTS = [
    (r"\buk-who\b", "UK-WHO"),
    (r"\bwho\b", "WHO"),
    (r"\bgithub\b", "GitHub"),
    (r"\bpdf\b", "PDF"),
    (r"\bcsv\b", "CSV"),
    (r"\(uk\)", "(UK)"),
    (r"\(us\)", "(US)"),
    (r"\benglish\b", "English"),
    (r"\bespañol\b", "Español"),
    (r"\bfrançais\b", "Français"),
    (r"\bdeutsch\b", "Deutsch"),
    (r"\bpolski\b", "Polski"),
]

LANGUAGE_NAMES = {
    "language_en_gb": "English (UK)",
    "language_en_us": "English (US)",
    "language_es": "Español",
    "language_fr": "Français",
    "language_de": "Deutsch",
    "language_pl": "Polski",
}


def replace_all(text: str, rules) -> str:
    for pattern, replacement in rules:
        text = re.sub(pattern, replacement, text)
    return text


def cap_sentences(text: str) -> str:
    out = list(text)
    cap = True
    for i, ch in enumerate(out):
        if ch.isalpha():
            if cap:
                out[i] = ch.upper()
                cap = False
        elif ch in "?!…":
            cap = True
        elif ch == ".":
            if i + 1 >= len(out) or out[i + 1].isspace() or out[i + 1] == ".":
                cap = True
        elif ch in "¿¡":
            cap = True
        elif ch.isdigit() and cap:
            # Strings that start with a number or placeholder keep the next word lowercase.
            cap = False
        elif ch == "%" and cap:
            cap = False
        elif not ch.isspace() and ch not in "“‘\"'([–—-/:;,+":
            if cap:
                cap = False
    return "".join(out)


def german_caps(text: str) -> str:
    return DE_NOUN_RE.sub(lambda m: m.group(1)[0].upper() + m.group(1)[1:], text)


def transform_value(text: str, lang: str) -> str:
    if lang in ("en", "en-US"):
        return cap_sentences(replace_all(text, EN_REPLACEMENTS))
    if lang == "es":
        return cap_sentences(replace_all(text, ES_REPLACEMENTS))
    if lang == "fr":
        return cap_sentences(replace_all(text, FR_REPLACEMENTS))
    if lang == "pl":
        return cap_sentences(replace_all(text, PL_REPLACEMENTS))
    if lang == "de":
        text = text.replace("bewahren sie sie sicher auf", "bewahren sie XsieX sicher auf")
        text = text.replace("wenn sie sie brauchen könnten", "wenn sie XsieX brauchen könnten")
        text = text.replace("damit sie und ihr kliniker sie prüfen können", "damit sie und ihr kliniker XsieX prüfen können")
        text = replace_all(text, DE_REPLACEMENTS)
        text = re.sub(r"\bsie\b", "Sie", text)
        text = text.replace("XsieX", "sie")
        return cap_sentences(german_caps(text))
    return replace_all(text, NO_CASE_REPLACEMENTS)


STRING_LINE = re.compile(r'^(\s*)<string name="([^"]+)">(.*)</string>(\s*)$')


def refresh_strings(lang: str) -> None:
    path = RES / LOCALE_DIRS[lang] / "strings.xml"
    raw = path.read_text(encoding="utf-8")
    tree = ET.fromstring(raw)
    values = {e.get("name"): "".join(e.itertext()) for e in tree.findall("string")}
    lines = raw.splitlines()
    out_lines = []
    for line in lines:
        match = STRING_LINE.match(line)
        if not match:
            out_lines.append(line)
            continue
        indent, name, _old, trailing = match.groups()
        value = values[name]
        new_value = transform_value(value, lang)
        if name == "unit_ml" and value.strip().lower() == "ml":
            new_value = "ml"
        if name in LANGUAGE_NAMES:
            new_value = LANGUAGE_NAMES[name]
        out_lines.append(f'{indent}<string name="{name}">{escape(new_value)}</string>{trailing}')
    block = []
    for key, translations in NEW_STRINGS.items():
        if key in values:
            continue
        block.append(f'    <string name="{key}">{escape(translations[lang])}</string>')
    if block:
        insert_at = max(i for i, line in enumerate(out_lines) if line.strip() == "</resources>")
        out_lines[insert_at:insert_at] = [''] + block
    path.write_text("\n".join(out_lines) + "\n", encoding="utf-8")


def localized(node) -> bool:
    return (
        isinstance(node, dict)
        and bool(node)
        and set(node.keys()) <= set(LANGS)
        and all(isinstance(v, str) for v in node.values())
    )


def refresh_pack(path: Path) -> None:
    data = json.loads(path.read_text(encoding="utf-8"))

    def walk(node, key: str = ""):
        if localized(node):
            return {lang: transform_value(value, lang) for lang, value in node.items()}
        if isinstance(node, dict):
            return {k: walk(v, k) for k, v in node.items()}
        if isinstance(node, list):
            return [walk(v, key) for v in node]
        if isinstance(node, str) and key in ("publisher", "title"):
            return transform_value(node, "en")
        return node

    updated = walk(data)
    path.write_text(json.dumps(updated, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def main() -> int:
    for lang in LANGS:
        refresh_strings(lang)
    for pack_id in ("uk-eng", "usa"):
        refresh_pack(PACKS / pack_id / "pack.json")
    print("copy refresh complete")
    return 0


if __name__ == "__main__":
    sys.exit(main())
