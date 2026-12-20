# Kal Studio — Bible search indexing acceptance

## One-time full-text indexing
- On the first search for each installed Bible edition, show an active progress indicator and an explanatory message.
- Build the SQLite FTS4 Unicode61 index from the installed verse corpus so every token/word is indexed.
- Persist successful index readiness per edition so later searches do not rebuild the index.
- If index creation or FTS lookup fails, retain the mode-aware direct-text fallback rather than returning an empty result silently.

## Search experience
- Keep search as a standalone module within the Bible tools navigation.
- Expose All words, Any word, Exact phrase, and Word prefix modes.
- Expose All books and Current book scopes.
- Display progress while indexing/searching, result count, elapsed time, recent searches, and verse result cards.
- Support both English and Amharic query tokens.

## Device acceptance
- English WEBU: search for "Jesus" returns matching verses.
- Amharic edition: search for a common Amharic word returns matching verses.
- Verify English book names for English WEBU and Amharic book names for the Amharic edition.
- Verify the first-run index progress message appears, then subsequent searches use the ready index without rebuilding.
