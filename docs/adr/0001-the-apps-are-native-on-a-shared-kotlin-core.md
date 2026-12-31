---
status: accepted
date: 2026-12-31
---

# The apps are native, on one shared Kotlin core

The decision was made in Para's own repository and is kept there: [ADR 0023, The commuter apps in the stores are native, on one shared Kotlin core](https://github.com/ParaOrg/Para/blob/staging/docs/adr/0023-the-commuter-apps-are-native-on-a-shared-kotlin-core.md). It gives the reasons and the options not picked. This page only points to it, so if the two ever disagree, ADR 0023 is right.

What it means here:

- Jetpack Compose on Android, first. SwiftUI on iPhone, after.
- The route rules, the fares, the timeline, and reading and caching the published map are written once, in `shared/`.
- The map is MapLibre's own library on each phone.
- The apps read only the published map and the tiles, by [the published map's contract](https://github.com/ParaOrg/Para/blob/staging/docs/published-map-contract.md). They never read the database ([Para's ADR 0001](https://github.com/ParaOrg/Para/blob/staging/docs/adr/0001-commuters-read-a-published-file.md)), and a commuter's location stays on the phone ([Para's ADR 0004](https://github.com/ParaOrg/Para/blob/staging/docs/adr/0004-location-leaves-the-phone-only-by-choice.md)).
- The core's rules are a second copy of the website's TypeScript, which stays the reference. Parity cases exported from Para hold the two together.

Decisions about the apps alone are recorded in this folder, numbered from 0002.
