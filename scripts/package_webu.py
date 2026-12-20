#!/usr/bin/env python3
"""Package the pinned public-domain WEBU JSON corpus for QAL Studio."""
import argparse
import hashlib
import json
from pathlib import Path

SOURCE_COMMIT = "44ce9156b77649adf11c0bbcee89c1d80e2c1f1c"
SOURCE_URL = f"https://raw.githubusercontent.com/ringletech/webu-open-bible/{SOURCE_COMMIT}/json/complete-bible.json"
LICENSE_URL = "https://ebible.org/find/details.php?id=engwebu"


def build_package(source_rows, manifest, source_sha256):
    books = manifest["books"]
    if len(books) != 66 or [b["order"] for b in books] != list(range(1, 67)):
        raise ValueError("The manifest must contain all 66 Protestant-canon books in order.")
    by_name = {b["name"]: b for b in books}
    verses = []
    seen = set()
    for row in source_rows:
        name = row.get("book")
        book = by_name.get(name)
        if book is None:
            raise ValueError(f"Unknown source book: {name!r}")
        chapter = int(row["chapter"])
        verse_number = int(row["verse"])
        text = str(row.get("text", "")).strip()
        if chapter < 1 or verse_number < 1 or not text:
            raise ValueError(f"Invalid verse record: {name} {chapter}:{verse_number}")
        key = (book["code"], chapter, verse_number)
        if key in seen:
            raise ValueError(f"Duplicate verse: {key}")
        seen.add(key)
        verses.append({
            "bookCode": book["code"],
            "bookName": book["name"],
            "bookOrder": book["order"],
            "testament": book["testament"],
            "chapter": chapter,
            "verseNumber": verse_number,
            "verseEndNumber": None,
            "text": text,
        })
    if len(verses) != 31098:
        raise ValueError(f"Expected 31,098 source verses, found {len(verses)}.")
    if {v["bookCode"] for v in verses} != {b["code"] for b in books}:
        raise ValueError("The source does not cover all 66 canonical books.")
    if len({(v["bookCode"], v["chapter"]) for v in verses}) != 1189:
        raise ValueError("The source does not contain all 1,189 canonical chapters.")
    verses.sort(key=lambda v: (v["bookOrder"], v["chapter"], v["verseNumber"]))
    return {
        "canon": {"id": "PROTESTANT_66", "totalBooks": 66},
        "translation": {
            "id": "ENG_WEBU_66",
            "displayName": "World English Bible Updated (English)",
            "languageCode": "en",
            "publisher": "eBible.org",
            "licenseName": "Public Domain (WEBU text); dataset CC0-1.0",
            "licenseUrl": LICENSE_URL,
            "sourceArchive": SOURCE_URL,
            "sourceArchiveSha256": source_sha256,
            "printedEdition": "",
            "digitalRevision": "WEBU 2025-10-28; source dataset pinned 2025-11-29",
            "scope": "Complete Bible — 66 books",
            "copyrightNotice": "World English Bible Updated (WEBU) text is public domain. Dataset repository is distributed under CC0-1.0. Source: eBible.org; dataset: ringletech/webu-open-bible.",
        },
        "verses": verses,
    }


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--manifest", required=True, type=Path)
    parser.add_argument("--source-json", required=True, type=Path)
    parser.add_argument("--source-sha256", required=True)
    parser.add_argument("--output", required=True, type=Path)
    args = parser.parse_args()
    digest = hashlib.sha256(args.source_json.read_bytes()).hexdigest()
    if digest.lower() != args.source_sha256.lower():
        raise SystemExit("The supplied source SHA-256 does not match the downloaded WEBU JSON.")
    manifest = json.loads(args.manifest.read_text(encoding="utf-8"))
    rows = json.loads(args.source_json.read_text(encoding="utf-8"))
    package = build_package(rows, manifest, digest)
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(package, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    print(f"PASS: packaged {len(package['verses'])} verses across 66 books and 1,189 chapters.")
    print(f"Source SHA-256: {digest}")


if __name__ == "__main__":
    main()
