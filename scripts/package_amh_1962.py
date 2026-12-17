#!/usr/bin/env python3
"""Validate the standard 66-book Protestant canon and package the licensed Amharic NT subset."""
import argparse, hashlib, json, re, sys, zipfile
from pathlib import Path

def load_manifest(path):
    data=json.loads(Path(path).read_text(encoding="utf-8"))
    books=data.get("books",[])
    if data.get("canonId")!="PROTESTANT_66" or len(books)!=66:
        raise SystemExit("Canon manifest must declare PROTESTANT_66 with exactly 66 books")
    if sum(b["testament"]=="OT" for b in books)!=39 or sum(b["testament"]=="NT" for b in books)!=27:
        raise SystemExit("Canon manifest must contain 39 OT and 27 NT books")
    if [b["order"] for b in books]!=list(range(1,67)):
        raise SystemExit("Canon order must be contiguous from 1 through 66")
    if len({b["code"] for b in books})!=66:
        raise SystemExit("Duplicate book codes in canon manifest")
    return data

def clean(value):
    value=re.sub(r"\\f\b.*?\\f\*", " ", value, flags=re.S)
    value=re.sub(r"\\x\b.*?\\x\*", " ", value, flags=re.S)
    value=re.sub(r"\\fig\b.*?\\fig\*", " ", value, flags=re.S)
    value=re.sub(r"\\[A-Za-z][A-Za-z0-9]*\*?", " ", value)
    return re.sub(r"\s+"," ",value.replace("~"," ").replace("//"," ")).strip()

def parse_usfm(raw, names, orders):
    text=raw.decode("utf-8-sig")
    code=None; chapter=0; verse=None; parts=[]; out=[]
    def flush():
        nonlocal verse,parts
        if verse is not None and code in names:
            body=clean(" ".join(parts))
            if body:
                m=re.match(r"\d+",verse)
                if m: out.append({"bookCode":code,"bookName":names[code],"bookOrder":orders[code],"chapter":chapter,"verseNumber":int(m.group()),"text":body})
        verse=None; parts=[]
    for line in text.splitlines():
        if line.startswith("\\id "):
            flush(); code=line[4:].split()[0].upper(); chapter=0; continue
        if code not in names: continue
        line=re.sub(r"\\f\b.*?\\f\*", " ", line)
        line=re.sub(r"\\x\b.*?\\x\*", " ", line)
        cm=re.match(r"\\c\s+(\d+)",line)
        if cm: flush(); chapter=int(cm.group(1)); continue
        vm=re.match(r"\\v\s+(\d+[a-z]?(?:-\d+[a-z]?)?)\s*(.*)",line)
        if vm: flush(); verse=vm.group(1); parts=[vm.group(2)]; continue
        if verse is not None: parts.append(line)
    flush()
    return out

def main():
    p=argparse.ArgumentParser()
    p.add_argument("--manifest",default="docs/bible-canon-66.json")
    p.add_argument("--zip",required=True)
    p.add_argument("--output",required=True)
    args=p.parse_args()
    canon=load_manifest(args.manifest)
    nt=[b for b in canon["books"] if b["testament"]=="NT"]
    names={b["code"]:b["name"] for b in nt}; orders={b["code"]:b["order"] for b in nt}
    rows=[]; seen=set()
    with zipfile.ZipFile(args.zip) as z:
        for filename in z.namelist():
            if filename.lower().endswith((".usfm",".sfm")):
                parsed=parse_usfm(z.read(filename),names,orders)
                rows.extend(parsed); seen.update(r["bookCode"] for r in parsed)
    missing=set(names)-seen
    if missing: raise SystemExit(f"Amharic NT source incomplete: {len(seen)}/27 books; missing {sorted(missing)}")
    for row in rows:
        row["testament"] = "NT"
    rows.sort(key=lambda r:(r["bookOrder"],r["chapter"],r["verseNumber"]))
    keys=[(r["bookCode"],r["chapter"],r["verseNumber"]) for r in rows]
    if not rows or len(keys)!=len(set(keys)): raise SystemExit("Empty or duplicate verse records")
    archive_sha256 = hashlib.sha256(Path(args.zip).read_bytes()).hexdigest()
    payload={"canon":{"id":canon["canonId"],"totalBooks":66,"oldTestamentBooks":39,"newTestamentBooks":27},
      "translation":{"id":"AMH_1962_NT","displayName":"አዲስ ኪዳን — 1962 ዓ.ም.","languageCode":"am","publisher":"United Bible Societies",
      "licenseName":"Non-commercial use with required copyright statement","licenseUrl":"https://ebible.org/amh/copyright.htm",
      "rightsVerified":False,"rightsStatus":"NOT_INDEPENDENTLY_VERIFIED","scope":"New Testament only","canonicalBookCount":66,
      "copyrightNotice":"The New Testament in the Amharic language of Ethiopia. copyright © 1962, 2003 United Bible Societies. Language: አማርኛ (Amharic). Amharic NT. Revised Amharic Bible in XML (2003). Printed version by United Bible Societies (C)1962. E-Text in transliterated ASCII format by Lapsley/Brooks Foundation 1994. Unicode UTF-8 transformation and XML-tagging by Dirk Röckmann 2003 (www.nt-text.net). With kind permission of the Bible Society of Ethiopia. Every non-commercial work using this data in any form must fully include this copyright statement!",
      "sourceArchive":"https://ebible.org/Scriptures/amh_usfm.zip","sourceArchiveSha256":archive_sha256,"printedEdition":"1962 G.C.","digitalRevision":"2003"},
      "verses":rows}
    out=Path(args.output); out.parent.mkdir(parents=True,exist_ok=True)
    out.write_text(json.dumps(payload,ensure_ascii=False,separators=(",",":")),encoding="utf-8")
    print(json.dumps({"canonBooks":66,"oldTestamentBooks":39,"newTestamentBooks":27,"packagedBooks":len(seen),"verses":len(rows),"scope":"NT only","sourceArchiveSha256":archive_sha256}))
if __name__=="__main__": main()
