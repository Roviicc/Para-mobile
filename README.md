# Para mobile

[Para](https://para.ph)'s commuter apps for the phone: ground-truthed jeepney routes for Metro Manila, on a map. Android comes first, in Jetpack Compose. The iPhone app follows, in SwiftUI. Both use one shared core in Kotlin Multiplatform.

The website, the studio where routes are drawn, and the nightly publish live in [ParaOrg/Para](https://github.com/ParaOrg/Para). The apps read only the published map and the tiles, from `para.ph` and `tiles.para.ph`. A commuter's location stays on the phone. [ADR 0001](docs/adr/0001-the-apps-are-native-on-a-shared-kotlin-core.md) says why the apps are built this way.

## Where things are

| Folder | What it holds |
| --- | --- |
| `shared/` | The core: reading the published map, and the rules that work on it |
| `androidApp/` | The Android app |
| `parity-fixtures/` | Questions with the website's own answers, which the core must give too |
| `config/` | detekt's rules |
| `docs/adr/` | Decisions |

`shared/` runs on Android and on a plain JVM today. Its iOS targets are declared, but nothing builds them yet: that needs a Mac.

## Build it

You need JDK 21 and the Android SDK (Android Studio installs one). Point `ANDROID_HOME` or `local.properties` at it.

```sh
./gradlew :androidApp:assembleDebug                      # the app
./gradlew :androidApp:installDebug                       # on a connected phone
./gradlew :shared:compileCommonMainKotlinMetadata        # commonMain uses nothing from one platform
./gradlew :shared:jvmTest :shared:testAndroidHostTest    # the core's tests
./gradlew ktlintCheck detekt :androidApp:lintDebug :shared:lint    # what CI checks
./gradlew ktlintFormat                                   # fixes formatting
```

## Not final yet

- **The app ID, `ph.para.app`.** It is final only at the first upload to Google Play, and can never change after that.
- **The oldest Android version, 8.0 (`minSdk` 26).** The owner has not chosen it yet.

## Working on it

[CLAUDE.md](CLAUDE.md) holds the standards, for people and for agents.

## Licence

The code is under the [MIT licence](LICENSE). The map data the apps read is not part of it: Para's routes are © Para contributors, under the [ODbL](https://opendatacommons.org/licenses/odbl/1-0/), its signboard pictures are under [CC BY-NC-ND](https://github.com/ParaOrg/Para/blob/staging/public/data/signboards/LICENSE.md), and the basemap is © OpenStreetMap contributors and © OpenMapTiles.
