# Amharic NT source provenance

- Source archive: https://ebible.org/Scriptures/amh_usfm.zip
- Rights statement: https://ebible.org/amh/copyright.htm
- Corpus scope: Amharic New Testament only.
- Printed edition: United Bible Societies, 1962 እ.አ.አ.
- Digital revision: 2003.
- Reviewed source archive SHA-256: `98a18377d4a3ba2d7ef082a9d31f3fc03d0480574e6053c44b948f31dd6dd77c`.
- Discovery evidence: GitHub Actions run [50117410471](https://github.com/akefadaka-git/kal-studio/actions/runs/50117410471), where the packaging job downloaded the archive and computed the digest from the downloaded bytes.
- CI pins that digest and rejects a downloaded archive whose SHA-256 differs. The generated corpus metadata carries the same digest, and the Android job checks it before building.

This is a repository-maintained integrity/reproducibility pin derived from the observed source archive. It is not a publisher-signed checksum and does not establish chain of custody before the first observed download. The importer independently checks the expected source archive digest, corpus scope, canonical book membership, verse references and exact required copyright notice. The Amharic New Testament is used on its non-commercial terms; the complete notice is retained in package metadata and displayed in the app. Commercial use is outside Kal Studio's scope.
