<div align="center">
  <picture>
     <source width="400" media="(prefers-color-scheme: dark)" srcset=".github/assets/logo-dark.png">
     <img width="400" alt="Jisho Lens" src=".github/assets/logo-light.png">
  </picture>
</div>

Jisho Lens is an Android app that scans Japanese words from a picture and looks them up in local dictionaries. Scan a page, tap a word, and read the entry. Nothing leaves the device.

## Status

The native app lives in `app/` and uses Kotlin, Jetpack Compose, and a Yomitan-compatible SQLite database. It replaces the 1.x app, whose source and old database are no longer part of this tree.

- Preview package: `com.elianiva.preview`
- Stable package: `com.elianiva`
- Minimum Android version: 8.0 (API 26)

The native app installs beside 1.x, which had the package name `my.id.elianiva.jisho_lens`, and does not read its database. Import a Yomitan `.zip` dictionary instead.

## Features

- Open on a home screen with the screen lens state, the camera and the photo picker, a looked-up word to recall in the sentence you met it in, your known words, the week's lookups, and the words that keep coming up.
- Recall looked-up words after 1, 3, 7, 16, and 35 days, at most 10 a day. A word you recall every time becomes a known word, and a word in Anki is left to Anki.
- See the last sentence you met a word in, and how many times you looked it up, when you look it up again.
- Find common words near your level that you have not looked up, on the search page. It needs a frequency dictionary that ranks words.
- Scan from the camera or the photo picker.
- Read the screen you are looking at: set Jisho Lens as the digital assistant, then call the assistant in any app, for example by swiping up from a bottom corner or holding the power button. The lens freezes the page, finds the Japanese with OCR, and highlights it in place. Tap any character of a word for its entry, or slide a finger along a line to select words as you go, with a loupe that shows the text under the finger. Sentences that wrap across rows read as one line. The home screen opens the assistant setting in one tap.
- Turn on study mode in the lens to draw furigana over every word, underline the words you do not know, leave known words quiet, and count the words and known words on the page.
- Tap a recognized line, then a dictionary word, to open its entry.
- Open a `.txt`, `.srt`, or `.vtt` file from the system file picker and read it as lines you can tap. A tap offers the same candidates and entry sheet as the lens.
- Segment with Kuromoji and IPADIC, so a conjugated phrase, a compound, a katakana loanword, or a keigo phrase resolves to the entry a reader wants. A tap offers the overlapping words at that character, not only the longest one.
- Search Japanese words, kanji, kana, romaji, and English glosses.
- Deinflect conjugated input, so 食べさせられた finds 食べる. The entry names the chain of rules in plain English and the meaning they produce, such as "was made to eat", and the scan card nests the chain in boxes, from the word on the page down to 食べる.
- Tap a kanji in an entry headword to open its readings, meanings, grade, JLPT level, frequency, stroke count, radical, and a short list of dictionary words that use it.
- Save a note or mnemonic on a headword. Notes stay on the device.
- Hear a headword, or the selected sentence in the lens, with the device's Japanese text-to-speech voice. The control hides when the device has no offline Japanese voice.
- Import several Yomitan dictionaries, enable them, reorder them, and remove them.
- Show tags, glosses, cross references, images, frequency data, JLPT tags, and the pitch accent from the dictionary's `pitch` metadata as dots in the pattern's color.
- Rank scanned words and their entries by the imported frequency data, so the common word comes first.
- Mark words as known with the 済 mark. The lens fills it for a word you already know.
- Add a word to AnkiDroid in one tap, from any entry, with its reading, meanings, the sentence it came from, pitch accent, note, and frequency. The app makes its own Jisho Lens note type and deck, skips words that are there already, and shows which words are in Anki. Pick another deck in Settings.
- Pick from a Yomitan dictionary catalogue grouped into terms, kanji, frequency, pitch, and names or specialised entries, with the size, licence, and terms of each.
- Download the starter set, or any entry whose publisher allows it, in one tap; the rest link to the publisher page for a manual import.
- A flat, candy-colored look of its own: a colored field with a pale sheet over it, and a cat that rises out of the sheet's edge. The Allo typeface sits with Zen Maru Gothic for Japanese. The cat watches your finger, flicks an ear, wears a costume for each color, and purrs with hearts when you tap it. Known words fill a jar with candies, pitch accent shows as beads, a word sent to Anki leaves as a paper plane, and a cat loaf stretches between the tabs of an arched pink bar. The logo is the cat's paw tapping 字 through a lens, on the color you pick. Light, dark, and system themes, and wallpaper colors as an option on Android 12 and later. Decorative motion stops when the system animator scale is off.
- The lens works with TalkBack: each recognized line reads its text and looks up the word at its middle.
- Share an image to the app, or select text in another app and use the Look up action.
- No storage permission. The app uses the system file picker and a foreground service for imports.
- Scanning, OCR, and lookup run on the device. The network is used for a dictionary download that you start, and once, on first start, to fetch the headword font. The Japanese text model ships in the APK, and the app removes ONNX Runtime's telemetry client.
- The screen lens keeps Android's assistant screenshot in memory while it is open and recycles it when it closes. The image is never written to disk or sent; looking up a word saves the sentence around it in your lookup history. The lens closes when you close it, when you switch apps, or after ten idle minutes.

