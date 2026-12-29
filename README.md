# Tramwatcher

Tramwatcher shows live predictions and scheduled departures for trams, buses, and trolleybuses in Yekaterinburg. It runs on Android and Linux and is built with Kotlin and Compose Multiplatform.

## Install

Choose the package for your device from [GitHub Releases](https://github.com/netsuileo/tramwatcher/releases). The Linux packages include a Java runtime.

| Platform | Download | Installation |
| --- | --- | --- |
| Android 7.0 or newer | `.apk` | Open the APK and allow installation from your browser or file manager if prompted. |
| Debian / Ubuntu (amd64) | `.deb` | `sudo apt install ./tramwatcher*.deb` |
| Arch Linux (x86_64) | `.pkg.tar.zst` | `sudo pacman -U ./tramwatcher-*.pkg.tar.zst` |

Run the Linux command in a directory containing only the version you want to install. Launch **Tramwatcher** from the applications menu.

## Using Tramwatcher

- Search by name or stop ID. Stops with the same name can serve different directions. Check the ID, compass direction, and arrow before choosing one.
- Tap the star to save a stop. Favorites are grouped into trams and buses. Trolleybus routes appear under the bus icon but keep their own labels in the departure list.
- **Live predictions** show the minutes remaining and the expected time in Yekaterinburg. Tap refresh to get a new estimate. The minutes do not count down automatically.
- **Scheduled departures** covers the next 24 hours, including overnight services. Only explicit departure times are shown, not service intervals.

The app downloads the stop catalog once and searches it locally. It caches the catalog, routes, and complete daily timetables on disk for 24 hours. Refresh reuses valid entries and retries missing or incomplete timetables. Live predictions always require a connection. Favorites are stored separately and do not expire.

| Favorites | Tram departures | Bus departures |
| --- | --- | --- |
| ![Favorite stops grouped by transport](screenshots/favorites.jpg) | ![Tram departures at Оперный театр](screenshots/tram.jpg) | ![Bus departures at Академика Вонсовского](screenshots/bus.jpg) |

## Build from source

Use JDK 27 and the included Gradle wrapper. For Android, install Android SDK Platform 36 and Build Tools 36.0.0. Set `ANDROID_HOME` or specify `sdk.dir` in `local.properties`.

```sh
./gradlew :desktop:run
./gradlew :android:assembleDebug
./gradlew spotlessCheck :shared:jvmTest
```

Run `./gradlew spotlessApply` to apply the project's Kotlin formatting rules.

### Android release signing

Gradle looks for `tramwatcher-release.jks` in the repository root and the alias `tramwatcher`. Set `TRAMWATCHER_KEYSTORE` or `TRAMWATCHER_KEY_ALIAS` to override those defaults. If the private key has a different password, also set `TRAMWATCHER_KEY_PASSWORD`.

For a local signed build, run this in Bash. The password stays out of shell history and is scoped to the subshell.

```bash
(
    read -rs -p 'Keystore password: ' TRAMWATCHER_STORE_PASSWORD
    echo
    export TRAMWATCHER_STORE_PASSWORD
    ./gradlew --no-daemon :android:assembleRelease
)
```

The signed APK is `android/build/outputs/apk/release/android-release.apk`. Without `TRAMWATCHER_STORE_PASSWORD`, Gradle builds an unsigned release instead. Never publish an unsigned or debug-signed APK. Keep a secure backup of the release key and passwords; updates must use the same signing identity.

Android cannot install a production-signed update over a debug-signed build of the same app. Uninstalling the old build removes its local favorites and cache.

### Linux packages

On Debian or Ubuntu, install `fakeroot` and `dpkg-dev`, then run:

```sh
./gradlew :desktop:packageDeb
```

The Debian package is written to `desktop/build/compose/binaries/main/deb/`.

On Arch Linux, install `base-devel` and run the following as a regular user:

```sh
./gradlew :desktop:createDistributable
(cd desktop/arch && makepkg --clean)
```

The Arch package is written to `desktop/arch/`. Its `PKGBUILD` uses the locally built Compose application image.

## Publishing a GitHub release

In **Settings → Secrets and variables → Actions**, add the following repository secrets:

| Secret | Value |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | Base64-encoded release keystore (required) |
| `ANDROID_STORE_PASSWORD` | Keystore password (required) |
| `ANDROID_KEY_ALIAS` | Only if the alias is not `tramwatcher` |
| `ANDROID_KEY_PASSWORD` | Only if different from the keystore password |

With the GitHub CLI authenticated, you can send the keystore directly to GitHub without printing its contents, and enter the password at the prompt:

```sh
base64 -w 0 tramwatcher-release.jks | gh secret set ANDROID_KEYSTORE_BASE64
gh secret set ANDROID_STORE_PASSWORD
```

Base64 is not encryption. Never commit the encoded value, keystore, or passwords. Only publish releases from trusted commits: the release build has access to the signing credentials.

1. Set `appVersion` in `gradle.properties` and increase `versionCode` in `android/build.gradle.kts` for each Android update.
2. Push the release commit, including the [release workflow](.github/workflows/release.yml), to GitHub.
3. Create and publish a GitHub release for that commit with the tag `v` followed by `appVersion` (for example, `v0.1.0`).
4. Check **Actions → Release packages**. Once the checks and builds pass, the workflow attaches the signed APK, `.deb`, and `.pkg.tar.zst` to that release. A tag push or a saved draft alone does not run it.

## Data source and license

Transit data comes from the [Yekaterinburg transport portal](https://маршрут.екатеринбург.рф/). The desktop launcher permits fetching the portal's missing intermediate certificate from its issuer. Android bundles the intermediate for the portal hostname. Both platforms retain TLS verification.

Tramwatcher's source code is available under the [MIT License](LICENSE).
