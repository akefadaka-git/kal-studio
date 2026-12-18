# Kal Studio Product Requirements

## Product definition
Kal Studio (ቃል ስቱዲዮ) is a standalone Amharic-first Android application for Bible reading, Bible study, sermon preparation, sermon/audio recording and personal ministry organization.

## Audience and business model
- Audience: general Bible readers, pastors, preachers, evangelists, Bible teachers and theological students.
- Model: completely free and non-commercial, with voluntary donations accepted.
- No subscriptions, premium tiers, advertisements, paid features or paid Bible access.
- Donations are optional, are not a condition of use, and must not unlock content, features or privileges.
- All features are available to every user without payment.

## Initial workspaces
1. Home dashboard.
2. Bible library and reader.
3. Sermon Studio.
4. Recording Studio.
5. Personal Library.

## P0 requirements
- Amharic-first interface with English alternative.
- Dark and light themes.
- Bible navigation/search architecture with translation provenance and copyright attribution.
- Local sermon drafting and reliable autosave.
- Local audio recording and playback.
- Offline access to locally available content.
- Data export and deletion.
- Privacy-preserving permissions and storage.
- No advertising, billing SDK, subscription gate or premium entitlement.

## P1 requirements
- Parallel translations and cross-references.
- Study notes, bookmarks and highlights.
- Advanced sermon templates and version history.
- Audio timestamps and transcription.
- Theological research resources.
- AI assistance with explicit cloud consent and verifiable references.

## P2 requirements
- Reading and ministry calendars.
- Optional account and cross-device synchronization.
- Church/team collaboration.
- Optional voluntary donation information, with no feature or content gating.

## Localization
- Amharic is the default product language.
- English is supported as an alternative.
- Maale and other languages are future expansions.
- Use Unicode Ethiopic text, robust line-height and wrapping, and mixed-script tests.
- Amharic is left-to-right; do not incorrectly apply RTL layout to Amharic.

## AMH_1962 translation scope
- Canonical internal ID: `AMH_1962`.
- Display title: `መጽሐፍ ቅዱስ — አዲስ ኪዳን (1954 ዓ.ም.)`.
- Language: Amharic (`am`).
- Printed edition: United Bible Societies, 1962 እ.አ.አ.
- Digital revision: 2003.
- Source: https://ebible.org/amh/copyright.htm
- Source corpus available at that location is the New Testament, not the complete Ethiopian canon.
- The source page describes non-commercial use as permitted when the complete source copyright statement is included. Kal Studio must obtain written confirmation from the Bible Society of Ethiopia that its voluntary-donation model remains within those terms before release.
- Preserve the full notice in app attribution and package metadata.
- Do not use the text commercially without written permission from the Bible Society of Ethiopia.
- Voluntary donations do not grant users special access or benefits and must remain separate from Scripture access.

## Content integrity
Every Bible edition and reference resource must retain documented source, publisher, license, edition and attribution. AI output must distinguish quotations, interpretation and generated suggestions.

## Current implementation caveats
The foundation contains the Bible translation schema, JSON package importer and offline verse-search engine. The AMH_1962 NT corpus is generated in CI and embedded in the debug APK; all imported editions remain marked NOT_INDEPENDENTLY_VERIFIED until source integrity and distribution rights are independently confirmed. The Bible Society of Ethiopia must confirm in writing that the voluntary-donation model remains within the source's non-commercial terms before release. Sermon persistence and audio implementation require automated and physical-device verification before release.
