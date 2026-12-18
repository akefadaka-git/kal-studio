# Kal Studio — ቃል ስቱዲዮ

Amharic-first intelligent Android Bible study and sermon preparation platform.

**Product:** Bible · Study · Sermon · Recording · Ministry  
**Audience:** Everyone  
**Business model:** Completely free; voluntary donations accepted  
**Primary language:** Amharic  
**Secondary language:** English  
**Android application ID:** `com.qalstudio.app`

## Product commitments

- Every app feature and Bible-reading capability is free.
- No subscriptions, premium tiers, advertisements, or paid access.
- Donations are voluntary, never required, and never unlock features or content.
- Core reading, study, sermon preparation, recording and local library features are designed to work offline.
- Amharic is the default language; English is also supported.
- Dark and light themes are supported.

## Current implementation

The repository contains the first Android foundation increment:
- Kotlin and Jetpack Compose application shell.
- Amharic-first dashboard and English interface toggle.
- Dark/light theme toggle.
- Five workspaces: Home, Bible, Sermon, Recording and Library.
- Room/SQLite local storage for sermon drafts, recordings and Bible translation data.
- Bible package import and offline verse search infrastructure.
- Local audio recording and playback implementation requiring physical-device verification.
- Personal Library backup/export and restore for all Room v4 data and private audio, using a password-encrypted, checksummed backup archive and Android's document picker.

## Amharic New Testament — 1954 ዓ.ም. display label

The eBible.org entry identifies `AMH` as the Amharic New Testament, based on the United Bible Societies 1962 እ.አ.አ. printed edition and a 2003 digital revision. It permits non-commercial use provided the complete copyright statement is included. The in-app Amharic display label is `አዲስ ኪዳን — 1954 ዓ.ም.`. The publisher's source edition remains attributed as 1962 እ.አ.አ. in provenance and copyright records. The source is the New Testament only; it is not the complete Ethiopian Bible canon.

Source and required notice: https://ebible.org/amh/copyright.htm

Required attribution:

> The New Testament in the Amharic language of Ethiopia. copyright © 1962, 2003 United Bible Societies. Language: አማርኛ (Amharic). Amharic NT. Revised Amharic Bible in XML (2003). Printed version by United Bible Societies (C)1962. E-Text in transliterated ASCII format by Lapsley/Brooks Foundation 1994. Unicode UTF-8 transformation and XML-tagging by Dirk Röckmann 2003 (www.nt-text.net). With kind permission of the Bible Society of Ethiopia. Every non-commercial work using this data in any form must fully include this copyright statement!

Kal Studio is completely free. Donations are voluntary and never provide access to features or content. The Amharic New Testament is distributed on the source's non-commercial terms with the complete required copyright statement reproduced above. Commercial use is outside this product's scope.

## Architecture

The application follows an offline-first, modular Clean Architecture direction. The initial repository starts with a single app module to keep the first build verifiable. Planned layers:
- Presentation: Jetpack Compose, state holders and ViewModels.
- Domain: use cases and product rules.
- Data: repositories, Room/SQLite, full-text search and private media storage.
- Platform: Android recording service, playback, permissions and secure storage.
- Optional integrations: consent-gated AI and cloud synchronization.

## Build requirements

- Android SDK 37.
- JDK 17.
- Gradle 9.5.x.
- Android Gradle Plugin 9.3.x.
- Kotlin Compose compiler plugin 2.4.10.

## Safeguards

- Preserve source, publisher, edition and complete copyright notice with every Bible package.
- Do not label the Amharic New Testament source as a complete Ethiopian canon.
- AI is not required for core reading or authoring.
- No private sermon, journal or recording content is sent to a cloud provider without explicit consent.
- Recording behavior requires physical-device testing before release.

See `docs/PRODUCT_REQUIREMENTS.md` and `docs/ARCHITECTURE.md`.
