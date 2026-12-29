# Architecture

## Layout

| Directory | What it holds | Language |
| --- | --- | --- |
| `core` | Dictionary import, storage, search, and word splitting | Blood |
| `ocr` | Text detection and recognition with ONNX Runtime | Blood, with a C shim |
| `bindings` | The C interface over `core` and `ocr`, and the Kotlin library that calls it through JNI | Blood, C, Kotlin |
| `apps/android` | The Android app: Compose screens, the screen lens, and settings | Kotlin |
| `apps/cli` | `jisho-dict`, which imports and searches dictionaries on a computer | Blood |
| `website` | The Astro site at [lens.elianiva.com](https://lens.elianiva.com) | Astro |

Apps depend on `core` and `ocr`, and never the other way around. An app in [Blood](https://blood-lang.org), such as `apps/cli`, uses those packages directly. The Android app uses `bindings`.

`workspace.blood` lists the Blood packages. Gradle knows two modules: `:bindings`, a plain JVM library, and `:app`, which lives in `apps/android`.

### Inside `core`

| Directory | What it holds |
| --- | --- |
| `text` | Kana, romaji, furigana, conjugation rules, and the text that the search index stores |
| `token` | The tokenizer, which reads the IPADIC model |
| `glossary` | Plain text, senses, and word classes out of a definition's JSON |
| `db` | The tables, and the dictionaries as a whole |
| `yomitan` | The importer |
| `lookup` | Lookup, search, and the words in a line |
| `tools` | Scripts that generate the model and the rule tables |

### Between Kotlin and Blood

`Dictionaries` and `Reader` in `bindings/src` hold the whole Kotlin API. A call passes a JSON request and gets JSON back. Text recognition passes the page's pixels in a direct buffer, without a copy. Offsets into a text count bytes in Blood and UTF-16 units in Kotlin, and `bindings.blood` converts them.

One connection serves one thread. The app opens two: one imports, and the other keeps answering lookups meanwhile.

`bindings/build.sh` compiles `libjisho.so`, once for the computer that runs the tests and once for the phone. Gradle runs it when a source has changed.

## Stack

- Blood 0.0.26, with its `bsqlite` and `zip` packages, for the core
- Kotlin 2.5 and Jetpack Compose with Material 3 Expressive (`material3` 1.5) for the Android app
- ViewModel and StateFlow for screen state
- Navigation Compose with type-safe routes
- DataStore for settings and per-word notes
- FTS5 with `unicode61` for search
- The IPADIC model from Kuromoji 0.9.0 for word splitting (Apache-2.0)
- The Assist API for the screen lens, and PP-OCRv5 mobile on ONNX Runtime for text recognition
- CameraX for the live camera's frames
- Android `TextToSpeech`, using the installed offline Japanese voice
- Gradle 9.9.4 and AGP 9.5.3

## Screen lens

The lens uses the Assist API, not screen sharing or an accessibility service, so it needs no consent dialog, no foreground service, no Play policy declaration, and no Allow restricted settings step on a sideloaded APK. `LensInteractionService` is a `VoiceInteractionService`. On the assistant gesture, Android takes a screenshot before any assistant window draws and passes it to `LensSession`, which hands it to `LensActivity` in memory and hides. The lens never waits for the screen to settle, so it cannot miss the frame.

## Live camera

Recognition takes many frames, so the live camera reads one still frame at a time and tracks the text in all the others.

| Class | What it does |
| --- | --- |
| `LiveReader` | Takes each camera frame, and decides when to read one |
| `PlaneTracker` | Follows about 100 corners with optical flow, and fits one homography from the frame that was read to the newest one |
| `LineMemory` | Carries lines from one pass to the next, so a pass reads only new lines and lines that did not read the same twice |

A pass waits until the hand slows down, because a moving frame is blurred. The detector finds upright boxes only, so it also reports how far the text leans, and `LiveReader` levels the frame before it reads it. When every line is settled and the view stays the same, the reader looks again only every 3 seconds.

The screen draws the analyzed frame itself instead of a CameraX preview. A preview runs ahead of the tracker by a frame or two, so highlights over it would trail the text while the phone moves.

`LensFrame` and `HighlightLayer` serve both the frozen lens and the live camera.

## Dictionary database

Each dictionary has its own tables for its terms, its glossaries, its metadata, and its search index. An import touches no other dictionary's rows, and the app removes a dictionary by dropping its tables. Smaller kinds of rows share the tables `kanji`, `tags`, and `media`. [core/db/schema.blood](../core/db/schema.blood) describes every table.

| Table | What it holds |
| --- | --- |
| `terms_N` | One row per term. It names the block and byte range of its glossary |
| `blocks_N` | Glossaries as their original JSON, in zstd blocks of about 12 KiB. A block stores a glossary that several spellings share once |
| `terms_words_N`, `meta_words_N` | The rows that have a word, for each spelling and reading |
| `terms_fts_N` | The FTS5 index over expressions, readings, and glosses |
| `orders`, `rankings` | The search order of a dictionary's terms, and its common words |

### Search

Japanese text goes into the index as overlapping pairs of characters: 食べ物 becomes `食べ べ物 物`. Partial input matches without a list of words, and a pair matches far fewer rows than a single character would.

The index numbers its rows by search order: the best score first, and then the shorter headword. The engine reads matches in that order, so a search for one word stops at the last entry it shows. For a query of several words, the core reads the rarest word first and stops when no entry is left. A search also tries every dictionary form that the text could conjugate, and most of them match nothing, so most searches stop early.

`Lookup` keeps its prepared statements and the rows it read. Each query runs in a read transaction and reads the dictionary list first. When that list differs from the last one, `Lookup` drops its caches.

### Import

Threads parse the banks in pieces of 256 KiB, compress the glossaries, and prepare the index text. Meanwhile, the calling thread writes the pieces that finished before. A first pass over the scores finds the search order. Words go in last and in order, because the engine stores sorted rows much faster than it builds an index. They go in over two passes, five of every nine and then the rest, so that the second pass fills the half-empty pages of the first. One transaction covers everything.

### The file

The core reads only its own layout. When `VERSION` in `core/db/schema.blood` changes, readers import their dictionaries again. `bsqlite` implements SQLite in Blood, and no other SQLite engine may open the file while the app has it open.

## Downloaded components

A component is a part of the app that lives outside the APK. The only one today is the headword typeface, which is too large for the APK. Zen Maru Gothic Bold (3.8 MB) comes from a pinned Google Fonts commit and is checked against its SHA-256. Headwords use the system font until it arrives.

`ComponentManager` checks every component when the app opens and downloads what is missing in the background. A pill above the navigation bar shows each download with its percentage, offers Retry when one fails, and disappears once the parts are ready. Dictionaries keep their own flow, because the reader chooses which ones to add.

## Costs and limits

- The IPADIC model adds about 11 MB to the APK. The app unpacks it to a 29 MB file once, and maps that file into memory instead of loading it.
- Blood compiles for Android 9 and later on `arm64-v8a`. It has no x86_64 target for Android.
- The PP-OCRv5 mobile models add about 17 MB to the APK and run with ONNX Runtime, so OCR needs no Play services. The APK carries native code for `arm64-v8a` only.
- The Anki action talks to AnkiDroid's content provider directly instead of through its LGPL-3.0 library.
- The app keeps the last 1,000 words you looked up, each with up to four sentences it appeared in. Cloud backup leaves this history out.
