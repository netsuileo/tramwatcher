# Tramwatcher

A Compose Multiplatform app for finding tram stops on Android and Linux. Stop search uses the Yekaterinburg transport portal; arrival predictions and timetables still use sample data.

Tap the search bar and type a stop name. Results load after a 400 ms pause, or immediately when you press Enter or the keyboard’s Search action. Tap a star to toggle a favorite. Back closes search and returns to favorites. The app downloads the portal token on the first request and keeps it in memory until the app process exits.

The portal currently omits a GlobalSign intermediate certificate. The desktop launcher allows Java to fetch that specific issuer, and Android bundles the checksum-verified intermediate for the portal hostname only. If the portal changes issuers, review both configurations rather than disabling TLS verification.

## Build and run

The build uses JDK 27 and targets Java 27 bytecode. The desktop app requires a Java 27 or newer runtime. The Android build converts the class files to DEX.

The Android app targets API 35 and has a minimum SDK of API 24. To build it, use JDK 27 and Android SDK Platform 36 with Build Tools 36.0.0. Set `ANDROID_HOME` to your SDK directory or set `sdk.dir` in `local.properties`.

```sh
./gradlew :desktop:run
./gradlew :android:assembleDebug
```

## Code formatting

Spotless uses ktlint for Kotlin source and Gradle Kotlin scripts.

```sh
./gradlew spotlessCheck  # Check formatting without changing files
./gradlew spotlessApply  # Format files in place
```
