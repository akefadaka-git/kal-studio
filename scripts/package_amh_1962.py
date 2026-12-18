#!/usr/bin/env python3
"""Validate the standard Protestant canon and package the Amharic NT subset."""
import argparse, hashlib, json, re, zipfile
from collections import Counter
from pathlib import Path

STRUCTURAL = re.compile(r"\\id\s+([^\\\s]+)|\\c\s+(\d+)(?=\s|\\|$)|\\v\s+(\d+[a-z]?(?:-\d+[a-z]?)?)(?=\s|\\|$)", re.I)
VERSE_LABEL = re.compile(r"^(\d+)[a-z]?(?:-(\d+)[a-z]?)?$", re.I)

def load_manifest(path):
    data = json.loads(Path(path).read_text(encoding="utf-8"))
    books = data.get("books", [])
    if data.get("canonId") != "PROTESTANT_66" or len(books) != 66:
        raise SystemExit("Canon manifest must declare PROTESTANT_66 with exactly 66 books")
    if sum(b["testament"] == "OT" for b in books) != 39 or sum(b["testament"] == "NT" for b in books) != 27:
        raise SystemExit("Canon manifest must contain 39 OT and 27 NT books")
    if [b["order"] for b in books] != list(range(1, 67)) or len({b["code"] for b in books}) != 66:
        raise SystemExit("Canon order or book codes are invalid")
    return data

def clean(value):
    value = re.sub(r"\\f\b.*?\\f\*", " ", value, flags=re.S)
    value = re.sub(r"\\x\b.*?\\x\*", " ", value, flags=re.S)
    value = re.sub(r"\\fig\b.*?\\fig\*", " ", value, flags=re.S)
    value = re.sub(r"\\[A-Za-z][A-Za-z0-9]*\*?", " ", value)
    return re.sub(r"\s+", " ", value.replace("~", " ").replace("//", " ")).strip()

def verse_bounds(label):
    match = VERSE_LABEL.fullmatch(label)
    if not match:
        raise ValueError(f"Unsupported USFM verse label: {label}")
    start, end = match.groups()
    first, last = int(start), int(end) if end else int(start)
    if last < first:
        raise ValueError(f"Descending USFM verse range: {label}")
    return first, last

def parse_usfm(raw, names, orders):
    """Parse structural USFM markers anywhere; retain bridges without duplicating text."""
    text = raw.decode("utf-8-sig")
    markers = list(STRUCTURAL.finditer(text))
    code, chapter, verse, text_start = None, 0, None, None
    rows = []

    def flush(end):
        nonlocal verse, text_start
        if verse is not None and code in names:
            body = clean(text[text_start:end])
            if body:
                first, last = verse_bounds(verse)
                row = {"bookCode": code, "bookName": names[code], "bookOrder": orders[code],
                       "chapter": chapter, "verseNumber": first, "text": body}
                if last != first:
                    row["verseEndNumber"] = last
                rows.append(row)
        verse, text_start = None, None

    for marker in markers:
        token = marker.group(0)
        if token.startswith("\\id"):
            flush(marker.start())
            code, chapter = marker.group(1).upper(), 0
        elif token.startswith("\\c"):
            flush(marker.start())
            chapter = int(marker.group(2))
        else:
            flush(marker.start())
            verse, text_start = marker.group(3), marker.end()
    flush(len(text))
    return rows

def reconcile_source_rows(rows, names):
    """Validate every parsed source marker; ranges remain one non-overlapping reference."""
    if not rows:
        raise SystemExit("Amharic NT source produced no verse records")
    seen, chapters = set(), {}
    for row in rows:
        code, chapter = row["bookCode"], row["chapter"]
        start, end = row["verseNumber"], row.get("verseEndNumber", row["verseNumber"])
        if code not in names or chapter < 1 or start < 1 or end < start or not row["text"].strip():
            raise SystemExit(f"Invalid or non-NT source reference: {code} {chapter}:{start}-{end}")
        key = (code, chapter, start)
        if key in seen:
            raise SystemExit(f"Duplicate source reference: {code} {chapter}:{start}")
        seen.add(key)
        chapters.setdefault((code, chapter), []).append((start, end))
    for (code, chapter), ranges in chapters.items():
        previous_end = 0
        for start, end in sorted(ranges):
            if start <= previous_end:
                raise SystemExit(f"Overlapping source verse ranges: {code} {chapter}:{start}-{end}")
            previous_end = end
    return len(seen)


