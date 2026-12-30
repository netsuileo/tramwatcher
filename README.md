# Tramwatcher

![Application Icon](artwork/tramwatcher.svg)
Tramwatcher shows live predictions and scheduled departures for trams, buses, and trolleybuses in Yekaterinburg. It runs on Android and Linux and is built with Kotlin and Compose Multiplatform.

## Install

Choose the package for your device from [GitHub Releases](https://github.com/netsuileo/tramwatcher/releases). The Debian and Arch packages include a Java runtime. The standalone Linux JAR requires Java 27 or newer with desktop support.

| Platform | Download | Installation |
| --- | --- | --- |
| Android 7.0 or newer | `.apk` | Open the APK and allow installation from your browser or file manager if prompted. |
| Debian / Ubuntu (amd64) | `.deb` | `sudo apt install ./tramwatcher*.deb` |
| Arch Linux (x86_64) | `.pkg.tar.zst` | `sudo pacman -U ./tramwatcher-*.pkg.tar.zst` |
| Linux (x86_64) with Java 27+ | `.jar` | `java -jar tramwatcher-linux-x64-*-release.jar` |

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

The signed APK is `android/build/outputs/apk/release/android-release.apk`. Without `TRAMWATCHER_STORE_PASSWORD`, Gradle builds an unsigned release instead. Keep a secure backup of the release key and passwords; updates must use the same signing identity.

Android cannot install a production-signed update over a debug-signed build of the same app. Uninstalling the old build removes its local favorites and cache.

### Linux packages

The desktop release tasks use ProGuard to remove unused code. Use a JDK 27 distribution that includes `jmods/`, such as Amazon Corretto 27. To build the standalone JAR on Linux, run:

```sh
./gradlew :desktop:packageReleaseUberJarForCurrentOS
```

The JAR is written to `desktop/build/compose/jars/` and includes native libraries for the build machine's platform, but no Java runtime.

On Debian or Ubuntu, install `fakeroot` and `dpkg-dev`, then run:

```sh
./gradlew :desktop:packageReleaseDeb
```

The Debian package is written to `desktop/build/compose/binaries/main-release/deb/`.

On Arch Linux, install `base-devel` and run the following as a regular user:

```sh
./gradlew :desktop:createReleaseDistributable
(cd desktop/arch && makepkg --clean)
```

The Arch package is written to `desktop/arch/`. Its `PKGBUILD` uses the locally built Compose application image.

## Data source and license

Transit data comes from the [Yekaterinburg transport portal](https://маршрут.екатеринбург.рф/). The desktop app permits fetching the portal's missing intermediate certificate from its issuer. Android bundles the intermediate for the portal hostname. Both platforms retain TLS verification.

Tramwatcher's source code is available under the [MIT License](LICENSE).
