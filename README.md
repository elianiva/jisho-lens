<p align="center">
  <a href="https://lens.elianiva.com">
    <picture>
      <source media="(prefers-color-scheme: dark)" srcset=".github/assets/hero-dark.png">
      <img alt="Jisho Lens: read Japanese on any screen. Five screens from the app stand under the title." src=".github/assets/hero-light.png" width="800">
    </picture>
  </a>
</p>

<p align="center">
  <a href="https://lens.elianiva.com">Website</a> ·
  <a href="#install">Install</a> ·
  <a href="#features">Features</a> ·
  <a href="#troubleshooting">Troubleshooting</a> ·
  <a href="#privacy">Privacy</a> ·
  <a href="CONTRIBUTING.md">Contribute</a> ·
  <a href="#support">Support</a>
</p>

Jisho Lens is an Android app that reads Japanese on any screen and looks words
up in [Yomitan](https://github.com/yomidevs/yomitan) dictionaries. Call it over
a chat, a game, or a web page, tap a word, and read the entry. Text recognition
and lookups run on the phone.

## Screenshots

<table>
  <tr>
    <td align="center"><picture><source media="(prefers-color-scheme: dark)" srcset="website/public/screens/lens-word-dark.webp"><img src="website/public/screens/lens-word.webp" alt="The lens over a page, with the entry for 食べる open" width="240"></picture><br><sub>Screen lens</sub></td>
    <td align="center"><picture><source media="(prefers-color-scheme: dark)" srcset="website/public/screens/lens-study-dark.webp"><img src="website/public/screens/lens-study.webp" alt="Study mode with furigana and a count of known words" width="240"></picture><br><sub>Study mode</sub></td>
    <td align="center"><picture><source media="(prefers-color-scheme: dark)" srcset="website/public/screens/home-dark.webp"><img src="website/public/screens/home.webp" alt="The home screen with a word to recall and the known words" width="240"></picture><br><sub>Home</sub></td>
  </tr>
  <tr>
    <td align="center"><picture><source media="(prefers-color-scheme: dark)" srcset=".github/assets/screens/search-dark.webp"><img src=".github/assets/screens/search.webp" alt="Search results for 食べる" width="240"></picture><br><sub>Search</sub></td>
    <td align="center"><picture><source media="(prefers-color-scheme: dark)" srcset="website/public/screens/kanji-dark.webp"><img src="website/public/screens/kanji.webp" alt="The kanji 食 with its readings, meaning, grade, and strokes" width="240"></picture><br><sub>Kanji</sub></td>
    <td align="center"><picture><source media="(prefers-color-scheme: dark)" srcset=".github/assets/screens/settings-dark.webp"><img src=".github/assets/screens/settings.webp" alt="Settings with six colors and the theme" width="240"></picture><br><sub>Settings</sub></td>
  </tr>
</table>

## Install

You need Android 9 or later on a 64-bit ARM phone.

1. Download `jisho-lens-<version>.apk` from the
   [releases page](https://github.com/elianiva/jisho-lens/releases).
2. Open the file on your phone. If Android asks, allow your browser or file
   manager to install apps.
3. Open Jisho Lens and download the starter set. It has four dictionaries,
   about 50 MB in total. You can also import your own Yomitan `.zip` file.

You do not need the `.aab` file. `SHA256SUMS.txt` has the checksums of both.

### Turn on the screen lens

1. After the first dictionary, a short guide opens. You can also open it from
   the home screen: under **The lens is off**, tap **Try it**.
2. Tap the marked word, then **Use it in any app**, then **Open settings**.
3. Choose **Jisho Lens** as the digital assistant, and go back.
4. In any app, swipe up from a bottom corner or hold the power button. With
   three-button navigation, hold the home button.

The gesture is different on each phone, and some phones let you turn it off. If
yours does nothing, see [Troubleshooting](#troubleshooting).

Jisho Lens replaces Gemini or Google Assistant for this gesture. Circle to
Search still works.

### Coming from 1.x

Version 2 installs as a new app beside 1.x. It does not read the old
`jmdict.db` file, so import a Yomitan dictionary instead. Uninstall 1.x when
you no longer need it.

## Features

### Read

- **Screen lens.** The lens freezes the page and highlights its Japanese. Tap a
  word for its entry, or slide a finger along a line.
- **Study mode.** Show furigana, underline the words you do not know, and count
  the ones you do.
- **Live camera.** Point the camera at a sign, a menu, or a page, and tap a word.
  The highlights follow the text as you move.
- **Photos.** Pick a photo, or share an image to the app.
- **Text files.** Open a `.txt`, `.srt`, or `.vtt` file and tap any word in it.
- **Text in other apps.** Select text and choose **Look up in Jisho Lens**.

### Look up

- **Your dictionaries.** Import Yomitan dictionaries for terms, kanji,
  frequency, pitch accent, and names, from the built-in catalogue or a `.zip`
  file. Turn each one on or off, and put them in order.
- **Conjugated words.** 食べさせられた finds 食べる, and the entry shows each step
  down to "was made to eat".
- **Search.** Type Japanese, romaji, or English.
- **Kanji.** Tap a kanji for its readings, meanings, grade, stroke count, and
  the words that use it.
- **Audio and notes.** Hear a word in the phone's Japanese voice, and save a
  note on it.

### Remember

- **Anki.** Add a word to AnkiDroid in one tap, with its reading, meanings,
  pitch accent, and the sentence you met it in.
- **Recall.** Words you looked up come back on the home screen after 1, 3, 7,
  16, and 35 days.
- **Known words.** Mark a word as known, and it drops into the jar.
- **Next words.** Find common words near your level that you have not looked up
  yet. This needs a frequency dictionary.

### Make it yours

- **Six colors.** Five of them dress the cat in a costume. On Android 12 and
  later, you can use your wallpaper's colors.
- **Light and dark themes.** Choose one, or follow the system.

## Troubleshooting

**The assistant gesture does not open the lens.** In Settings, check that
**Digital assistant** says Jisho Lens. If it does, turn on "Use screenshot" in
Android's assistant settings.

**The gesture does nothing, or opens another assistant.** Phones use different
gestures. Try a swipe up from a bottom corner, then hold the power button, then
hold the home button. Each one can have its own switch in Android's settings, so
search there for "assistant" or "gestures". On a Samsung phone, the side button
can open Bixby even when Jisho Lens is the digital assistant. In **Settings >
Advanced features > Side button > Long press**, choose **Digital assistant**.
One UI 6 and earlier do not have this choice.

**The lens says that the screen is protected.** Some apps, such as banking
apps, block screenshots. The lens cannot read them.

**The lens misreads text.** Small, stylized, and hand-drawn text is hard to
recognize. In Settings, set **Text detection** to **Fine**. For a photo, crop it
closer to the text.

**The speak buttons are missing.** They need a Japanese voice that works
offline. Install one in Android's text-to-speech settings.

**A dictionary has no download button.** Its publisher does not allow apps to
fetch the file. Download it from the publisher's page, then import the `.zip`
file.

**The APK does not install.** Jisho Lens has no build for 32-bit ARM or x86
devices.

If the problem is still there,
[open an issue](https://github.com/elianiva/jisho-lens/issues/new/choose).

## Privacy

- Scanning, text recognition, and lookups run on the phone.
- The app goes online to download the dictionaries you choose, and once to
  fetch the font for Japanese headwords.
- The lens keeps its screenshot in memory only, and drops it when it closes. The
  live camera keeps its frames the same way, and saves no photo.
- Looking up a word saves the sentence around it on the phone. Cloud backup
  leaves this history out, and Settings can clear it.
- The app does not ask for storage permission.

## Dictionaries

The app ships no dictionary. Each catalogue entry points at its publisher and
shows its license and terms. The starter set is Jitendex, KANJIDIC, Jiten, and
Wadoku Pitch Accent.

## Build from source

You need JDK 17 or later, Android SDK platform 37.2, and Android NDK r27 or later
from the SDK Manager.

```sh
tools/install-blood.sh
./gradlew :app:installPreviewDebug
```

This installs the preview app, which sits beside the stable one.
[CONTRIBUTING.md](CONTRIBUTING.md) covers the tests,
[docs/architecture.md](docs/architecture.md) explains how the app works, and
[apps/cli/README.md](apps/cli/README.md) describes the dictionary tool for the command
line.

## Contributing

Bug reports, fixes, and docs are welcome. Read
[CONTRIBUTING.md](CONTRIBUTING.md) first.

## Support

If you want to say thanks, you can
[buy me a coffee on Ko-fi](https://ko-fi.com/elianiva). A clear bug report helps
too.

## Credits

- [Yomitan](https://github.com/yomidevs/yomitan) defines the dictionary format.
- [Jiten](https://github.com/Sirush/Jiten),
  [JL](https://github.com/rampaa/JL), and
  [Nazeka](https://github.com/wareya/nazeka) wrote the deconjugation rules.
- [Kuromoji](https://github.com/atilika/kuromoji) splits sentences into words.
- [PaddleOCR](https://github.com/PaddlePaddle/PaddleOCR) reads the text, on
  [ONNX Runtime](https://github.com/microsoft/onnxruntime).
- [Allo](https://github.com/joshpuckett/allo) and
  [Zen Maru Gothic](https://github.com/googlefonts/zen-marugothic) set the type.

## License

Jisho Lens is released under the [MIT License](LICENSE). The deconjugation rules
and their Kotlin port are under the Apache License 2.0. See
[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for everything the app
includes.
