# Releasing

1. In `CHANGELOG.md`, move the notes from `## [Unreleased]` to a section such as `## [1.2.3] - 2026-01-31`. The GitHub release shows this section.
2. Set the default version in `apps/android/build.gradle.kts` to the same number.
3. Merge to `master` and wait for CI to pass.
4. Tag that commit and push the tag:

   ```sh
   git tag v1.2.3
   git push origin v1.2.3
   ```

**Pushing a `v*` tag publishes a signed release.** To retry a release that failed after CI passed, run the Release workflow by hand on the tag.

## What the workflow does

Pushing a tag such as `v1.2.3`, or `v2.0.0-rc.1` for a release candidate, runs `.github/workflows/release.yml`. It waits for the CI run on the tagged commit, builds the signed stable release with the tag as `versionName` and checks that the APK reports that version. At the same time, a macOS runner builds the desktop app with `apps/desktop/bundle.sh`. The workflow then publishes `jisho-lens-1.2.3.apk`, `jisho-lens-1.2.3.aab`, `jisho-lens-1.2.3-macos-arm64.zip`, and `SHA256SUMS.txt` as a GitHub release. The desktop app has an ad hoc signature, because the repository has no Developer ID. A release candidate is published as a GitHub pre-release. The release notes are the `## [version]` section of `CHANGELOG.md`, or GitHub's generated notes when there is none. The version code is `(major * 10000 + minor * 100 + patch) * 100` plus the release candidate number, or 99 for a final release, so `v1.2.3` has code `1020399` and `v1.2.3-rc.1` has code `1020301`.

Signing reads four repository secrets, and the release stops before building if one is missing:

- `ANDROID_KEYSTORE_BASE64`: the release keystore, base64-encoded.
- `ANDROID_KEYSTORE_PASSWORD`: the keystore password.
- `ANDROID_KEY_ALIAS`: the key alias inside the keystore.
- `ANDROID_KEY_PASSWORD`: the key password.

A local build without them produces an unsigned release, which is what `:app:assembleStableRelease` has always done.

## Preview builds

`.github/workflows/preview.yml` builds the preview app on demand and puts the APK on the [preview release](https://github.com/elianiva/jisho-lens/releases/tag/preview). It is signed with a debug key, and installs beside the stable app.

## Website

A push to `master` that changes `website/` deploys it to [lens.elianiva.com](https://lens.elianiva.com). The job needs the `CLOUDFLARE_API_TOKEN` and `CLOUDFLARE_ACCOUNT_ID` secrets, and only the repository owner can start it.
