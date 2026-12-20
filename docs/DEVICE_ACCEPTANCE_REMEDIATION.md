# Kal Studio device acceptance remediation

- Visible product branding: Kal Studio.
- Welcome screen: warm bilingual welcome message.
- Verse of the Day: date-rotating verse from the selected local Bible language edition.
- Search: use the FTS index first, then a direct verse-text fallback when the index returns no rows or fails.
- Migration: explicitly test Room 3 to 4 FTS rebuild against pre-existing verse rows.
- Acceptance: verify English WEBU search for `Jesus`, Amharic search, English book labels, and Amharic book labels on a physical Android device.

No production data changes. Draft validation only.
