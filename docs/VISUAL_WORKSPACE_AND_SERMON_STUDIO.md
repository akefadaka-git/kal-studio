# Kal Studio — Visual Workspace and Sermon Preparation Studio

**Status:** A3 implementation baseline  
**Base candidate:** `a9b2220ad4eb00fd15a64459b41d8e70b54e2db5`  
**Branch:** `feat/sermon-studio-visual-workspace`  
**Product:** Kal Studio (ቃል ስቱዲዮ)  
**Principles:** Amharic-first, English support, offline-first, free educational product, editable user-owned study notes.

## 1. Why this phase exists

The 0.3.0 search-remediation candidate verified Bible corpus and search/indexing behavior, but it did not deliver the visual redesign or advanced sermon-preparation experience. This phase is explicitly responsible for visible UI and workflow changes. The existing search work is preserved as the base and must remain regression-tested.

## 2. Product outcomes

1. A recognizable, enhanced Kal Studio identity and launcher/app branding.
2. A modular Welcome workspace with clear destinations, a Scripture-led welcome, Verse of the Day, recent work, and quick actions.
3. An advanced Sermon Preparation Studio, not a plain outline text box.
4. Offline automatic passage assistance, with every suggested interpretation visibly marked as an aid for the preacher to review and edit.
5. Autosave, draft recovery, and clear separation of generated suggestions from the preacher's own notes.

## 3. Visual system and navigation

### Brand
- Product display name: **Kal Studio** / **ቃል ስቱዲዮ**.
- Keep the existing application ID and package namespace to avoid breaking installed data and updates.
- Introduce a custom scalable vector mark that combines an open-book form with a light/word motif; pair with a clear Amharic/English wordmark.
- Use the existing navy, warm cream, and restrained gold palette as a starting point, with stronger hierarchy, purposeful contrast, consistent spacing, and polished iconography.
- Provide light and dark themes; preserve readable Ge'ez rendering and system font fallback.

### Welcome workspace
- Modular page sections: brand/header, welcome message, Verse of the Day card, continue/recent study, primary actions, and module cards.
- Primary modules: Bible, Sermon Preparation, Recordings, Library.
- Cards must navigate to working destinations; no decorative controls without behavior.
- Responsive layout: compact on small screens, scrollable content, no clipped cards or hidden primary actions.
- Verse of the Day includes reference and translation attribution, and opens the passage in the reader.

### Reusable UI
Create shared components for:
- branded app header and section headers;
- module/action cards;
- passage/reference chips;
- editable study section cards with generated/manual state;
- expandable/collapsible panels;
- dialogs, modal sheets, contextual menus and confirmation prompts;
- progress, empty, loading, error, and offline states.

## 4. Sermon Preparation Studio

The sermon editor is a structured workspace with a persistent draft identity, autosave, and section navigation. A long document must remain usable on a phone.

### Required sermon fields

| Section | Inputs and behavior | Initial population |
|---|---|---|
| Sermon title | Editable title, occasion, audience, language | Manual; optional title suggestions |
| Main Bible passage | Book/chapter/range picker, translation selector, add supporting passages | Manual selection; verse text fetched from installed Bible |
| Passage text | Ordered verse text with references; select/copy individual verses | Automatic from local Bible database |
| Book exposition | Book overview, literary genre, immediate context, canonical context, major themes, structure, purpose/setting where verified | Curated offline study data; clearly sourced and editable |
| Passage exposition | Paragraph/verse-by-verse observations, repeated words, structure, key terms and cross-references | Rule-based observations from passage and curated offline references; editable |
| Passage characters | Character name, role, actions, relationships, textual evidence and references | Suggested from a curated character index matched to passage; editable; do not claim a match without textual evidence |
| Main teachings | Main proposition, supporting truths, doctrine/theme, evidence verses | Suggested from passage structure and curated study material; editable |
| Explanation | Exegetical explanation per verse/section, context, interpretive questions | Structured prompts and verified study notes; user-editable |
| Illustrations | Illustration title, story/source, point illustrated, relevance and cautions | User-entered initially; optional categorized offline illustration library in a later increment |
| Application | Personal, family, church and community applications; audience-specific response | Prompted suggestions, editable |
| Conclusion and response | Summary, invitation/challenge, prayer | Structured prompts, editable |
| Preacher notes | Free-form notes, private observations, questions, references | Manual |
| Delivery plan | Target duration, section timings, opening, transitions and closing | Auto-calculated from editable duration allocation |

