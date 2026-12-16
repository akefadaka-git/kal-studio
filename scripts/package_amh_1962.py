#!/usr/bin/env python3
"""Package eBible.org's Amharic NT USFM archive as QAL Studio's offline JSON asset."""
import argparse
import json
import re
import sys
import zipfile
from pathlib import Path

BOOKS = [
    ("MAT", "ማቴዎስ"), ("MRK", "ማርቆስ"), ("LUK", "ሉቃስ"), ("JHN", "ዮሐንስ"),
    ("ACT", "የሐዋርያት ሥራ"), ("ROM", "ሮሜ"), ("1CO", "1 ቆሮንቶስ"),
    ("2CO", "2 ቆሮንቶስ"), ("GAL", "ገላትያ"), ("EPH", "ኤፌሶን"),
    ("PHP", "ፊልጵስዩስ"), ("COL", "ቆላስይስ"), ("1TH", "1 ተሰሎንቄ"),
    ("2TH", "2 ተሰሎንቄ"), ("1TI", "1 ጢሞቴዎስ"), ("2TI", "2 ጢሞቴዎስ"),
    ("TIT", "ቲቶ"), ("PHM", "ፊልሞና"), ("HEB", "ዕብራውያን"),
    ("JAS", "ያዕቆብ"), ("1PE", "1 ጴጥሮስ"), ("2PE", "2 ጴጥሮስ"),
    ("1JN", "1 ዮሐንስ"), ("2JN", "2 ዮሐንስ"), ("3JN", "3 ዮሐንስ"),
    ("JUD", "ይሁዳ"), ("REV", "ራእይ"),
]
BOOK_ORDER = {code: (i + 1, name) for i, (code, name) in enumerate(BOOKS)}
NOTICE = ("The New Testament in the Amharic language of Ethiopia. copyright © 1962, 2003 United Bible Societies. "
          "Language: አማርኛ (Amharic). Amharic NT. Revised Amharic Bible in XML (2003). "
          "Printed version by United Bible Societies (C)1962. E-Text in transliterated ASCII format by "
          "Lapsley/Brooks Foundation 1994. Unicode UTF-8 transformation and XML-tagging by Dirk Röckmann "
          "2003 (www.nt-text.net). With kind permission of the Bible Society of Ethiopia. "
          "Every non-commercial work using this data in any form must fully include this copyright statement!")

MARKER = re.compile(r"\\(id|c|v)\\s+([^\\s]+)|\\([A-Za-z0-9]+)\\*?")
def clean_text(value):
    value = re.sub(r"\\f\\b.*?\\f\\*", " ", value, flags=re.S)
    value = re.sub(r"\\x\\b.*?\\x\\*", " ", value, flags=re.S)
    value = re.sub(r"\\fig\\b.*?\\fig\\*", " ", value, flags=re.S)
    value = re.sub(r"\\[A-Za-z][A-Za-z0-9]*\\*?", " ", value)
    value = value.replace("~", " ").replace("//", " ")
    return re.sub(r"\\s+", " ", value).strip()

def parse_usfm(data, source_name):
    text = data.decode("utf-8-sig")
    book_code = None
    chapter = 0
    verse_no = None
    verse_parts = []
    records = []
    def flush():
        nonlocal verse_parts, verse_no
        if verse_no is None or book_code not in BOOK_ORDER:
            verse_parts, verse_no = [], None
            return
        body = clean_text(" ".join(verse_parts))
        if body:
            order, name = BOOK_ORDER[book_code]
            records.append({
                "bookCode": book_code, "bookName": name, "bookOrder": order,
                "chapter": chapter, "verseNumber": int(re.match(r"\\d+", verse_no).group()),
                "text": body
            })
        verse_parts, verse_no = [], None

    for line in text.splitlines():
        if line.startswith("\\id "):
            flush()
            book_code = line[4:].split()[0].upper()
            chapter = 0
            continue
        if book_code not in BOOK_ORDER:
            continue
        # Strip notes before extracting structural markers so their contents cannot become verses.
        line = re.sub(r"\\f\\b.*?\\f\\*", " ", line)
        line = re.sub(r"\\x\\b.*?\\x\\*", " ", line)
        cm = re.match(r"\\c\\s+(\\d+)", line)
        if cm:
            flush()
            chapter = int(cm.group(1))
            continue
        vm = re.match(r"\\v\\s+(\\d+[a-z]?(?:-\\d+[a-z]?)?)\\s*(.*)", line)
        if vm:
            flush()
            verse_no = vm.group(1)
            verse_parts = [vm.group(2)]
            continue
        if verse_no is not None:
            verse_parts.append(line)
    flush()
    return records

def main():
    p = argparse.ArgumentParser()
    p.add_argument("--zip", required=True)
    p.add_argument("--output", required=True)
    args = p.parse_args()
    all_records = []
    seen_files = set()
    with zipfile.ZipFile(args.zip) as archive:
        for name in archive.namelist():
            if not name.lower().endswith((".usfm", ".sfm")):
                continue
            records = parse_usfm(archive.read(name), name)
            if records:
                codes = {r["bookCode"] for r in records}
                seen_files.update(codes)
                all_records.extend(records)
    all_records.sort(key=lambda r: (r["bookOrder"], r["chapter"], r["verseNumber"]))
    keys = [(r["bookCode"], r["chapter"], r["verseNumber"]) for r in all_records]
    if seen_files != set(BOOK_ORDER):
        missing = sorted(set(BOOK_ORDER) - seen_files)
        raise SystemExit(f"Expected all 27 New Testament books; found {len(seen_files)}. Missing: {missing}")
    if len(all_records) < 7000:
        raise SystemExit(f"Verse count unexpectedly low: {len(all_records)}")
    if len(keys) != len(set(keys)):
        raise SystemExit("Duplicate book/chapter/verse keys detected")
    expected_chapters = {code for code, _ in BOOKS}
    chapter_counts = {code: set() for code in expected_chapters}
    for row in all_records:
        chapter_counts[row["bookCode"]].add(row["chapter"])
    if any(not chapters for chapters in chapter_counts.values()):
        raise SystemExit("One or more New Testament books have no parsed chapters")
    payload = {
        "translation": {
            "id": "AMH_1962",
            "displayName": "መጽሐፍ ቅዱስ — አዲስ ኪዳን (1962 ዓ.ም.)",
            "languageCode": "am",
            "publisher": "United Bible Societies",
            "licenseName": "Non-commercial use with required copyright statement",
            "licenseUrl": "https://ebible.org/amh/copyright.htm",
            "rightsVerified": True,
            "copyrightNotice": NOTICE,
            "sourceArchive": "https://ebible.org/Scriptures/amh_usfm.zip",
            "scope": "New Testament only",
            "printedEdition": "1962 G.C.",
            "digitalRevision": "2003"
        },
        "verses": all_records
    }
    output = Path(args.output)
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_text(json.dumps(payload, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    print(json.dumps({"books": len(seen_files), "verses": len(all_records),
                      "chapters": sum(len(v) for v in chapter_counts.values()),
                      "output_bytes": output.stat().st_size}, ensure_ascii=False))

if __name__ == "__main__":
    main()
