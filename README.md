<p align="center">
  <img src="artwork/tramwatcher.svg" alt="" width="96">
</p>

<h1 align="center">Tramwatcher</h1>

<p align="center">
  Tramwatcher shows live predictions and scheduled departures for trams, buses, and trolleybuses in Yekaterinburg. It runs on Android and Linux and is built with Kotlin and Compose Multiplatform.
</p>

## Install

Choose the package for your device from [GitHub Releases](https://github.com/netsuileo/tramwatcher/releases). The Debian and Arch packages include a Java runtime. The standalone Linux JAR requires Java 27 or newer with desktop support.

| Platform | Download | Installation |
| --- | --- | --- |
| Android 7.0 or newer | `.apk` | Open the APK and allow installation from your browser or file manager if prompted. |
| Debian / Ubuntu (amd64) | `.deb` | `sudo apt install ./tramwatcher*.deb` |
| Arch Linux (x86_64) | `.pkg.tar.zst` | `sudo pacman -U ./tramwatcher-*.pkg.tar.zst` |
| Linux (x86_64) with Java 27+ | `.jar` | `java -jar tramwatcher-linux-x64-*-release.jar` |

## Using Tramwatcher

- Search by stop name. Stops with the same name can serve different directions. Check the ID, compass direction, and arrow before choosing one.
- Tap the star to save a stop. Favorites are grouped into trams and buses. Trolleybus routes appear under the bus icon but keep their own labels in the departure list.
- **Live predictions** show the minutes remaining and the expected time in Yekaterinburg. Check the last update time or tap refresh to get a new estimate. If refresh fails, the previous estimates stay visible with a warning. The minutes do not count down automatically.
- Tap a live prediction to see the stops for that journey. Or tap the route numbers above the predictions to expand the list and choose a route. Tap any stop along the route to open its departures.
- **Scheduled departures** covers the next 24 hours, with a **Tomorrow** heading for departures after midnight in Yekaterinburg. Only explicit departure times are shown, not service intervals.

| Favorites | Tram departures | Bus departures |
| --- | --- | --- |
| ![Favorite stops grouped by transport](screenshots/favorites.jpg) | ![Tram departures at Оперный театр](screenshots/tram.jpg) | ![Bus departures at Академика Вонсовского](screenshots/bus.jpg) |

## Data source and license

Transit data comes from the [Yekaterinburg transport portal](https://маршрут.екатеринбург.рф/). The desktop app permits fetching the portal's missing intermediate certificate from its issuer. Android bundles the intermediate for the portal hostname. Both platforms retain TLS verification.

Tramwatcher's source code is available under the [MIT License](LICENSE).