## Components

A component is a part of the app that lives outside the APK. Each one has a kind:

- `Engine` runs a feature. No engine is a component today: the Japanese text model ships in the APK.
- `Entries` holds dictionary data that lookups read from.
- `Font` is a typeface too large for the APK. Zen Maru Gothic Bold (3.8 MB) comes from a pinned Google Fonts commit and is checked against its SHA-256. Headwords use the system font until it arrives.

`ComponentManager` checks every component when the app opens and downloads what is missing in the background. A pill above the navigation bar shows each download with its percentage, offers Retry when one fails, and disappears once the parts are ready. Dictionaries keep their own flow, because the reader chooses which ones to add.

## Limitations

- Segmentation loads the IPADIC model once per process (about 36 MB of heap) and adds about 13 MB to the APK.
- Stylized fonts and hand-drawn manga text are hard for the OCR. Crop and zoom the image when recognition is poor.
- The PP-OCRv5 mobile models (about 17 MB) ship in the APK and run with ONNX Runtime, so OCR needs no Play services. The APK carries native code for `arm64-v8a` only, so it does not install on 32-bit ARM or x86 devices.
- The screen lens reads every app with OCR, so very small or stylized text can be misread. An app that blocks screenshots, such as a banking app, shows as protected.
- Jisho Lens takes the assistant gesture from Gemini or Google Assistant while it is the digital assistant. Circle to Search still works. If "Use screenshot" is off in the assistant settings, or the screen is withheld on Android 17, the lens says so and offers Allow.
- The Anki action talks to AnkiDroid's content provider directly instead of through its LGPL-3.0 library, and asks for AnkiDroid's permission on the first tap. If you deny it, the card opens in AnkiDroid's note editor. Without AnkiDroid the card goes to the system share sheet.
- The app keeps the last 1,000 words you looked up on the device, each with up to four sentences it appeared in. Cloud backup leaves this history out, and Settings can clear it. Bookmarks are not part of this version.
- The reader opens plain text and SubRip or WebVTT subtitles. EPUB is a follow-up.
- Text to speech uses the Japanese voice installed on the device. Without an offline Japanese voice the speak controls are hidden.
- The app ships no dictionary and mirrors none. Every catalogue entry points at its publisher, records its licence and terms, and only offers a one-tap download where those terms allow the app to fetch the file. JPDB and BCCWJ must be downloaded and imported by hand.

### Screen lens

The lens uses the Assist API, not screen sharing or an accessibility service, so it needs no consent dialog, no foreground service, no Play policy declaration, and no Allow restricted settings step on a sideloaded APK. `LensInteractionService` is a `VoiceInteractionService`. On the assistant gesture, Android takes a screenshot before any assistant window draws and passes it to `LensSession`, which hands it to `LensActivity` in memory and hides. The lens never waits for the screen to settle, so it cannot miss the frame.

## Tech stack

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

## Build

You need Android SDK platform 37.2 and JDK 17 or newer. Gradle provisions a Java 17
toolchain when your JDK differs, so a newer JDK also works.

```sh
./gradlew :app:assemblePreviewDebug
./gradlew :dictionary:test :app:testPreviewDebugUnitTest
```

The build keeps Gradle's configuration cache and build cache on, so later builds
reuse the task graph and task outputs. Tests always run, because Roborazzi writes
the screenshots outside the test task's outputs.

Install the preview on a connected device:

```sh
./gradlew :app:installPreviewDebug
```

Build a minified, unsigned release APK:

```sh
./gradlew :app:assemblePreviewRelease
```

The preview flavor uses `com.elianiva.preview`. The stable flavor uses `com.elianiva`.

### Previews and screenshot tests

