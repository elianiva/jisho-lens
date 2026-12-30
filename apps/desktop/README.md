# Jisho Lens for the desktop

A desktop app for reading Japanese on the computer. It calls `core` and `ocr` directly and draws its windows with Blood's `ui` package. It has no Kotlin bindings and no web view.

The app has four parts:

- Hover lookup works like Yomitan: hold ⇧ (or ⌥, chosen in Settings) and point at a word in any app, and a small card shows its entry. The card follows the pointer from word to word and never takes focus. A translucent wash marks the word on the page. The card closes when you move away, click elsewhere, scroll the page, or press Esc.
- The reader window keeps the lines you read in a column on the left and shows the entries for the word you pick on the right. Its Library tab lists your dictionaries and the catalog, and its Settings tab holds the look and the keys.
- The Library catalog offers the same dictionaries as the Android app. The app downloads a dictionary with the system's `curl` when its publisher allows that, and adds it. For BCCWJ and JPDB, whose terms don't allow it, the app opens the publisher's page so you can get the file and import it.
- The quick panel floats in the top-right corner of the screen. Press ⌃⌥J, or copy Japanese text while the clipboard watcher runs, and the panel shows the first word. It does not take focus from the app you read in.
- The lens freezes the whole screen under the pointer and finds every line with OCR, like the screen scan in the Android app. Use it for a manga page or a video frame. Press ⌃⌥L or click Scan in the rail.

The app follows the macOS appearance and switches between day and night when the system does. Settings can pin it to Day or Night instead.

## How hover lookup finds the text

A thread checks the pointer and the modifier keys every 16 ms. It acts only while the scan key is the only modifier held and no key went down in the last 0.4 s, so typing a capital letter or an Option character opens nothing. It wakes the window loop through a pipe only when it finds something, so an idle app draws nothing.

When the pointer rests on a new spot, the thread asks the app under it for the text there through the macOS Accessibility API:

1. Native text views, such as TextEdit, Notes, and Pages, give a character range for the point.
2. WebKit views, such as Safari and Mail, give a text marker. The thread checks the box of the character on each side of the marker and takes the one that holds the pointer.
3. Chromium views, such as Chrome and Electron apps, give neither, so the thread reads the static text under the pointer and finds the character whose box holds the pointer.
4. An app that gives no text, such as a game, a PDF scan, or a video, falls back to OCR on a 640 × 200 pt strip around the pointer. Moves inside that strip reuse the read.

With the text and the pointer's character, the app picks the word the way a tap on the phone does: the word that the sentence splits into there, else the longest dictionary match that starts at that character. An entry written exactly like the word comes first, so the particle で shows before 出.

Once the app knows the word, the thread asks for the box of each of its characters, and a second window that lets the pointer through draws the wash over them. While the card is open, the thread checks every 0.1 s that the pointer's character has not moved, and closes the card when it has. An app without text gives no such box, so there only a scroll closes the card, up to half a second late.

Reading text from other apps needs the Accessibility permission. Settings shows an Allow button under "Read text from apps" until macOS grants it. Without it, every lookup uses OCR, which needs the Screen Recording permission.

## Keys

| Key | Where | Does |
| --- | --- | --- |
| hold ⇧ or ⌥ | any app | Looks up the word under the pointer |
| ⌃⌥J | anywhere | Looks up the clipboard in the quick panel |
| ⌃⌥L | anywhere | Opens the lens on the screen under the pointer |
| ← → | lens, reader, panel | Step to the previous or next word |
| Esc | lens | Closes the card, then the lens |
| Esc | panel | Hides the panel |
| Esc | hover card | Closes the card |

While the lens shows, the app takes Esc, ←, and → as global keys, because macOS does not always give the lens window the keyboard. It gives them back when the lens closes.

## Build

Run these from the repository root:

```sh
tools/install-blood.sh
core/tools/model.sh            # the word model, core/build/ipadic.bin
apps/desktop/fonts.sh          # Zen Maru Gothic, build/fonts
~/blood/blood build jisho.desktop.main -o build/desktop/jisho-lens
./build/desktop/jisho-lens
```

The lens needs ONNX Runtime 1.32 in `ocr/build`, which `ocr/scripts/runtime.sh` downloads on Linux and on a Mac.

`apps/desktop/bundle.sh VERSION DIR` builds `Jisho Lens.app` with everything it needs inside and zips it into `DIR`. Each release publishes that zip. It has an ad hoc signature, not a Developer ID, so the first time you open it, Control-click it and choose Open.

The app keeps its database and settings in `~/Library/Application Support/Jisho Lens` on macOS and `~/.local/share/jisho-lens` on Linux. Pass `--db PATH` to open another database. Add dictionaries from the Library tab's catalog, or import a Yomitan `.zip` file there.

The app looks for the word model, the OCR models, ONNX Runtime, and the fonts in `JISHO_LENS_RESOURCES`, then in `../Resources` and `resources` beside the program, then in the repository.

## Test

```sh
ONNXRUNTIME_LIB=ocr/build/libonnxruntime.dylib ~/blood/blood test apps/desktop
```

`--shots DIR` renders every screen to PNG files without opening a window. It needs a database with JMdict:

```sh
./build/desktop/jisho-lens --db PATH --shots /tmp/shots
```

## Systems

| | macOS | Linux | Windows |
| --- | --- | --- | --- |
| Build and run | Tested on macOS 27, Xcode 27.3; CI builds on macOS 26 | Tested on Wayland with software Vulkan | Not tested |
| Hover lookup | Works | No global pointer on Wayland | Not built |
| ⌃⌥J and ⌃⌥L | Work | `ui` has no global keys | Not tested |
| Lens | Works, with `screencapture` | Works, with `grim` on wlroots compositors | No capture yet |
| Clipboard watcher | Works | Works | Not tested |
| Japanese input in the search field | Works | `ui` has no input method on Wayland | Not tested |
| Import button with a file dialog | Works | Type the path instead | Not tested |
| Catalog downloads | Work, with `curl` | Work, with `curl` | Not tested |

macOS needs Xcode Command Line Tools 16.3 or later. The first lens asks for the Screen Recording permission. An unsigned build changes its signature on every build, so macOS may ask for both permissions again after a rebuild.

Linux needs Clang 19 or later, a Vulkan driver, and `wgpu-native` with its header in `/usr/local/include/webgpu` and its library in `/usr/local/lib`. Build with `-DUI_LINUX_HAS_WGPU=1` in the C flags, for example through a `BLOOD_CC` wrapper around `clang-19`. Install Noto Sans CJK JP for kanji.

`ui` has no tray icon on any system.
