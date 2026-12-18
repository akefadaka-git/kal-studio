# Offline backup and restore format

## User behavior

Kal Studio creates a user-selected ZIP file through Android's Storage Access Framework. The app does not request broad storage permission and does not upload private data. Restore requires a second explicit confirmation because it replaces the current local data set.

The archive includes every Room v4 user/content table:
- sermon drafts
- audio recording metadata and the corresponding app-private audio bytes
- Bible translation metadata and provenance
- Bible verses
- bookmarks, highlights and study notes

The FTS4 virtual table is not serialized as a separate table. Restoring verses causes Room's content-sync triggers to repopulate the search index.

## Format v1

The ZIP contains:
- `manifest.json`: format/schema versions, creation time, database payload SHA-256, and each recording's stable ID, archive path, byte length and SHA-256.
- `database.json`: typed JSON arrays representing the seven Room v4 data tables.
- `recordings/<recording-id>.m4a`: audio bytes for each recording row.

The backup is portable across app installations. Restore rewrites recording paths to the destination installation's private files directory; it never trusts an absolute path from the archive.

## Safety and consistency

- Room reads the full logical snapshot in one `@Transaction`, so rows are from one consistent database view.
- Export refuses to proceed while a recording is active or when a referenced recording file is missing, empty, or outside app-private recording storage.
- Restore extracts only known archive paths, rejects duplicate entries and limits decompressed entry/total sizes.
- Every payload is SHA-256 verified before the database is changed.
- All restored rows are replaced in one Room transaction. If parsing, checksum validation, audio staging or the database transaction fails, the current database remains unchanged and staged audio is removed.
- New audio files are installed before the database transaction; old private audio is removed only after the transaction commits.
- The FTS4 index is reconstructed through the verse table's Room-managed triggers.
- No cloud, account, sync, advertising, billing or analytics service is involved.

## Compatibility rule

Format v1 is pinned to Room schema v4. Any future Room schema migration that changes exported entity fields or tables must update the serializer/deserializer and increment the backup `schemaVersion`, with a compatibility migration or a clear unsupported-version error. Never silently import a partial backup.
