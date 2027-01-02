---
status: accepted
date: 2027-01-01
---

# The app moves as the website does

The website's animations are the design for the app's: the same times and curves, from `design-tokens/` where the website has a token, and from its own CSS and code where it has none. The owner approved the answers below on 2027-01-01, for what the website doesn't have or the app does otherwise.

## Where the app has something of its own

- **The settings** rise and sink as the website's Map Data Source sheet does. A finger can pull them down and off too, by the rule of a sheet with two rests. The filter has no motion on the website, and can't be pulled.
- **The two-week warning** slides in and out as the website's messages do. The note of the map's age under it fades in and out as the website's does, and glides as the warning comes and goes. It stays for as long as it is true: unlike the website, the app can't yet tell no signal from a slow one.
- **The offline download's bar** glides to each new amount, and the sheet to its new height as its rows change. Waiting for a signal stays still, with no spinner: nothing is going on. The website has no progress bar to follow.
- **The back swipe** is Android's own, and the website has nothing like it. The settings and the filter shrink by up to a tenth as it goes on, by Android's guide, and then close as they do by any other way. An open trip, place or list shrinks the same way over the card that Back would show, and the map stays still. With no animations nothing shrinks.
- **The end of a download** is said once, in the website's small message, and only with the app open. The row in the settings fades to its new words. The monthly refresh says nothing.
- **The hand feels two things**: a light tick as a finger brings a sheet to its lowest or its full height, and Android's "confirm" as a download finishes with the app open, from Android 11. Taps on the map have none. They follow the phone's touch feedback setting, and stay with animations off.
- **Nothing is pulled to refresh.** Pulling a list down at its top lowers its sheet, and the app asks for a newer map each time it comes to the front.
- **The question before the offline map is removed** fades in. Cancel comes first and Remove stands at the far end, and neither answers a double tap's second tap.
- **A route opened from the routes near** takes the map to the walk to it and the first 600 m of its way, as on the website, and back once no card is open. Any other way of opening a route leaves the map where it was. The website also draws the walk, which the app doesn't yet.
- **The camera's curve** is MapLibre Android's own, which starts and lands a little otherwise than the one on the web and can't be chosen for a flight. The times and the path are the website's, with its limit of 2 seconds on a flight.
- **A sheet and its list are one scroll**, as on the website ([its note](https://github.com/ParaOrg/Para/blob/staging/.scratch/commuter-app/motion/one-scroll.md)): speed passes from the sheet to the list and back. A list thrown by itself goes as Android's lists do, and only what the sheet hands it goes by the website's times. The first cards still rest whole or at Low, and never between.
- **At full height a sheet covers the whole screen**, as on the website ([its note](https://github.com/ParaOrg/Para/blob/staging/.scratch/commuter-app/motion/full-height-sheet.md)): white behind the status bar, with square corners and no handle, which come back over the last 64 dp of a pull down. The button that lowers it stays there for TalkBack. An open trip stops under the status bar, where its Back button floats.
- **The map follows the sheet over it**, as on the website ([its note](https://github.com/ParaOrg/Para/blob/staging/.scratch/commuter-app/motion/follow-the-sheet.md)): what is looked at stays in the middle of the map in sight, between the status bar and the sheet. The search is a card here. Opening it moves nothing, where on the website the first cards rise for it and take the map along. While the map follows the commuter it does go: to their dot above any card that opens, and above the next sheet as one closes. A wide screen's panel moves nothing.
- **The commuter's dot** glides to each new fix in the 400 ms the camera takes to follow it, and jumps to one more than 200 m off, as on the website. It goes by the camera's curve here and not by the web's, so that the two move as one.
- **The loader** stands in the middle of the part of the map in sight. The website's stands in the middle of the screen, where the app's first cards would cover it.

## What follows

- Something new in the app takes the motion of the nearest thing on the website. Where nothing is near, the owner is asked.
- With the phone's animations turned off, everything goes to the same end with no way there, as the website does for `prefers-reduced-motion`.

## Left for later

- **The compass, a ticket of its own.** The website draws a beam from the commuter's dot the way the phone faces, and turns the dot's eyes that way (`src/features/locator/` in Para: `use-compass.ts`, `locator-indicator-overlay.tsx`, `dot-gaze.ts`). The app reads no compass, so its dot has no beam, and its eyes look about or at what was just picked. Like the commuter's place, the heading would stay on the phone.
- **When the cards stand at the side.** The app puts them there from 768 dp wide, and the website from 1024 px. It stays so for now.
- **A test on a cheap phone, before any release.** The motion has only run on an emulator too slow to show whether it is smooth, or what it costs the battery.
