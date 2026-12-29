# Tramwatcher

A Compose Multiplatform app for finding tram stops on Android and Linux. Stop search, arrival predictions, and timetables currently use sample data.

## Build and run

The build uses JDK 27 and targets Java 27 bytecode. The desktop app requires a Java 27 or newer runtime. The Android build converts the class files to DEX.

The Android app targets API 35 and has a minimum SDK of API 24. To build it, use JDK 27 and Android SDK Platform 36 with Build Tools 36.0.0. Set `ANDROID_HOME` to your SDK directory or set `sdk.dir` in `local.properties`.

```sh
./gradlew :desktopApp:run
./gradlew :androidApp:assembleDebug
```