def scan_source_references(raw, names):
    """Independent structural-marker inventory used to reconcile packaged references."""
    text = raw.decode("utf-8-sig")
    code, chapter = None, 0
    references = []
    for match in re.finditer(r"\\(id|c|v)\s+([^\\\s]+)", text, re.I):
        marker, value = match.group(1).lower(), match.group(2)
        if marker == "id":
            code, chapter = value.upper(), 0
        elif marker == "c" and code in names:
            chapter = int(value)
        elif marker == "v" and code in names:
            start, end = verse_bounds(value)
            references.append((code, chapter, start, end))
    return references

def package_rows_from_archive(archive, names, orders):
    rows, found, source_references = [], set(), []
    with zipfile.ZipFile(archive) as source:
        for filename in sorted(source.namelist()):
            if filename.lower().endswith((".usfm", ".sfm")):
                raw = source.read(filename)
                parsed = parse_usfm(raw, names, orders)
                rows.extend(parsed)
                source_references.extend(scan_source_references(raw, names))
                found.update(row["bookCode"] for row in parsed)
    missing = set(names) - found
    if missing:
        raise SystemExit(f"Amharic NT source incomplete: {len(found)}/27 books; missing {sorted(missing)}")
    reconcile_source_rows(rows, names)
    packaged_references = [(row["bookCode"], row["chapter"], row["verseNumber"], row.get("verseEndNumber", row["verseNumber"])) for row in rows]
    if Counter(source_references) != Counter(packaged_references):
        missing = Counter(source_references) - Counter(packaged_references)
        extra = Counter(packaged_references) - Counter(source_references)
        raise SystemExit(f"Source/package reference mismatch; missing={list(missing.items())[:10]}, extra={list(extra.items())[:10]}")
    rows.sort(key=lambda row: (row["bookOrder"], row["chapter"], row["verseNumber"]))
    return rows, found

DISPLAY_NAME = "አዲስ ኪዳን — 1954 ዓ.ም."
PRINTED_EDITION = "1962 እ.አ.አ."
RIGHTS_VERIFIED = True
RIGHTS_STATUS = "PUBLISHED_NON_COMMERCIAL_PERMISSION"

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--manifest", default="docs/bible-canon-66.json")
    parser.add_argument("--zip", required=True)
    parser.add_argument("--output", required=True)
    args = parser.parse_args()
    canon = load_manifest(args.manifest)
    nt = [book for book in canon["books"] if book["testament"] == "NT"]
    names = {book["code"]: book["name"] for book in nt}
    orders = {book["code"]: book["order"] for book in nt}
    rows, found = package_rows_from_archive(args.zip, names, orders)
    for row in rows:
        row["testament"] = "NT"
    digest = hashlib.sha256(Path(args.zip).read_bytes()).hexdigest()
    payload = {
      "canon": {"id": canon["canonId"], "totalBooks": 66, "oldTestamentBooks": 39, "newTestamentBooks": 27},
      "translation": {
        "id": "AMH_1962_NT", "displayName": DISPLAY_NAME, "languageCode": "am",
        "publisher": "United Bible Societies", "licenseName": "Non-commercial use with required copyright statement",
        "licenseUrl": "https://ebible.org/amh/copyright.htm", "rightsVerified": RIGHTS_VERIFIED,
        "rightsStatus": RIGHTS_STATUS, "scope": "New Testament only", "canonicalBookCount": 66,
        "copyrightNotice": "The New Testament in the Amharic language of Ethiopia. copyright © 1962, 2003 United Bible Societies. Language: አማርኛ (Amharic). Amharic NT. Revised Amharic Bible in XML (2003). Printed version by United Bible Societies (C)1962. E-Text in transliterated ASCII format by Lapsley/Brooks Foundation 1994. Unicode UTF-8 transformation and XML-tagging by Dirk Röckmann 2003 (www.nt-text.net). With kind permission of the Bible Society of Ethiopia. Every non-commercial work using this data in any form must fully include this copyright statement!",
        "sourceArchive": "https://ebible.org/Scriptures/amh_usfm.zip", "sourceArchiveSha256": digest,
        "printedEdition": PRINTED_EDITION, "digitalRevision": "2003"
      },
      "verses": rows
    }
    output = Path(args.output)
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_text(json.dumps(payload, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    print(json.dumps({"canonBooks": 66, "oldTestamentBooks": 39, "newTestamentBooks": 27,
      "packagedBooks": len(found), "sourceVerseMarkers": len(rows),
      "verseBridgeMarkers": sum("verseEndNumber" in row for row in rows), "scope": "NT only",
      "sourceArchiveSha256": digest}))

if __name__ == "__main__":
    main()
