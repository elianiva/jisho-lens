# Jisho Lens

A dictionary core in Blood, an Android app in Kotlin and Compose over it, and an Astro site in `website/`. Read [docs/architecture.md](docs/architecture.md) for the layout, the lens, and the database, and [CONTRIBUTING.md](CONTRIBUTING.md) for the changelog and license rules.

## Build and test

- Compile while you edit: `./gradlew :app:compilePreviewDebugKotlin --console=plain -q`.
- Run one test class: `./gradlew :app:testPreviewDebugUnitTest --tests '*LensOverlayTest*' --console=plain`. `apps/android` holds `:app`.
- The core lives in `core/`, `ocr/`, and `bindings/`, written in [Blood](https://blood-lang.org). `tools/install-blood.sh` installs the compiler in `~/blood`. Run `~/blood/blood guide` for the language, which has changed since your training data.
- Check Blood code while you edit: `~/blood/blood check`. Test it: `ONNXRUNTIME_LIB=ocr/build/libonnxruntime.so ~/blood/blood test`. `.agents/setup` downloads what the tests need.
- Before a push, run those tests, then `./gradlew :bindings:test :app:testPreviewDebugUnitTest --console=plain`.
- After you change the core, run `bindings/build.sh host` for `:bindings:test`, or `bindings/build.sh android` for an APK, before Gradle. Each takes 1 to 3 minutes and up to 2 GB of memory. Gradle runs them too, but both together can exceed a small orb.
- Always name the flavor, `Preview` or `Stable`. `:app:compileDebugKotlin` is ambiguous and fails.
- Run one Gradle command at a time. Commands in a small orb share 3 GB. If a build ends with exit 137 or "daemon disappeared", it ran out of memory: run `./gradlew --stop`, then the same command again.

## Screenshots

- Render only the preview you changed. It takes about 30 seconds, and all of them take over 90:

  ```sh
  ./gradlew :app:testPreviewDebugUnitTest --tests '*PreviewScreenshotTest*ScanHomeReady*' -Proborazzi.test.record=true --console=plain
  ```

- `ScanHomeReady` is a function in `apps/android/src/debug/kotlin/com/elianiva/jisholens/previews/Previews.kt`. The image is `apps/android/build/screenshots/previews/ScanHomeReady.png`. Without `-Proborazzi.test.record=true`, the test passes and writes no image.
- Wait for the command to finish before you open the image.
- Most previews are 411 dp wide. When you change a layout, also check it at 360 dp, where earlier layouts broke.

## Emulator

Use previews for how a screen looks. Use the emulator for a cold start, onboarding, and permissions. It cannot open a dictionary, so lookups, the lens, and AnkiDroid cards need a phone. It has no hardware acceleration and takes 3 to 7 minutes to boot. `.agents/android-emulator.sh` builds and installs the app, taps, and takes screenshots. Read [.agents/android-emulator.md](.agents/android-emulator.md) first.

## Design

- For a new look, show 3 or 4 different versions and let the owner choose before you build one in the app. Skip this for a fix or a small adjustment.
- The look is flat, cute, and the app's own, not default Material. Leave out shadows on cards and outlines on buttons and furigana.
- Take spacing and corners from `ui/theme/Tokens.kt`. Write colors with `oklch()`, and check contrast with APCA, as `UnitContrastTest` does.
- Do not use yellow for highlights.
- Color themes come from Project Sekai units, but only hint at it. Do not show unit names, logos, or uniforms.
- Show data as chips, pills, or layout instead of text joined with separators such as `foo // bar`.

## Release

Pushing a `v*` tag publishes a signed release. Tag only when the owner asks, and follow [docs/releasing.md](docs/releasing.md).
