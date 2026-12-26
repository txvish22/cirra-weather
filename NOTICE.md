# Cirra data, images and libraries

The MIT license covers Cirra source code. Services, datasets, the Gradle wrapper and dependency artifacts retain their own terms.

| Source | Use and attribution |
| --- | --- |
| [Open-Meteo](https://open-meteo.com/) | Current model estimates, hourly and daily forecasts. Data under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Cirra rounds values, converts units, labels weather codes and draws temperature ranges. |
| [CAMS ENSEMBLE via Open-Meteo](https://open-meteo.com/en/docs/air-quality-api) | US AQI. Contains modified Copernicus Atmosphere Monitoring Service information (2026 for the included test captures). Neither the European Commission nor ECMWF is responsible for any use made of this information. |
| [GeoNames](https://www.geonames.org/) via [Open-Meteo geocoding](https://open-meteo.com/en/docs/geocoding-api) | City names and coordinates. [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). |
| [RainViewer](https://www.rainviewer.com/api.html) | Historical precipitation radar and coverage. Public API for personal, educational and small community use. Review provider terms and availability before distributing at scale. No tiles are bundled. |
| [© OpenStreetMap contributors](https://www.openstreetmap.org/copyright) | Map data under ODbL. Standard tiles follow the [tile policy](https://operations.osmfoundation.org/policies/tiles/). No prefetch or offline map downloads. |
| [US National Weather Service](https://www.weather.gov/documentation/services-web-api) | US active warnings and statements. Text is displayed from the provider. No affiliation or endorsement. |

Provider responses in the test source set were captured on 26 December 2026. Screenshots use these responses. The APK excludes test fixtures. The landscape atlas was generated for Cirra with OpenAI image generation. It is illustrative scenery independent of the city.

[Open-Meteo free service terms](https://open-meteo.com/en/terms) restrict the hosted free endpoints to non-commercial use with request limits. The code license does not waive restrictions on API access. Review all provider terms before monetization or large-scale distribution.

AndroidX, Compose, WorkManager, Kotlin, coroutines, Material icons and Gradle are distributed under the [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0). See Gradle's dependency report for transitive components. AndroidX license assets are retained in the APK.
