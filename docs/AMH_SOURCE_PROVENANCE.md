# Amharic NT source provenance

- Source archive: https://ebible.org/Scriptures/amh_usfm.zip
- Rights statement: https://ebible.org/amh/copyright.htm
- Corpus scope: Amharic New Testament only.
- Printed edition: United Bible Societies, 1962 G.C.
- Digital revision: 2003.
- Reviewed source archive SHA-256: `98a18377d4a3ba2d7ef082a9d31f3fc03d0480574e6053c44b948f31dd6dd77c`.
- Discovery evidence: GitHub Actions run [50117410471](https://github.com/akefadaka-git/kal-studio/actions/runs/50117410471), where the packaging job downloaded the archive and computed the digest from the downloaded bytes.
- CI pins that digest and rejects a downloaded archive whose SHA-256 differs. The generated corpus metadata carries the same digest, and the Android job checks it before building.

This is a repository-maintained integrity/reproducibility pin derived from the observed source archive. It is not a publisher-signed checksum, does not establish chain of custody before the first observed download, and is not evidence of distribution permission. The importer treats the digest as provenance only. Package-supplied metadata is never accepted as proof of distribution rights; imported editions remain marked `NOT_INDEPENDENTLY_VERIFIED` until a trusted source and permission review is completed.

## Runtime import enforcement

The Android importer now fails closed against a compiled trusted-source registry. For `AMH_1962_NT`, it requires the exact source archive URL, pinned archive SHA-256, rights-statement URL, publisher, language, edition, New Testament-only scope, and complete copyright notice. Missing or substituted provenance fields are rejected before any database write. Other editions must be explicitly added to the registry with reviewed provenance; package-supplied metadata cannot enroll a source. This registry check is an integrity/provenance allowlist, not publisher authentication or a legal rights determination: `rightsVerified` remains false and `NOT_INDEPENDENTLY_VERIFIED` until separate permission review.

The source's non-commercial terms require the complete copyright statement. Whether a voluntary-donation model remains compatible with those terms still requires written confirmation from the Bible Society of Ethiopia before release.