### Automation contract
- Automatically fetch the selected passage from the installed Bible edition and preserve exact verse boundaries and translation identity.
- Resolve book metadata and show book-level exposition only when a vetted offline reference record exists.
- Identify possible named characters only through an explicit, versioned passage-to-character index or a transparent local matching rule. Show the evidence/reference for each suggestion.
- Generate structural observations such as passage divisions, repeated terms, verse ranges and cross-references from data the app actually has.
- Do not fabricate authorship, dates, geography, historical facts, Greek/Hebrew definitions, doctrinal conclusions or illustrations.
- Label content as **Scripture text**, **Curated reference**, **App suggestion**, or **Preacher's notes**. Suggestions are not authoritative interpretation.
- All generated fields remain editable. Editing one field must not silently overwrite another field.
- Works offline. No cloud AI or paid API is required. Any future AI assistance must be opt-in, disclose network use, and retain user control.

### Suggested editor layout
1. Overview: title, passage, template, progress/completeness.
2. Scripture: selected passage and supporting texts.
3. Context: book exposition and immediate passage context.
4. Characters: people/groups in the selected text with evidence.
5. Message: main idea, teachings, outline and explanation.
6. Illustrations: illustration library and custom illustrations.
7. Application: audience and response.
8. Notes: private notes, questions, references.
9. Delivery: timings, transitions, conclusion, review/preview.

Use a step rail or section navigator, but keep the document accessible as one continuous scroll. Save state locally after edits, show last-saved state, and support draft reopening and deletion with confirmation.

## 5. Data and persistence

- Extend the local Room model using additive, tested migrations.
- Store sermon draft sections as structured data, not one monolithic outline string.
- Preserve existing drafts during migration; provide a compatibility migration from the current `SermonDraftEntity`.
- Persist source translation ID, passage reference, selected verse IDs/ranges, generated/manual origin, reference-data version and timestamps.
- Store edits separately from generated suggestions where necessary, so refreshing a passage suggestion cannot erase user-authored content.
- Keep drafts offline and private on the device in this release.
- Add fixtures and unit tests for passage parsing, verse-range resolution, character-index matching, section generation, autosave, migration and recovery.

## 6. Brand and Bible visuals

- Provide a custom vector logo and launcher icon with adaptive foreground/background assets.
- Add passage artwork as optional visual backgrounds for verse cards and sharing; do not use artwork as a substitute for legible Scripture text.
- Maintain contrast, text scaling, accessibility descriptions and a no-artwork fallback.
- Use only original, public-domain, or properly licensed assets. Record attribution and license metadata.
- Font packs must have verified redistribution licenses. Default to a reliable Ge'ez-capable fallback; font selection must not break verse wrapping or accessibility.

## 7. Acceptance gates

### Visual
- A fresh install visibly shows the new brand mark and redesigned modular Welcome page.
- Welcome modules navigate correctly; Verse of the Day opens its exact passage.
- Light/dark mode, Amharic/English labels, small-screen scrolling, font scaling and accessibility are checked.
- No placeholder, inert button or misleading automation label.

### Sermon workflow
- Create, edit, autosave, close, reopen and delete a structured sermon draft.
- Select a passage and verify exact verse text, book/chapter/range and translation attribution.
- Context, character and teaching suggestions show evidence and origin labels; missing data is stated rather than invented.
- User edits survive app restart and do not disappear after regenerating suggestions.
- Manual illustrations, explanation, application and notes remain independently editable.
- Delivery timings recalculate without overwriting sermon content.

### Regression and release
- Preserve 66-book canon validation, English WEBU and Amharic source handling, Bible search modes and first-index progress.
- Run build, lint, unit tests, migration tests, Compose/UI tests and APK packaging on the exact candidate SHA.
- Publish APK only after all required CI gates pass; verify package/version and SHA-256.
- Physical Samsung acceptance remains a separate manual gate.
- Keep all work in a draft PR. No merge, production deployment or release publication without explicit authorization.

## 8. Implementation sequence

- **A3.1 — Visual foundation:** logo/vector assets, design tokens, reusable components, redesigned modular Welcome page.
- **A3.2 — Sermon domain and migration:** structured section model, additive Room migration, passage parser and repository.
- **A3.3 — Passage intelligence:** local passage resolution, vetted book metadata, character evidence index, structural observations and provenance labels.
- **A3.4 — Sermon Studio UI:** section navigator, editor cards, manual fields, autosave, draft recovery, dialogs and contextual actions.
- **A3.5 — Validation:** accessibility, Amharic/English UI, migration and regression tests, screenshot/device review, exact-SHA CI and APK proof.

Each increment must produce visible, testable behavior; documentation alone does not count as implementation completion.