Every screen has a stateless `*Content` composable and a `@Preview` in `app/src/debug/.../previews`. The screenshot test renders each preview on the JVM with Robolectric and Roborazzi, so adding a preview adds a screenshot. Record them with:

```sh
./gradlew :app:testPreviewDebugUnitTest -Proborazzi.test.record=true
```

The images land in `app/build/screenshots`: `previews/` for each preview and `app/` for the running app, including a tablet-width window with the navigation rail.

### CI and releases

Every push to `master` and every pull request runs the checks in `.github/workflows/ci.yml`. Each check is a job of its own, so lint, the app, dictionary, and CLI tests, the screenshot tests, the APK builds, and the workflow lint all run at the same time. Branch protection can require the single `All checks` job.

Pushing a tag such as `v1.2.3`, or `v2.0.0-rc.1` for a release candidate, runs `.github/workflows/release.yml`. It waits for the CI run on the tagged commit, builds the signed stable release with the tag as `versionName`, checks that the APK reports that version, and publishes `jisho-lens-1.2.3.apk`, `jisho-lens-1.2.3.aab`, and `SHA256SUMS.txt` as a GitHub release. A release candidate is published as a GitHub pre-release. The release notes are the `## [version]` section of `CHANGELOG.md`, or GitHub's generated notes when there is none. The version code is `(major * 10000 + minor * 100 + patch) * 100` plus the release candidate number, or 99 for a final release, so `v1.2.3` has code `1020399` and `v1.2.3-rc.1` has code `1020301`.

Signing reads four repository secrets, and the release stops before building if one is missing:

- `ANDROID_KEYSTORE_BASE64`: the release keystore, base64-encoded.
- `ANDROID_KEYSTORE_PASSWORD`: the keystore password.
- `ANDROID_KEY_ALIAS`: the key alias inside the keystore.
- `ANDROID_KEY_PASSWORD`: the key password.

A local build without them produces an unsigned release, which is what `:app:assembleStableRelease` has always done.

## Dictionary tooling

`cli` imports Yomitan dictionary archives into one SQLite file. It accepts every bank a Yomitan dictionary can hold: terms, kanji, term metadata (frequency and pitch), kanji metadata, tags, media, and `styles.css`.

Build it with `./gradlew :cli:installDist`. The launcher lands at `cli/build/install/jisho-dict/bin/jisho-dict`.

```sh
jisho-dict import JMdict_english.zip --db jisho_lens.db
jisho-dict list --db jisho_lens.db
jisho-dict lookup 食べる --db jisho_lens.db
jisho-dict lookup 食べさせられた --db jisho_lens.db
jisho-dict search eat --db jisho_lens.db
jisho-dict kanji 食 --db jisho_lens.db
jisho-dict remove JMdict --db jisho_lens.db
```

`import` accepts several archives at once and an `--alias` name. `--json` prints machine-readable output and `--vacuum` compacts the file after importing. Importing a dictionary whose title already exists replaces it and keeps its priority, alias, and enabled state.

The database mirrors Yomitan's object stores: `dictionaries`, `terms`, `term_meta`, `kanji`, `kanji_meta`, `tags`, and `media`. Glossaries keep their original JSON, structured content included, in 64 KiB zlib-compressed blocks. Each term stores the block, offset, and length. Databases from earlier builds have 4 MiB blocks; the app rewrites them in the background on its next start. FTS4 indexes expressions, readings, glosses, and kanji meanings. Japanese text is indexed one character per token, so partial input matches without an ICU tokenizer.

## Website

The website is an Astro project in `website/`, beside the Gradle build, with its own npm packages. Gradle does not read it.

```sh
cd website
npm ci
npm run dev
```

`.github/workflows/website.yml` builds it on every change to `website/`.

## Usage

1. Install the preview or stable build.
2. Download a Yomitan dictionary archive such as Jitendex or JMdict.
3. Open Settings, then Dictionaries, then the add button.
4. Pick the `.zip` file. The import runs in a foreground service and can be cancelled.
5. Scan a picture, search for a word, or open a text file in Read.

The 1.x release and its `jmdict.db` file are not compatible with the native app.

## Development

The Android app is a standard Gradle module. Open the repository in Android Studio, or use the commands above. The dictionary tests run on the JVM and need no device.

The `:dictionary` module is plain Kotlin/JVM. It has no Android imports. The Android app supplies a `SqliteDatabase` adapter over `androidx.sqlite`.

## License

[MIT License](LICENSE). The deconjugation rules and their Kotlin port are licensed under the Apache License, Version 2.0. See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for attribution and the full license text.
