#!/usr/bin/env python3
"""Build QAL's complete 66-book Amharic corpus from magna25/amharic-bible-json."""
import argparse, hashlib, json
from pathlib import Path

SOURCE_REPO = "https://github.com/magna25/amharic-bible-json"
SOURCE_COMMIT = "e873238679d26668280f8ddf2d62046f8bbb79c4"
README_URL = SOURCE_REPO + "/blob/" + SOURCE_COMMIT + "/README.md"
LICENSE_NOTE = ("The source repository README states: 'You are free to use this data for any project.' "
                "The repository MIT license covers its software; it is not represented here as a separate "
                "Bible-text license. QAL Studio is free and non-commercial.")
def main():
    ap=argparse.ArgumentParser()
    ap.add_argument("--source-dir", required=True, type=Path)
    ap.add_argument("--manifest", required=True, type=Path)
    ap.add_argument("--output", required=True, type=Path)
    ap.add_argument("--archive-sha256", required=True)
    a=ap.parse_args()
    manifest=json.loads(a.manifest.read_text(encoding="utf-8"))
    books=manifest["books"]
    files=sorted((a.source_dir/"individual_books").glob("*.json"))
    if len(books)!=66 or len(files)!=66:
        raise SystemExit(f"Expected 66 canonical books and 66 source files; got {len(books)} and {len(files)}")
    verses=[]
    for book, path in zip(books, files):
        if int(path.name.split("_",1)[0]) != book["order"]:
            raise SystemExit(f"Book order mismatch: {path.name} vs {book['order']}")
        raw=json.loads(path.read_text(encoding="utf-8"))
        if not raw.get("chapters"):
            raise SystemExit(f"No chapters in {path.name}")
        chapter_numbers = []
        book_verse_count = 0
        for chapter_index, chapter in enumerate(raw["chapters"], start=1):
            raw_chapter = str(chapter.get("chapter", "")).strip()
            try:
                ch = int(raw_chapter)
            except ValueError:
                # The upstream Matthew JSON has one malformed chapter label ("ማን")
                # at position 5; preserve canonical sequence position and log it.
                ch = chapter_index
                print(f"WARNING: {path.name} chapter label {raw_chapter!r} normalized to sequence {ch}")
            if ch != chapter_index:
                raise SystemExit(f"Non-contiguous chapter numbering in {path.name}: expected {chapter_index}, got {ch}")
            chapter_numbers.append(ch)
            items=chapter["verses"]
            if not items:
                raise SystemExit(f"Empty chapter {book['code']} {ch}")
            i=0
            while i<len(items):
                value=(items[i] or "").strip()
                if value == "-":
                    value = ""
                if not value:
                    next_text = next((j for j in range(i + 1, len(items)) if (items[j] or "").strip() and (items[j] or "").strip() != "-"), None)
                    if next_text is not None:
                        verses.append({"bookCode":book["code"],"bookName":book["name"],"bookOrder":book["order"],
                            "testament":book["testament"],"chapter":ch,"verseNumber":i+1,"verseEndNumber":next_text+1,
                            "text":items[next_text].strip()})
                        book_verse_count += 1
                        i = next_text + 1
                        continue
                    if not verses or verses[-1]["bookCode"] != book["code"] or verses[-1]["chapter"] != ch:
                        raise SystemExit(f"Unresolvable leading/trailing merged verse at {book['code']} {ch}:{i+1}")
                    verses[-1]["verseEndNumber"] = i + 1
                    i += 1
                    continue
                verses.append({"bookCode":book["code"],"bookName":book["name"],"bookOrder":book["order"],
                    "testament":book["testament"],"chapter":ch,"verseNumber":i+1,"verseEndNumber":None,"text":value})
                i+=1
                book_verse_count += 1
        print(f"VALIDATED {book['order']:02d}/66 {book['code']}: {len(chapter_numbers)} chapters, {book_verse_count} stored verse records")
    seen={(v["bookCode"],v["chapter"],v["verseNumber"]) for v in verses}
    if len(seen)!=len(verses) or len(verses)<30000:
        raise SystemExit(f"Corpus integrity check failed: {len(verses)} verse records")
    if {v["bookCode"] for v in verses}!={b["code"] for b in books}:
        raise SystemExit("Corpus does not cover all 66 canonical books")
    if sum(b["testament"]=="OT" for b in books)!=39 or sum(b["testament"]=="NT" for b in books)!=27:
        raise SystemExit("Canonical manifest must contain exactly 39 OT and 27 NT books")
    root={"canon":{"id":"PROTESTANT_66","totalBooks":66},"translation":{
        "id":"AMH_FULL_MAGNA","displayName":"አማርኛ መጽሐፍ ቅዱስ (ሙሉ 66 መጻሕፍት)",
        "languageCode":"am","publisher":"WordProject / community compilation (magna25)",
        "licenseName":"Author-stated free use for any project (see source README)",
        "licenseUrl":README_URL,"sourceArchive":SOURCE_REPO+"/archive/"+SOURCE_COMMIT+".zip",
        "sourceArchiveSha256":a.archive_sha256,"printedEdition":"","digitalRevision":"Source snapshot "+SOURCE_COMMIT,
        "scope":"Complete Bible — 66 books","copyrightNotice":LICENSE_NOTE},"verses":verses}
    a.output.parent.mkdir(parents=True,exist_ok=True)
    a.output.write_text(json.dumps(root,ensure_ascii=False,separators=(",",":")),encoding="utf-8")
    print(f"PASS: {len(books)} books, {sum(b['testament']=='OT' for b in books)} OT, "
          f"{sum(b['testament']=='NT' for b in books)} NT, {len(verses)} verse records")
if __name__=="__main__": main()
