# Cirra 0.1.0 test record

Local build on 26 December 2026, JDK 21 and Gradle 8.11.1. Robolectric modelled Android 9, 14 and 15. The captures cover two phone sizes and a tablet. See [device checks](DEVICE-QA.md) for remaining hardware verification.

| Suite | Test | Result |
| --- | --- | --- |
| PlatformTest | widgetAndNotification | Pass |
| PlatformTest | gpsFix | Pass |
| PlatformTest | noLocationProviders | Pass |
| RenderTest | legacy | Pass |
| RenderTest | tablet | Pass |
| RenderTest | phone | Pass |
| RenderTest | compact | Pass |
| RenderTest | deniedLocation | Pass |
| WeatherTest | cityResults | Pass |
| WeatherTest | conversions | Pass |
| WeatherTest | localForecast | Pass |
| WeatherTest | radarGeometryAndTimes | Pass |
| WeatherTest | providerFailuresAreIsolated | Pass |
| WeatherTest | skies | Pass |
| WeatherTest | partialData | Pass |
| WeatherTest | alertsAndAir | Pass |

Live HTTP smoke checks also returned successful responses for forecasts in Mumbai, Sydney, Seattle and Oslo, city lookup, US AQI, the US alerts endpoint, radar metadata, a radar tile, a coverage tile and an OpenStreetMap tile. Those checks ran from the build environment. The Android tests use recorded responses and simulated system services.
