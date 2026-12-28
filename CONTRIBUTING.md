# Contributing to Jisho Lens

Thanks for helping. You can report a problem, fix a bug, or improve the tests
and docs.

## Choose how to contribute

- **You found a problem.** [Open an issue](https://github.com/elianiva/jisho-lens/issues/new/choose)
  with your app version, phone, and steps. For a misread page, attach a
  screenshot without private content.
- **You want to fix a bug.** Open a pull request, and link the issue if there
  is one. You do not need approval for a clear, contained fix.
- **You want to change how the app behaves.** Open an issue first, so we can
  agree on it before you spend time on the code.

## Set up the project

You need JDK 17 or later and Android SDK platform 37.2. If your JDK is newer,
Gradle downloads the Java 17 toolchain. Open the repository in Android Studio,
or use the command line:

```sh
./gradlew :app:installPreviewDebug
```

The preview app has the ID `com.elianiva.preview`, so it installs beside the
stable app, `com.elianiva`. Phones need a 64-bit ARM build. For an x86_64
emulator, add `-Pabis=arm64-v8a,x86_64`.

[docs/architecture.md](docs/architecture.md) explains the modules, the lens, and
the database.

## Run the checks

```sh
./gradlew :dictionary:test :ocr:test :app:testPreviewDebugUnitTest
./gradlew :app:lintStableRelease
```

These tests run on the JVM and need no device. CI runs them on every pull
request, except the `:ocr` tests, so run those yourself if you change `ocr/`.

### Screenshots

Every screen has a stateless `*Content` composable and a `@Preview` in
`apps/android/src/debug/`. A test renders each preview, so a new preview adds a
screenshot. Record them with:

```sh
./gradlew :app:testPreviewDebugUnitTest -Proborazzi.test.record=true
```

The images land in `apps/android/build/screenshots`. Attach the ones you changed to your
pull request.

### Website

The site is an Astro project in `website/` with its own npm packages:

```sh
cd website
npm ci
npm run dev
```

## Make a focused change

- Keep each pull request to one issue, and leave unrelated cleanup out.
- Add a test for behavior that users or other modules rely on. Tests must not
  need a device or the network.
- Add changes that users can see to `## [Unreleased]` in
  [`CHANGELOG.md`](CHANGELOG.md). Write what the user gets, not how the code
  works.
- If you add a library, a font, a model, or data, add its license to
  [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md). Do not commit a dictionary.
- Jisho Lens is under the MIT License. By contributing, you agree that your
  change can be distributed under it.

## Say which AI tools you used

If an AI tool helped, name it and say what it did. Review and understand
everything you submit. If you used none, write `AI agents: None`.

```text
AI agents:
- <tool or model>: <how it helped>
```

## Open a pull request

In the description, explain what changed and why, link the issue, and say
which checks you could not run. Add before and after screenshots for a visual
change.
