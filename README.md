# QAL Studio — ቃል ስቱዲዮ

Amharic-first intelligent Android Bible study and sermon preparation platform.

**Product:** Bible · Study · Sermon · Recording · Ministry  
**Audience:** Everyone  
**Business model:** Freemium  
**Primary language:** Amharic  
**Secondary language:** English  
**Android application ID:** `com.qalstudio.app`

## Current status

This repository contains the first Android foundation increment:
- Kotlin and Jetpack Compose application shell.
- Amharic-first dashboard and English interface toggle.
- Dark/light theme toggle.
- Five primary workspaces: Home, Bible, Sermon, Recording and Library.
- Responsive Material 3 cards and bottom navigation.
- Explicit placeholders where licensed Bible content, persistent sermon storage and the audio engine are not yet integrated.

The sermon editor currently provides an in-memory preview only. It does not yet persist drafts. Recording is intentionally not enabled until the foreground recording service, interruption recovery, and storage lifecycle are implemented and tested.

## Architecture direction

The application follows an offline-first, modular Clean Architecture direction. The initial repository starts with a single app module to keep the first build verifiable. Domain and data modules will be extracted when their boundaries are justified by implemented features.

Planned layers:
- Presentation: Jetpack Compose, state holders and ViewModels.
- Domain: use cases and product rules.
- Data: repositories, Room/SQLite, FTS5 and private media storage.
- Platform: Android recording service, Media3 playback, permissions and secure storage.
- Optional integrations: consent-gated AI and cloud synchronization.

## Build requirements

- Android Studio with Android SDK 37.
- JDK 17 or compatible Android Studio runtime.
- Gradle 9.x.
- Android Gradle Plugin 9.0.0.
- Kotlin Compose compiler plugin 2.4.10.

Open the repository in Android Studio and allow Gradle sync. The initial CI workflow provisions Gradle and Android SDK and runs assemble, lint and unit-test tasks.

## Product safeguards

- No Bible translation is bundled until its distribution rights are verified.
- AI is not required for core reading or authoring.
- No account or internet connection is required by the current foundation.
- Recording must not be advertised as available until actual device recording and recovery tests pass.
- No private sermon, journal or recording content is sent to a cloud provider without explicit consent.

## Roadmap

1. Android foundation and UI shell.
2. Local persistence and sermon editor.
3. Licensed Bible content model, reader and search.
4. Audio recording, recovery and playback.
5. Study library and exports.
6. Consent-based AI assistance and transcription.
7. Optional synchronization and freemium entitlements.

See `docs/PRODUCT_REQUIREMENTS.md` and `docs/ARCHITECTURE.md`.
