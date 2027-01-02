# Para mobile

[Para](https://para.ph)'s commuter apps for the phone: ground-truthed jeepney routes for Metro Manila, on a map. Android comes first, in Jetpack Compose. The iPhone app follows, in SwiftUI. Both use one shared core in Kotlin Multiplatform.

The website, the studio where routes are drawn, and the nightly publish live in [ParaOrg/Para](https://github.com/ParaOrg/Para). The apps read only the published map and the tiles, from `para.ph` and `tiles.para.ph`. Once a day they send Para a few anonymous numbers about how the app was used, such as how many trips were looked up, and never a location, a route, a place or a typed word. A switch in its settings turns that off ([Para's ADR 0024](https://github.com/ParaOrg/Para/blob/staging/docs/adr/0024-apps-and-pages-send-anonymous-daily-usage-counts.md)). A commuter's location stays on the phone. [ADR 0001](docs/adr/0001-the-apps-are-native-on-a-shared-kotlin-core.md) says why the apps are built this way.

## What the first release does

The first release is the commuter map only ([ADR 0004](docs/adr/0004-the-first-release-is-the-commuter-map-only.md)). **Being built** marks what is part of it and not on `main` yet.

### Finding your way

- The map of Metro Manila's routes on Para's own tiles. A route you pick takes the colour of its mode, and the LRT and MRT lines always have their own.
- Search for a route, a hintuan or a station.
- The routes near you, or near the middle of the map once you move it. Tap a line to open its route, or to list the routes where several run together.
- A filter by mode.
- "Where am I": a live dot that breathes, looks about, has moods and feels taps. A ghost flies out of it when you move the map.
- The button goes on with each tap: the map follows you, turns the way you face, and puts north up again. Moving the map by hand lets go.
- A soft beam from the dot, the way the phone faces, on a phone with a compass.
- Your location, and the way you face, never leave the phone.

### Trips

- A trip card: where to ride, where to get off, and the route on the map with pins and the names of its ends.
- The walk to a route near you, in footprints along the streets, with its time. It is worked out on the phone, also offline.
- Hintuans with their names.
- Fares from Para's fares file: jeepneys and the EDSA Carousel by distance; LRT-1, LRT-2 and MRT-3 by station. The ferry is free. Other rides have no fare yet.
- Signboard pictures.

### With a weak signal or none

- What you have looked at on the map is kept by itself, up to 100 MB.
- All of Metro Manila can be downloaded, about 80 MB, on Wi-Fi unless you choose otherwise.
- A daily check for new routes and fares, and a warning when the map has not been refreshed for over two weeks.
- A message when Para's server is too busy and the phone has no map yet.

### Feel

- The website's animations, still when the phone's animations are removed.
- TalkBack.
- Layouts for phones and tablets.
- Touch feedback, which follows the phone's setting. **Being built.**
- More motion, such as pulling Settings down to close it. **Being built.**

### Settings and credits

- The offline map, and whether it downloads on Wi-Fi only.
- Credits for OpenStreetMap, OpenMapTiles and Para, on the map.
- A switch for the usage counts.
- The OpenStreetMap and Para licences in Settings. **Being built.**

### Privacy

- No account and no sign-in.
- Only anonymous daily counts of how the app was used. A switch turns them off.

### Later, not in the first release

- Contribute in the app: accounts and ride recording, together.
- Saved routes across phones, if people ask.
- The iPhone app.
- A reminder to get off, and a countdown, for trips with more than one ride.

### Never

- Ads.
- Tracking.
- Google data.
- Sending what you type or search off the phone.

## Where things are

| Folder | What it holds |
| --- | --- |
| `shared/` | The core: reading the published map, and the rules that work on it |
| `androidApp/` | The Android app |
| `parity-fixtures/` | Questions with the website's own answers, which the core must give too |
| `design-tokens/` | The website's colours, type and spacing, copied from Para's stylesheets |
| `config/` | detekt's rules |
| `docs/adr/` | Decisions |

`shared/` runs on Android and on a plain JVM today. Its iOS targets are declared, but nothing builds them yet: that needs a Mac.

## Try it on a phone

Every pull request, and `main` after each merge, builds a debug APK. It needs Android 8 or newer, and a phone whose graphics support Vulkan, as most since about 2017 do.

1. On the phone, sign in to GitHub in the browser, not in the GitHub app. GitHub gives these files only to someone signed in.
2. Open [the builds of `main`](https://github.com/Roviicc/Para-mobile/actions/workflows/ci.yml?query=branch%3Amain) and tap the newest one with a green tick. For a pull request, open its **Checks** tab and then **CI**, and only install it if you trust its author.
3. Under **Artifacts**, at the bottom of the page, tap **para-debug.apk**, about 63 MB. If it isn't there, turn on the browser's "Desktop site".
4. If an older Para is on the phone, uninstall it first. Each build is signed with a throwaway key of its own, so Android won't put one over another.
5. Open the download. Android asks once whether the browser may install apps: allow it, then tap **Install**. If Play Protect warns that it doesn't know the app, choose to install it anyway.

A build is kept for 30 days. From a computer, `adb install para-debug.apk` does steps 4 and 5 once the old one is gone.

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

A debug build counts on the phone and sends nothing. To try the sending, give it an address that isn't production's: `./gradlew :androidApp:installDebug -PtryCountsAt=https://…/api/counts`.

## Not final yet

- **The app ID, `ph.para.app`.** It is final only at the first upload to Google Play, and can never change after that.
- **The oldest Android version, 8.0 (`minSdk` 26).** The owner has not chosen it yet.
- **How smooth it is on a cheap phone.** It is tested on one before any release. [ADR 0003](docs/adr/0003-the-app-moves-as-the-website-does.md) says why, and what else is left for later.

## Working on it

[CLAUDE.md](CLAUDE.md) holds the standards, for people and for agents.

## Licence

The code is under the [MIT licence](LICENSE). The typeface, Livvic, is under the [SIL Open Font License](androidApp/src/main/assets/licences/livvic-OFL.txt). The map data the apps read is not part of it: Para's routes are © Para contributors, under the [ODbL](https://opendatacommons.org/licenses/odbl/1-0/), its signboard pictures are under [CC BY-NC-ND](https://github.com/ParaOrg/Para/blob/staging/public/data/signboards/LICENSE.md), and the basemap is © OpenStreetMap contributors and © OpenMapTiles.
