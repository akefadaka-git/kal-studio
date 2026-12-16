# QAL Studio Product Requirements

## Product definition
QAL Studio (ቃል ስቱዲዮ) is a standalone Amharic-first Android application for Bible reading, Bible study, sermon preparation, sermon/audio recording and personal ministry organization.

## Audience and commercial model
- Audience: general Bible readers, pastors, preachers, evangelists, Bible teachers and theological students.
- Model: freemium.
- Core Scripture reading and personal authoring must not require a paid subscription.
- Premium features may include advanced study, AI assistance, transcription, expanded organization and optional synchronization.

## Initial workspaces
1. Home dashboard.
2. Bible library and reader.
3. Sermon Studio.
4. Recording Studio.
5. Personal Library.

## P0 requirements
- Amharic-first interface with English alternative.
- Dark and light themes.
- Bible navigation/search architecture with translation provenance.
- Local sermon drafting and reliable autosave.
- Local audio recording and playback.
- Offline access to locally available content.
- Data export and deletion.
- Privacy-preserving permissions and storage.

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
- Premium billing and entitlement management.

## Localization
- Amharic is the default product language.
- English is supported as an alternative.
- Maale and other languages are future expansions.
- Use Unicode Ethiopic text, robust line-height and wrapping, and mixed-script tests.
- Amharic is left-to-right; do not incorrectly apply RTL layout to Amharic.

## Content integrity
Every Bible edition and reference resource requires documented source, publisher, license, edition and distribution rights. AI output must distinguish quotations, interpretation and generated suggestions.

## Current implementation caveats
The first foundation build has a functional UI shell and navigation. Bible content is not bundled, sermon preview is not yet persisted, and real audio recording is not yet enabled. These are explicit implementation gates, not completed features.
