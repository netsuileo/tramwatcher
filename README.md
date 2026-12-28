# Tramwatcher

A Compose Multiplatform app for finding tram stops on Android and Linux. Stop search, arrival predictions, and timetables currently use sample data.

## Build and run

Use JDK 27 and Android SDK Platform 36.1 with Build Tools 36.1.0. Set `ANDROID_HOME` to your SDK directory or set `sdk.dir` in `local.properties`.

```sh
./gradlew :desktopApp:run
./gradlew :androidApp:assembleDebug
```
