# Kal Studio Architecture

## Principles
- Offline-first for reading and personal authoring.
- Amharic-first localization.
- Scripture and content provenance.
- Local-first data ownership.
- Explicit consent for cloud AI and synchronization.
- Modular boundaries without premature module fragmentation.

## Technology baseline
- Kotlin.
- Jetpack Compose and Material 3.
- Android Gradle Plugin 9.0.0.
- Kotlin Compose compiler plugin 2.4.10.
- Gradle 9.x.
- Minimum Android API 26; target API 36.
- Planned Room/SQLite and FTS5.
- Planned Android foreground audio service and Media3 playback.

## Logical layers
### Presentation
Compose screens, reusable design system, navigation, state holders and ViewModels.

### Domain
Bible, study, sermon, recording, library, journal and entitlement models; use cases and validation.

### Data
Repository interfaces and implementations, Room database, search indexes, local file metadata, import/export and optional sync adapters.

### Platform
Audio capture, foreground service, notifications, Media3, Android permissions, encrypted credential storage and backup policy.

### Integrations
Provider-independent AI interface and optional sync transport. Both must fail gracefully without blocking core offline functionality.

## Initial Gradle strategy
The first increment uses one Android app module. Split into modules only when feature/domain/data boundaries are implemented and testable:
- core:common
- core:designsystem
- core:database
- core:security
- core:audio
- feature:bible
- feature:sermon
- feature:recording
- feature:library
- feature:assistant

## Data ownership
Local database is the source of truth for locally authored content. Sync must use stable IDs, version metadata and explicit conflict handling. Never silently overwrite local sermon edits.

## Security
Use app-private storage, least-privilege permissions, secure token storage, no secrets in source control, redacted logs, encrypted transport and explicit user consent before sending content to cloud AI.
