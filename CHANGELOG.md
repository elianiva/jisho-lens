# Changelog

All notable changes to this project will be documented in this file. See [standard-version](https://github.com/conventional-changelog/standard-version) for commit guidelines.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added

- see the word you point at highlighted on the page while its hover card is open on the desktop. The highlight follows when you pick another word in the card

### Changed

- tell the desktop hover and lens cards apart from a white page by their new outline, with a smaller cat that leaves the corner clear

### Fixed

- scroll long entries in the desktop hover and lens cards, also with a mouse wheel while you hold ⇧
- close the desktop hover card when the page under it scrolls, instead of leaving it over other text

## [3.2.0] - 2026-12-29

### Added

- point the camera at Japanese and tap a word, without taking a photo. The highlights stay on the text while you move, turn, or tilt the phone, and new text is read as it comes into view
- see furigana and the words you do not know on the live camera with study mode, pinch to zoom, and turn on the light in the dark

### Changed

- allow the camera the first time you open it. The app no longer opens your phone's camera app
- get text faster from the screen, a photo, or an image on the desktop

## [3.1.1] - 2026-12-29

### Added

- find the desktop app by its cat-paw icon in the Dock, Finder, and Launchpad
- add dictionaries on the desktop from the Library catalog, as on Android: download the starter set in one click, or pick Jitendex, JMnedict, Wadoku Pitch Accent, and the rest one at a time
- watch the desktop app move as the Android app does: the tab loaf slides, the switches' cats wake up, the theme circles grow ears, and new cards fade in

### Fixed

- quit the desktop app with ⌘Q or Quit in its menu

## [3.1.0] - 2026-12-29

### Added

- read Japanese on macOS with the new desktop app. Download `jisho-lens-3.1.0-macos-arm64.zip`, open Jisho Lens, and import your Yomitan dictionaries. Hold ⇧, or ⌥ if you choose it in Settings, over a word in any app to see its entry, press ⌃⌥L to read a whole screen such as a manga page, or press ⌃⌥J to look up what you copied
- see how an inflected word was built on the desktop, one nested box per step from 食べる to 食べさせられた, with what each step means
- let the desktop app follow the macOS appearance, or pin it to Day or Night in Settings

## [3.0.0] - 2026-12-28

### Changed

- import your dictionaries again after you update. The app has a new dictionary engine, which cannot read the old files and deletes them. Your notes, known words, and history stay
- need Android 9 or later. Earlier versions of the app keep working on Android 8
- search faster, and wait less for the lens to find the words on a line
- search Japanese text for whole phrases. A search no longer matches the end of one word joined to the start of the next

### Removed

- remove "Rebuild search index" from a dictionary's menu. Every import now builds the index that the app needs

## [2.1.2] - 2026-12-25

### Fixed

- tap a rare kanji such as 𠮟 to open its page. It also gets furigana in study mode, and no stray space follows it in a definition
- see the radical on the kanji page when you have Wiktionary Kanji. It also adds the stroke count that another dictionary leaves out
- tap a tag on the kanji page to read what it means
- read the note from a tag's own dictionary. Another dictionary with the same tag could replace it
- see the pitch accent when a dictionary writes it as a pattern such as HLL
- tap every link in a definition. A link alone on its line did nothing
- read the furigana over every kanji in a definition. Some words showed only the first kanji
- see "Can't read the dictionary" in the file reader and the photo scan when a lookup fails. They showed the same message as for a missing word
- see a message when a photo that you share to the app cannot open
- cancel an import while the app copies the file
- keep a note when you leave the screen right after you save it
- read tags, credits, and word forms in a definition without furigana mixed into the words
- see the right counts on the home screen when your phone uses digits such as Persian ones
- get whole words again after the word splitter fails to load once. The lens and the reader split every line into single characters until you restarted the app
- close the lens at any moment without a crash
- feel one vibration on a long press. Some buttons gave two
- see no false progress while you import a dictionary with a title such as "Encyclopedia 3 of 5"

## [2.1.1] - 2026-12-25

### Fixed

- keep the sentence on Anki cards that you add from the file reader. The card left it out
- look up the word under your finger when you slide to a line that the lens has not read yet. The lens could stay on "Looking up"
- see a message when the app cannot open a photo from the gallery, such as a cloud photo while you are offline. The app crashed
- read every word of a conjugated meaning. The passive of "eat up" showed "be eaten" instead of "be eaten up"
- see a notification when an import or a download finishes or fails. It disappeared as soon as the app posted it
- read definitions without raw HTML tags. Some showed them after a line break or another escaped character

## [2.1.0] - 2026-12-24

### Added

- learn the screen lens before you turn it on. Tap a word in a sample message, choose Jisho Lens in Android's settings, then practice the gesture, which is different on each phone. On a Samsung phone with One UI 7 or later, it also tells you how to set the Side button. The guide opens after your first dictionary, and you can skip it
- see a warning on the home screen while the lens is off. It opens the guide

### Fixed

- keep the first screen open until the whole starter set is in. It closed after the first dictionary

## [2.0.2] - 2026-12-23

### Changed

- import dictionaries faster by preparing term files on two threads
- look up the lines of a page faster in the lens. Definitions load when you tap a word
- show the lens without waiting for the dictionary list to load

## [2.0.1] - 2026-12-23

### Changed

- redraw the cat's costumes: a beret with stars for Blueberry, heart glasses for Melon, a backwards cap for Strawberry, a striped hat for Orange, and a headset with a moon for Grape
- redraw the blossom, bow, leaf, and scarf that the cat wears through the year

### Fixed

- keep the sleeping cat's z's off its ear

## [2.0.0] - 2026-12-23

Jisho Lens is rebuilt from scratch as a native Android app. It reads Japanese on any screen, works with Yomitan dictionaries, and has a new look.

### Before you update

- 2.0.0 installs as a new app beside 1.x, because its package name changed to `com.elianiva`. Uninstall the old app when you no longer need it. If you have a 2.0.0 release candidate, 2.0.0 updates it and keeps your data
- the 1.x `jmdict.db` file does not work in 2.0.0. The first screen downloads a starter set of four dictionaries, about 50 MB, in one tap
- it needs Android 8.0 or later on a 64-bit ARM phone. There are no builds for 32-bit ARM or x86 devices

### Added

- read any screen: set Jisho Lens as the digital assistant, then swipe up from a bottom corner or hold the power button. The lens freezes the page and highlights its Japanese. Tap a word for its entry, or slide a finger along a line
- turn on study mode in the lens to show furigana, underline the words you do not know, and count the ones you do
- import Yomitan dictionaries for terms, kanji, frequency, pitch accent, and names, from a built-in catalogue or a `.zip` file. Turn each one on or off, and put them in order
- look up conjugated words. 食べさせられた finds 食べる, and the entry shows each step and what it means, down to "was made to eat"
- search in Japanese, romaji, or English
- see pitch accent, frequency rank, JLPT level, and example sentences on an entry when your dictionaries have them
- tap a kanji for its readings, meanings, grade, stroke count, and words that use it
- add a word to AnkiDroid in one tap, with its reading, meanings, pitch accent, and the sentence you met it in
- mark words as known, and recall looked-up words on the home screen after 1, 3, 7, 16, and 35 days
- find common words near your level that you have not looked up yet
- read `.txt`, `.srt`, and `.vtt` files, and tap any word in them
- save a note on a word, and hear it with the phone's Japanese voice
- select text in another app and choose "Look up in Jisho Lens"

### Changed

- a flat, candy-colored look with a cat that watches your finger. Pick one of six colors, five of which dress the cat in a costume, or use your wallpaper's colors on Android 12 and later. There is a light and a dark theme
- recognize text with PaddleOCR on the phone instead of Google ML Kit. It reads vertical text, and it needs no Google Play services
- a new app icon

### Privacy

- scanning, text recognition, and lookups run on the phone. The app goes online to download the dictionaries you choose, and once to fetch the font for Japanese headwords
- the lens keeps its screenshot in memory only. Looking up a word saves the sentence around it on the phone, and Settings can clear that history

## [2.0.0-rc.20] - 2026-12-22

### Changed

- make the lens and the photo scan whiter: white cards with gray chips and quiet buttons in place of pale cyan, and gray cards in the dark theme

### Fixed

- remove the outline around the lens's buttons
- keep the pink off the edge of the lens's word switch

## [2.0.0-rc.19] - 2026-12-22

### Changed

- drop the helper text on the first screen, the empty Read screen, and the lens's "No Japanese text here" card

### Fixed

- show the new word when you look up a second one from another app, instead of the one before
- open shared text once, instead of again each time the screen turns
- stop a crash when you open a publisher's page on a phone without a browser
- cancel a dictionary download from its progress card
- delete the photos of old scans, which stayed in the app's cache
- open a lookup from another app in the dark theme without a light flash
- remove specks around the app icon, and match the splash screen and new Anki note types to the app's colors

## [2.0.0-rc.18] - 2026-12-22

### Changed

- give the app a look of its own instead of Material's: a colored field with a pale sheet over it, a flat cat that rises out of the sheet's edge, and four candy colors with a deeper pink under white labels for the main actions. Soda is the default color. Each color has its own field, with a motif on it and the cat in costume
- define the app's colors in OKLCH and check them with APCA, a contrast measure that follows how the eye sees text. It allows softer colors than the WCAG ratio did
- replace the tab bar with a pink one that arches up in the middle, with a name under every icon. The selected tab sits on a cat loaf that stretches to the next tab with its ears back. Pages scroll under the arch
- show known words on the home screen as candies in a jar. One more drops in when a word becomes known, and a tap shakes the jar
- set the best match of a search large on the field, and show pitch accent as beads, with the high ones yellow and a step up. Where a word has pitch data, the beads replace the furigana over it
- group Settings into four cards, without headings, icons, and captions. The color picker shows only the colors, and the picked one grows cat ears. Picking a color turns wallpaper colors off
- draw switches as a cat's face on a slim track, asleep when off and awake when on, and draw the theme and text detection pickers as a pink candy that stretches between the choices

## [2.0.0-rc.17] - 2026-12-22

### Added

- pick a Project Sekai unit in Settings to color the app: Leo/need, MORE MORE JUMP!, Vivid BAD SQUAD, Wonderlands×Showtime, or 25-ji, Nightcord de. The unit color becomes the accent, every neutral takes its hue, from the paper, cards, chips, and search fields to the ink and hairlines, the home screen's screen lens card turns the unit's color, the other hues take its members' colors, such as Saki's yellow for unknown words in Leo/need, and the hue nearest the unit color takes Miku teal. Virtual Singer keeps the current colors
- dress the cat for the picked unit: a guitar-pick clip for Leo/need, an idol star for MORE MORE JUMP!, shades for Vivid BAD SQUAD, a ringmaster's hat for Wonderlands×Showtime, and a headset for 25-ji, Nightcord de. The unit picker in Settings shows each cat in costume
- draw the unit's motif behind the home screen: notes, guitar strings, stage lights, street halftone, circus bunting, or a moon and stars
- add words to AnkiDroid in one tap from every entry, including search results, photo scans, and kanji pages. The app writes the card itself, with its own note type and deck, and shows "In Anki" only once AnkiDroid has the card. Settings can send cards to another deck
- ask for one looked-up word at a time on the home screen, in the sentence you met it in, after 1, 3, 7, 16, and 35 days. A word you recall every time becomes a known word
- show the last sentence you met a word in, and how often you looked it up, on its entry
- list the words you keep looking up on the home screen, and common words near your level on the search page
- clear the lookup history from Settings
- search Japanese in romaji: `aimai` finds 曖昧, `tabemashita` finds 食べる, and `tōkyō` finds 東京. An English meaning that matches exactly still comes first

### Changed

- rebuild the home screen around what you looked up: the camera and gallery sit under the screen lens, the week's lookups are a bar chart, and the month sticker is gone
- label Jitendex's star tag "common"
- print study mode's furigana without an outline
- keep the splash screen up until the first screen is ready
- update to Kotlin 2.5, Compose 2026.12, Material 3 1.5, AGP 9.5.3, Gradle 9.9.4, and compileSdk 37.2
- draw a new logo, a cat's paw tapping 字 through a lens, traced from its artwork as vector paths, for the launcher icon, the themed icon, the splash screen, the home screen, onboarding, the wide-screen rail, and the README. In the app it sits on the selected unit's color
- darken the muted ink a step, so captions on search fields and faint fills reach 4.5:1

### Fixed

- open selected text from another app in a dictionary that is there: Look up said "Add a dictionary first" unless the app was already running
- remove the telemetry client that ONNX Runtime started with the app, and the network state permission it asked for
- send the word to Anki instead of asking which of AnkiDroid's three share targets to use, one of which imports files. A new AnkiDroid opens on its setup
- name every tab for TalkBack, not only the open one
- fit 360 dp phones: the Anki button, the theme picker, the unit picker, the known count, and the lens word count were cut off or wrapped
- keep the last character of a sentence that wraps alone onto the next row in the lens

## [2.0.0-rc.16] - 2026-12-13

### Changed

- set every gap, inset, and corner in the app on one 4 dp scale of spacing and radius tokens, so cards, chips, and lists line up from screen to screen instead of mixing 6, 10, 14, and 22 dp
- look up each line the lens reads in the background, so the card for a tapped word comes up sooner
- space the app on a scale where each step is at least a quarter larger than the one before, so sizes never sit close enough to look like a mistake: screens keep a 16 dp margin, cards keep 24 dp of padding on every side, and sections sit 32 dp apart
- give every tag and chip one 28 dp height, put section headings on the screen margin with 32 dp above them, space list rows 12 dp apart, and mark a known word with a solid lime 済 coin the same 48 dp size as the buttons beside it
- slide the frozen page up when the lens's card would cover the tapped word, so the word stays 16 dp clear of the card and its capsule
- lay out the lens's messages as one card with 24 dp of padding, the cat beside a title and a line, and its actions below, with a Dismiss button in place of the ✕ on "No entry here"
- give every screen the same medium title bar, and put empty screens' cat about 40% of the way down with one thing to do next: search inside definitions when nothing matches, open Dictionaries when a kanji has no entry, and open another file when the reader can't open one
- name the import button "Import dictionary" with a plus everywhere, and keep the catalogue under the onboarding download card while the starter set downloads
- space the tab bar's icons evenly whichever tab is selected, draw each tab icon at the same optical size, and mark the selected tab on the wide rail with the same mint pill
- give the kanji page's stat tiles one height per row, with five tiles as rows of three and two, and show dictionary revisions as dates such as 2026-10-29

### Fixed

- highlight the tapped word in the reader instead of its whole line, fade the reader's last visible line when more sit below it, and start its lines on the title's keyline on wide screens
- move "Clear" beside the Recent heading in search, and show the home screen's calendar sticker without a day number that ran into the count under it
- show furigana in study mode in dark ink on a white outline when the page's colors are unknown, instead of the app theme's colors, and drop the tint behind unknown words so only their underline marks them
- hide the lens's line count when there is no text, since the card already says so, and give the photo scan's back button the same 48 dp size and 16 dp inset as every other
- set furigana right on top of their kanji, and keep two readings on one line apart, such as しょう over 商 and ひん over 品, which ran into each other
- line up bullet and numbered meanings on one keyline, so Jitendex and JMdict entries in one list start their meanings at the same place
- space the pitch line 8 dp under the word and 16 dp above its chips, keep each arrow in a word's deinflection steps with the step it points at, and show the forms table's ＊ beside its spelling
- keep the chosen word's thumb inside the capsule of words when the words scroll, fade the capsule's end while more words sit past it, and drop the dictionary badges from the full entry's top bar, which every entry already names
- lay out Jitendex entries as Jitendex numbers them: the senses of a second group go on at ③ instead of starting over at 1, its tags and a restriction such as 〔配る only〕 sit on one row of pills, a sense with a single list of meanings reads on one line, and the forms table shows its marks under the right spellings
- line up "Add a note" with the text above it
- open a link in a full entry, such as the → 文字通り that 文字どおり redirects to, on the same page, with back returning to the word before; the lens and the reader ignored the tap
- mark only a link's own words as the link, not the text before it on the line, and show links as semibold mint words instead of underlined ones
- keep the capsule of words to choose between round at its right end when the words run past the screen, and drop the white ring around the chosen word

## [2.0.0-rc.15] - 2026-12-12

### Changed

- make the lens's study button easy to read: off it is 読 on an opaque white button, and on it grows into an ink pill that reads 読 Study. The lens's close button and line count are opaque too, so they no longer blur into the page
- show the words to choose between for one tap as a single opaque capsule, with an ink thumb that springs to the word you pick
- show a word's grammar on the scan card as you meet it in the word: the kana a verb's ending moves through, such as ら り る れ ろ for 怒る and only る for 食べる, the する and の forms a noun takes, such as 合成する and 合成の, and を for a word that takes an object or が for one that takes none

### Fixed

- keep part-of-speech labels such as "noun suru transitive no-adj" and "1-dan transitive" out of the scan card's meanings and out of the inflection ladder, which read "was made to 1-dan transitive to eat" for 食べさせられた
- count a Jitendex sense as one line on the scan card, so 合成 shows composition, synthesis as sense 1 and composite photo as sense 2, instead of synthesis as a sense of its own

## [2.0.0-rc.14] - 2026-12-12

### Changed

- open a word's full entry without building every sense at once, so entries with dozens of senses such as か and 掛ける open straight away
- lay out full entries by what each part is: part of speech and usage labels as colored pills, numbered senses on mint coins with their glosses on one line, notes on a small sun card, examples on lilac cards with the keyword marked, and cross-references as linked cards; example footnote numbers are gone
- replace the `Entry // 2 dictionaries` style labels with real UI: section titles carry their count in a mint bubble, each dictionary has its own shape and color, a deinflected word shows its steps as pills joined by arrows, the candidate counter is a row of page dots, file names, sizes, and licences sit on pills, the lens shows a pulsing dot while it reads, and on and kun readings are marked 音 and 訓
- make the lens's study marks easy to see on any page: furigana print over only the kanji they read, such as た over 食 in 食べた, outlined in white on light pages and in black on dark ones, and unknown words get a bold sky-blue marker with a solid underline instead of a faint dashed line

### Fixed

- set Japanese example sentences in full entries as one line of text with furigana over the kanji, instead of splitting them with a space after every kanji and dropping the readings
- keep a word from listing the same entry twice, which crashed the full entry

## [2.0.0-rc.13] - 2026-12-12

### Changed

- turn the tab bar into a floating card: the selected tab sits on a mint pill and stretches its name out beside the icon, so the other tabs squeeze in. The pill's front edge runs ahead and its back edge lags, and the card squashes while the pill is stretched
- darken the page under the lens while it is read: a translucent veil fades in, heaviest at the top and bottom and light over the text in the middle, and the lens's buttons and cards cast a soft shadow, so they stand apart from a white page

## [2.0.0-rc.12] - 2026-12-12

### Changed

- nest the inflection ladder on the scan card: the word on the page is the outer box with its meaning, and each rule, under an arrow, opens one box further in, down to the dictionary form

## [2.0.0-rc.11] - 2026-12-12

### Changed

- show how an inflected word was built on the scan card as a ladder: the dictionary form, then one row per rule with the ending it added and what the word means at that step, down to the word on the page. 食べさせられた reads 食べる eat, 食べさせる make (someone) eat, 食べさせられる be made to eat, 食べさせられた was made to eat
- show the first two senses on the scan card as numbered lines with the lead gloss in bold, and count the rest, instead of one three-line paragraph

## [2.0.0-rc.10] - 2026-12-11

### Added

- make the app feel tactile: buttons, pills, tiles, and tabs squash when pressed and stretch back when let go, with a tick for each
- bring the cat to life: it follows your finger with its eyes and head, flicks an ear now and then, wears a scarf, blossom, bow, or leaf for the season, and purrs with floating hearts when you tap it. Tap it five times in a row and it says にゃ. A sleeping cat breathes out small z's
- stamp a known word like a hanko seal, with a spray of ink, and send a paper plane off when a word goes to Anki
- stretch the tab bar's blob between tabs like jelly, and hop the selected icon
- drop the home tiles in like stickers, spin the counts on slot reels, and turn the date into a holographic sticker that shines as the phone tilts
- leave a paw, sparkle, heart, or flower where you tap an empty part of the home screen
- walk paw prints across the screen while something loads, instead of a spinner

### Changed

- read a page about 2.5 times as fast. The lens highlights every line as soon as it finds them, then reads their text on up to four threads, and a tap on a line not read yet reads that line next
- look for lines at half size by default. Settings › Scanning › Text detection switches to Fine for full size
- show every line's highlight at once, without the line-by-line fade
- recognize only the characters Japanese text uses, so the OCR no longer reads a Chinese-only look-alike, and the APK is about 4.6 MB smaller
- resize and normalize the page inside the OCR models instead of in Kotlin

## [2.0.0-rc.9] - 2026-12-11

### Fixed

- stop the app from running out of memory when it scans a dense page. A lookup inflated a 4 MiB glossary block for each entry it considered, and a long line inflated hundreds of megabytes. Glossaries now live in 64 KiB blocks, and the app rewrites an existing database in the background on its next start, in about six seconds for Jitendex
- stop a crash when OCR sorts many lines on a dense page
- read Jiten frequency ranks that name a reading, about three quarters of the list. 175,000 more Jitendex words now show a rank and sort by it
- rank words by the frequency lists in their set order, and skip a disabled list

### Changed

- look up words much faster. On Jitendex, a long line segments in about 15 ms instead of 750 ms, and a tap answers in about 2 ms instead of 760 ms. A tap costs one database query, glossaries are read only for the entries shown, and lines and words already seen answer from memory
- read a dense page with far less memory. OCR allocated 0.5 to 1.7 GB of short-lived floats per page, and now reuses its buffers and allocates under 1 MB
- keep lookups and searches working while a dictionary imports or is removed
- slide over the lens and its study-mode furigana without redrawing the whole screen on each frame
- store parts of speech and frequency ranks when a dictionary imports, so a first tap parses less JSON. The app fills them in for dictionaries already imported, in the background on its next start
- decode dictionary images at screen size
- start faster after install with a Baseline Profile

## [2.0.0-rc.8] - 2026-12-11

### Changed

- open the screen lens from the assistant gesture instead of a Quick Settings tile. Set Jisho Lens as the digital assistant once, then swipe from a bottom corner or hold the power button in any app. Android hands over its screenshot, so there is no consent dialog, no sharing notification or status bar chip, and no "The screen was not captured" error
- show the digital assistant in Settings and on the home screen, which opens the assistant setting in one tap
- say when the assistant cannot see the screen, with Allow
- slide a finger over a line to select words as you go, like hovering in Yomitan. A loupe shows the text under the finger, the card keeps the last word while the next one loads, and only the word you lift on counts as a lookup
- tap any character of a word to look it up, not only its first character. Helper verbs such as くださる and しまう answer for themselves, and そう stays with the word before it, so 遅れそう finds 遅れる
- join a sentence that wraps across rows into one line, and drop furigana above it, so a lookup and its Anki sentence see the whole sentence. Headings stay apart from smaller text, and vertical columns join right to left
- speak and send to Anki the sentence around the word instead of the whole line
- read Japanese with PaddleOCR PP-OCRv5 mobile instead of ML Kit. Vertical text reads better, for example 吾輩は猫である instead of 口罪は推である, and each character still gets its own box for taps. The models add about 21 MB to the APK

### Fixed

- a long reading no longer hides the headword on the word card

### Removed

- the Screen lens tile, screen sharing, and its notification
- Rescan in the lens. Call the assistant again to read a new page

## [2.0.0-rc.7] - 2026-12-10

### Changed

- read the screen with screen sharing instead of an accessibility service. The lens needs no accessibility grant, no restricted settings step, and no Play declaration. Android asks to share the screen the first time after each unlock, and sharing ends when the phone locks
- read every app with OCR, with one box per character for taps, and read small UI text again at twice the size
- add the Screen lens tile from the Scan screen in one tap on Android 13 and later
- show screen sharing in Settings, with a Stop action, and in a notification with Read screen and Stop
- give the app its own look: warm paper and white cards, six hues that each mark one thing, the Allo typeface, ink pills for main actions, mono labels for counts and meta, and a line-drawn cat that peeks over the entry and fills empty, loading, and error states
- rebuild the lens: the page flashes once as it freezes, a beam sweeps it while it is read, lines fade in from the top, and the selection springs from word to word. Study mode underlines unknown words with dots
- rebuild the entry sheet: the deinflection and candidate position in a mono line, a bold headword, pitch dots in the pattern's color, JLPT and pattern chips, the frequency rank, Add to Anki that turns into In Anki, and a 済 mark that pops when you mark a word known. Drag the card down to close it or up to open the full entry
- open on a bento home screen with the screen lens state, known words, today's lookups, the camera and photo picker, and recent words
- keep the last 500 lookups on the device for the home screen
- load the OCR model and the tokenizer when screen sharing starts, so the first lens of a session is as fast as the rest
- a new app icon: the lens cat, with a themed monochrome layer
- let TalkBack read and activate each recognized line in the lens
- color the app with Project Sekai hues made pastel, with Miku teal as the one accent, on butter-cream paper. Switches and the theme picker turn teal when on, and the icon is teal
- make the look flatter and softer: no card shadows, rounder corners, more space, and bigger type and buttons
- grow the entry card into the full entry and shrink it back, in the lens and the reader. The back gesture shrinks the full entry toward the edge it starts from, and slides the entry card down before it closes
- long press the entry card to copy the word
- set Japanese headwords in Zen Maru Gothic. The font downloads once on first start, and headwords use the system font until it arrives
- restyle the Kanji screen: the character on a white card, readings as pills, and the numbers as small tiles with JLPT in lime
- restyle the Read screen: a large title with the file name and line count, bigger text, and the selected line in lilac
- replace the wide-screen rail with the tabs from the bottom bar
- give the tabs drawn kawaii icons: a cat-faced magnifier, a camera with ears, a cat reading a book, and a gear with a face. The selected one fills mint and smiles

### Fixed

- keep the screen-sharing dialog open when the tile is tapped again, instead of closing the lens

### Removed

- the Live reading accessibility service, its disclosure screen, swipe to scroll the app, and the Read the image button

## [2.0.0-rc.6] - 2026-11-15

### Changed

- open the lens faster from the Quick Settings tile: the shade closes while the dictionary list loads, the page is captured as soon as the shade has left, and Back is sent sooner on skins that ignore the close action
- let words be tapped while recognition is still looking for more text. A small spinner in the top bar shows it is working, and the Reading card no longer covers the page

### Fixed

- keep the open entry on its own line when recognition adds lines above it, instead of jumping to another line

## [2.0.0-rc.5] - 2026-11-15

### Fixed

- close the Quick Settings shade before the lens reads the screen, so the lens no longer reads the control center and reports no Japanese text. It waits until the shade has left, and sends Back where a skin ignores the close action
- recognize text apps do not expose in the accessibility tree, such as the body of a post in X. The lens now also runs OCR on its frozen screenshot and adds the lines the tree missed, and it reads `contentDescription` text
- stop asking for the accessibility permission after an update. The tile checks the stored setting instead of the list of bound services, which the system fills in late, and the trigger waits longer for the service to bind
- open the app, not the shade, when no dictionary is enabled

### Changed

- show the words from the accessibility tree at once and add the OCR-only lines when recognition finishes
- mention in the live reading disclosure that a screenshot is taken each time the lens opens, and explain Allow restricted settings for apps installed outside the Play Store

## [2.0.0-rc.4] - 2026-11-14

### Added

- add Rebuild search index to a dictionary's menu. It rebuilds the English search from the glossaries already on the device, so a dictionary imported before the search fixes needs no re-download

### Changed

- freeze the screen when the lens opens, like Google Lens: the tile takes one screenshot, dims it, and draws the words on it. Taps select words only, and Close returns to the app. Where the device cannot take a screenshot, the lens stays live
- open the lens straight from the Quick Settings tile on Android 12 and later, without flashing the Jisho Lens app

### Fixed

- show the senses of entries that have a single part-of-speech group, such as 皮, which rendered empty
- rank English search by the sense that matches the query, and leave example sentences out of the index, so apple leads with 林檎

## [2.0.0-rc.3] - 2026-11-14

### Fixed

- keep Kuromoji's package name through R8. The release build renamed it, the tokenizer could not find its dictionary, and it fell back to one token per character, so compounds such as 縦型 and 時間 ranked below their first character
- place the lens buttons and the entry sheet inside the status bar and the navigation bar. An accessibility overlay receives no system insets, so the buttons sat on top of the clock and the app's bottom bar
- drop ruby readings and tooltip titles from the one-paragraph gloss, and stop splitting Japanese sentences with spaces, so an example reads 読書の時間 instead of 読どく書しょの時じ間かん

### Changed

- dim the page while an entry is open, with a gradient behind the buttons and the actions, like Google Lens
- highlight each line with a soft fill instead of an underline. Only the active word, or the active line when it has no word, gets a border

## [2.0.0-rc.2] - 2026-11-14

### Changed

- bundle the Japanese text model in the APK instead of downloading it through Google Play services, so image scanning works on a sideload
- ship native code for `arm64-v8a` only, which keeps the APK small now that it carries the OCR model

## [2.0.0-rc.1] - 2026-11-14

### Added

* add the native Kotlin and Jetpack Compose app under `app/`
* import Yomitan dictionaries, with tags, media, frequency data, and deinflected lookup
* add search, scan, dictionary management, sharing, and process-text lookup
* redesign the app on Material 3 Expressive: spring motion, shape morphing, emphasized type, flexible app bars, segmented lists and a loading indicator that waits 200 ms
* open on Look up, with Scan, Read, and Settings beside it; the navigation bar becomes a rail from 840 dp
* add recent searches, search as you type, and a wallpaper-colors switch
* use `com.elianiva` as the stable application ID and `com.elianiva.preview` for previews
* read the screen live from a Quick Settings tile with one accessibility grant: Japanese text highlights in place, a results sheet slides up, a vertical swipe scrolls the app, and ML Kit OCR reads images through an accessibility screenshot
* draw the pitch accent contour from a dictionary's `pitch` metadata, with the pattern named
* rank scan candidates and their entries by imported frequency data
* mark words as known, with a filled check on the entry the lens already knows
* mine a word into an Anki note through AnkiDroid's `ACTION_SEND` contract, with the sentence, the pitch, and a share-sheet fallback
* browse a Yomitan dictionary catalogue grouped into terms, kanji, frequency, pitch, and names or specialised entries, each with its licence and terms
* download a four-entry starter set (Jitendex, KANJIDIC, Jiten, Wadoku pitch) or any entry whose publisher allows it in one tap, and point the rest at the publisher page for a manual import
* label imported dictionary rows with the kind of data they provide
* open a kanji detail screen from any entry headword, with KANJIDIC readings, meanings, grade, JLPT level, frequency, stroke count, radical, and the words that use it
* turn a deinflected entry into a plain-English chain of rules and the phrase it produces, such as "was made to eat"
* save a note or mnemonic on a headword, stored on the device
* speak a headword, or the selected lens sentence, with the device's Japanese text-to-speech voice
* show furigana over every word in the live lens, tint unknown words, and show page coverage
* read `.txt`, `.srt`, and `.vtt` files from the system file picker as tappable lines with the same candidates and entry sheet as the lens

### Fixed

* restore the original Jisho Lens launcher icon as an adaptive icon, with a monochrome layer for themed icons
* segment with Kuromoji instead of one greedy longest match, so words inside a phrase, script changes, okurigana, compounds, and words that only appear conjugated stay searchable
* offer every overlapping word at a tap, including the conjugated phrase and the shorter headwords inside it
* read Jitendex part-of-speech codes from the glossary, so suru nouns and na-adjectives deinflect on an already imported database
* answer a surface longer than any headword with the entries of the words inside it

### Notes

* components: parts that live outside the APK register with `ComponentManager`, which downloads them when the app opens and reports progress in a pill above the navigation bar; no component is registered today, because the Japanese text model ships in the APK: a sideloaded app cannot rely on Google Play services to install it
* Material 3 Expressive comes from `material3` 1.5.0-rc01, which needs Compose 1.12, compileSdk 37 and AGP 9.1. Stable material3 1.4.0 has no Expressive APIs
* live reading uses an accessibility overlay, not MediaProjection. There is no screen-share consent per lookup and no capture notification. The lens skips password fields, closes after ten idle minutes or when the screen turns off, and image OCR needs Android 11
* Google Play requires an AccessibilityService declaration for live reading; the app shows the disclosure before the system grant and declares `isAccessibilityTool=false` because it is a language-learning aid
* Jitendex and JMdict in Yomitan format ship no `term_meta` banks, so the pitch contour and the frequency ranking show up with the frequency and pitch dictionaries from the catalogue
* the Anki action uses AnkiDroid's documented `ACTION_SEND` contract, because its Instant-Add library is LGPL-3.0 and this app is MIT
* the 1.x app and its `jmdict.db` database are not compatible with the native app
* notes and speech stay on the device. A device without an offline Japanese voice shows no speak control
* the reader opens plain text, SubRip, and WebVTT only. EPUB is a follow-up
* the file reader uses the system file picker and speech uses the installed engine, so these additions need no new permission

## 1.1.0 (2023-10-08)


### Features

* add FTS index ([7054644](https://github.com/elianiva/jisho-lens/commit/7054644fe52895b5eec1e844b2a5474ebfe1e5d4))
* add initial version of db generator ([92c86a5](https://github.com/elianiva/jisho-lens/commit/92c86a55d9b4cbd5c70b2fcf23d8a0a62465bb1c))
* add reading order ([a9f3353](https://github.com/elianiva/jisho-lens/commit/a9f335397364b75bb11162f3a2622b9dc4db17b0))
* better sorting rule ([dcf6469](https://github.com/elianiva/jisho-lens/commit/dcf6469eba047037a2bacd45fa182952f4f08091))
* change blendmode for better accesibility ([a1939aa](https://github.com/elianiva/jisho-lens/commit/a1939aafadd016de3030ed97bc44e9d7cab37191))
* disallow fuzzy search with a single kana ([eb95071](https://github.com/elianiva/jisho-lens/commit/eb95071fb3df4ad52438385ecef6abc27a4c714a))
* don't expand pos entity ([e1d2d5a](https://github.com/elianiva/jisho-lens/commit/e1d2d5ab175c4525fe17e67eabc5e82ad82c8f97))
* initial release ([4126f60](https://github.com/elianiva/jisho-lens/commit/4126f608fc93c8de757c8df5d1dc33fd4cb8921f))
* lemmatise the words ([54522fc](https://github.com/elianiva/jisho-lens/commit/54522fc89bb15f5a752a60956c54a83e580dd195))
* use custom sqlite with icu support ([f9cc21b](https://github.com/elianiva/jisho-lens/commit/f9cc21bebf13175390ae88f9b0f6ebada1a8f95d))
* use fts for reading and kanji ([cfc78ea](https://github.com/elianiva/jisho-lens/commit/cfc78ea9573a28afe9cd1745eb0bd332023c9f03))


### Bug Fixes

* also apply fuzzy filter on lens page ([22b4177](https://github.com/elianiva/jisho-lens/commit/22b4177b56e7fc629beebbc79e28f555b690f16e))
* ask for permission on android 13 ([0c5edf8](https://github.com/elianiva/jisho-lens/commit/0c5edf802903f86e10727109275d9a3807a515d2))
* incorrect join causing incomplete results ([041b688](https://github.com/elianiva/jisho-lens/commit/041b6882b0fc6a17a7021d365c7ea6a9663bc386))
* incorrect sorting behaviour ([8e91e36](https://github.com/elianiva/jisho-lens/commit/8e91e365d1e78044e64b011fa4a317d934768019))
* incorrect warning condition ([efa646d](https://github.com/elianiva/jisho-lens/commit/efa646dac8d5f834e7a33e6355b30908d90e776f))
* remove fetch duration after resetting ([9e64e23](https://github.com/elianiva/jisho-lens/commit/9e64e23d6ae72648a72656683d478f22c2c6a41e))
* set max chars from entities to 0 ([0a6d5c6](https://github.com/elianiva/jisho-lens/commit/0a6d5c69599cdd0569edccc774799960c6ab573f))
* wrong regex ([8b87a85](https://github.com/elianiva/jisho-lens/commit/8b87a85a7455ee7f5fbf2e8d07c86d673f02f77b))
