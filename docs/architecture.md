# Architecture

## Modules

| Module | What it holds |
| --- | --- |
| `app` | The Android app: Compose screens, the screen lens, and settings |
| `dictionary` | Import, search, segmentation, and deinflection |
| `ocr` | Text detection and recognition with ONNX Runtime |
| `cli` | A command that imports and searches dictionaries on a computer |
| `website` | The Astro site at [lens.elianiva.com](https://lens.elianiva.com). Gradle does not read it |

The `:dictionary` module is plain Kotlin/JVM. It has no Android imports. The Android app supplies a `SqliteDatabase` adapter over `androidx.sqlite`.

## Stack

- Kotlin 2.5 and Jetpack Compose with Material 3 Expressive (`material3` 1.5)
- ViewModel and StateFlow for screen state
- Navigation Compose with type-safe routes
- DataStore for settings and per-word notes
- `androidx.sqlite` bundled SQLite behind the `:dictionary` interface
- FTS4 with `unicode61` for search
- The Assist API for the screen lens, and PP-OCRv5 mobile on ONNX Runtime for text recognition, in the pure JVM `:ocr` module
- Android `TextToSpeech`, using the installed offline Japanese voice
- Kuromoji 0.9.0 with the IPADIC model for segmentation (Apache-2.0)
- Gradle 9.9.4 and AGP 9.5.3

## Screen lens

The lens uses the Assist API, not screen sharing or an accessibility service, so it needs no consent dialog, no foreground service, no Play policy declaration, and no Allow restricted settings step on a sideloaded APK. `LensInteractionService` is a `VoiceInteractionService`. On the assistant gesture, Android takes a screenshot before any assistant window draws and passes it to `LensSession`, which hands it to `LensActivity` in memory and hides. The lens never waits for the screen to settle, so it cannot miss the frame.

## Dictionary database

The database mirrors Yomitan's object stores: `dictionaries`, `terms`, `term_meta`, `kanji`, `kanji_meta`, `tags`, and `media`. Glossaries keep their original JSON, structured content included, in 64 KiB zlib-compressed blocks. Each term stores the block, offset, and length. Databases from earlier builds have 4 MiB blocks; the app rewrites them in the background on its next start. FTS4 indexes expressions, readings, glosses, and kanji meanings. Japanese text is indexed one character per token, so partial input matches without an ICU tokenizer.

## Downloaded components

A component is a part of the app that lives outside the APK. Each one has a kind:

- `Engine` runs a feature. No engine is a component today: the Japanese text model ships in the APK.
- `Entries` holds dictionary data that lookups read from.
- `Font` is a typeface too large for the APK. Zen Maru Gothic Bold (3.8 MB) comes from a pinned Google Fonts commit and is checked against its SHA-256. Headwords use the system font until it arrives.

`ComponentManager` checks every component when the app opens and downloads what is missing in the background. A pill above the navigation bar shows each download with its percentage, offers Retry when one fails, and disappears once the parts are ready. Dictionaries keep their own flow, because the reader chooses which ones to add.

## Costs and limits

- Segmentation loads the IPADIC model once per process (about 36 MB of heap) and adds about 13 MB to the APK.
- The PP-OCRv5 mobile models add about 17 MB to the APK and run with ONNX Runtime, so OCR needs no Play services. The APK carries native code for `arm64-v8a` only.
- The Anki action talks to AnkiDroid's content provider directly instead of through its LGPL-3.0 library.
- The app keeps the last 1,000 words you looked up, each with up to four sentences it appeared in. Cloud backup leaves this history out.
