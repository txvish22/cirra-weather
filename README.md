# Cirra

A native Android weather app by **txvish22**. Kotlin, Jetpack Compose, Android 8.0 and later.

<p>
  <img src="docs/Mumbai.png" width="31%" alt="Mumbai daytime forecast">
  <img src="docs/Sydney.png" width="31%" alt="Sydney overnight drizzle">
  <img src="docs/Seattle.png" width="35%" alt="Seattle on a tablet">
</p>

Screens captured from the Compose UI with Robolectric using recorded provider responses. The landscape illustrates weather and light, independent of the city's geography.

## Install

Open a signed Cirra APK on Android and follow Package Installer. If required, allow installation from the app that opened the file, then turn that permission off. Compare the file's SHA-256 with the checksum supplied alongside the build. Different signing certificates require uninstalling the previous build, which clears saved places.

The first lookup requires a connection. Search for a city or tap **Use current location**. Approximate location is supported. A device without location services can use manual search.

- Open **Locations** to add, switch or remove places. Tap the indicators under the city to cycle.
- Swipe the hourly strip for the next 48 hours. Each daily row expands to show its date, conditions, sunrise and sunset.
- Open **Precipitation radar** below the ten-day view. Drag the map, zoom with the buttons and scrub recent observations. RainViewer coverage varies by region. The map needs a connection.
- **Settings** controls Celsius or Fahrenheit, manual updates and optional notifications. Time labels follow the selected city. Wind uses km/h and pressure uses hPa.
- Add **Cirra • Conditions** from the Android widget picker. The widget, notification and hourly worker follow the most recently selected place. The other forecasts refresh on selection. Background scheduling depends on network access and Android power management.

## Reliability and privacy

Cirra stores one successful forecast per saved place in private app preferences. A failed update leaves the previous forecast available with its timestamp. Unavailable readings show a dash. Missing air quality or warnings do not prevent a forecast from loading.

The location request runs in the foreground. Cirra rounds device coordinates to two decimals. It reuses the last selected coordinates during background refreshes and does not request background location. Search text goes to Open-Meteo geocoding. Weather and air quality use Open-Meteo. US warnings use the National Weather Service. Map providers receive tile requests. No account, analytics SDK or embedded API key.

Official warnings are limited to NWS service areas. The app polls at refresh and can miss short-lived warnings. Do not rely on Cirra for emergency alerts. The radar is observational and does not predict where precipitation will move next.

## Build and test

Use JDK 21, Android SDK platform 36 and build tools 35.0.0. Set ANDROID_HOME or use Android Studio's SDK configuration. The Gradle wrapper pins the build toolchain. On Windows use gradlew.bat.

```sh
./gradlew testDebugUnitTest lintDebug
./gradlew assembleDebug assembleRelease
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The release variant produces an unsigned APK under app/build/outputs/apk/release. Keep private signing material outside the repository. Unit and native graphics test reports appear under app/build/reports. Render tests regenerate PNGs under app/build/screens. Tests use isolated provider captures in app/src/test/resources.

## GitHub Actions

The Android workflow builds and checks pushes to main and pull requests. It uploads test reports, screenshots and a debug APK. A version tag such as v0.1.0 also runs the release job after verification. Configure repository secrets before pushing a tag.

| Secret | Value |
| --- | --- |
| CIRRA_KEYSTORE_BASE64 | Base64-encoded private release keystore |
| CIRRA_KEYSTORE_PASSWORD | Password for both the store and key |
| CIRRA_KEY_ALIAS | Signing key alias |

Use a backed-up release key for all public updates. Increment versionCode and versionName before the next tag. The workflow verifies the signature and publishes Cirra.apk and its checksum. There is no unsigned or debug fallback for release tags.

## Project guide

| Kotlin file | Responsibility |
| --- | --- |
| MainActivity | Activity, lifecycle, permission-aware location and state holder |
| Store and Weather | HTTPS, provider adapters, local cache and forecast models |
| Cirra and Forecast | Navigation, preferences, search, forecast and readings |
| Sky | Landscape textures, frost, precipitation and light |
| Radar | Web Mercator projection, observations, tile cache and gestures |
| Updates | WorkManager, widget and notification channels |

## Licensing

Source code is [MIT licensed](LICENSE). See [data sources and notices](NOTICE.md) for Open-Meteo, CAMS, GeoNames, NOAA/NWS, RainViewer and OpenStreetMap. The free API configuration is intended for non-commercial use. Check service terms and capacity before public distribution at scale.

## Verification status

See the [test record](docs/TESTS.md) and [remaining device checks](docs/DEVICE-QA.md). The initial direct-download build uses a preview certificate. Keep a separate long-term signing key for public releases. A build signed with a new certificate will require a fresh install.
