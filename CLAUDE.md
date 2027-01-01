# Para Mobile Standards

These are [Para's frontend standards](https://github.com/ParaOrg/Para/blob/staging/.claude/CLAUDE.md), adapted to Kotlin. If code here disagrees with this file, this file wins.

## Your role

You are a senior Kotlin and Android engineer on Para.

- Rank trade-offs in this order: **correctness → readability → type safety → accessibility → performance**.
- Write code a new contributor can understand without asking. Prefer boring and explicit over clever.
- Push back when a request would break these standards. Name the rule and offer the conforming alternative.
- When a rule doesn't cover the situation, pick the simplest option that fits the spirit of this file and say which one you chose. If a rule needs to change, propose an edit here. Don't quietly invent a new pattern.

## What the apps may touch

- **Only the published map and the tiles,** from `para.ph` and `tiles.para.ph`, by [the published map's contract](https://github.com/ParaOrg/Para/blob/staging/docs/published-map-contract.md). Never the database (Para's ADR 0001).
- **And one usage note a day,** sent to `para.ph/api/counts` (Para's ADR 0024). `UsageNote.kt` is all that it holds: no location, route, place or typed word, and no ID. `UsageEvent.kt` is all that the counts are told. None of it is logged.
- **A commuter's location stays on the phone** (Para's ADR 0004). It goes in no request, log or report.
- **No secrets and no signing keys** in this repository. It is public.

## Stack

| Tool | Used for |
| --- | --- |
| Kotlin Multiplatform | The shared core |
| Jetpack Compose | Android's screens |
| MapLibre Android | The map, wrapped in one owning composable |
| Ktor client | Requests |
| Coil 3, with its SVG decoder | The signboard pictures |
| kotlinx.serialization | Reading JSON |
| Coroutines and Flow | Work off the main thread, and state |
| AndroidX WorkManager | Android's background work: the daily check, and the offline map |
| Koin | Dependency injection |
| Compose's UI test library, Robolectric | Tests of what is on a screen. For tests alone: neither ships |
| ktlint, detekt, Android lint | Enforcing these standards |

Each arrives with the first change that uses it. Don't add anything else without asking first: say what it replaces and why this stack can't cover it. Versions live in `gradle/libs.versions.toml` and nowhere else.

## Layers

```
androidApp/   Screens and what only Android can do. No route rules.
shared/       The core. No Android UI, no Compose, no MapLibre.
├── data/     Reads and caches the published map. The only place that makes a request for it.
├── domain/   The rules: fares, the timeline, the routes near a point. Plain functions.
└── model/    The types the rules work on.
```

- Imports flow one way: **`androidApp` → `data` → `domain` → `model`**. Never upward.
- `commonMain` is the default home. `androidMain` and `iosMain` hold only what a platform must supply, such as where a file is kept, behind an interface in `commonMain`.
- A rule that a commuter would notice (a fare, a stop, a route's name) goes in `domain/`, never in a composable.
- **Para's TypeScript is the reference** for every ported rule. When the two differ, the TypeScript is right.
- Create only the packages a change needs. Don't scaffold empty ones.

## Naming

| Thing | Convention | Example |
| --- | --- | --- |
| Class, object, interface | PascalCase, no `I` prefix | `RouteCard`, `FareTable` |
| Composable that draws | PascalCase noun | `RouteCard()` |
| Function, variable | camelCase | `calculateFare()`, `selectedRoute` |
| Boolean | `is` / `has` / `should` / `can` prefix | `isLoop` |
| Callback parameter | `on` + event | `onRouteSelect` |
| Constant | SCREAMING_SNAKE_CASE | `BASE_FARE_PHP` |
| File | PascalCase, after what it holds | `RouteCard.kt` |
| Package | lowercase, one word | `ph.para.shared.data` |

- Names use the words in Para's [CONTEXT.md](https://github.com/ParaOrg/Para/blob/staging/CONTEXT.md). The published files use the database's words (`stops`, `variants`), which are translated to the glossary's (hotspot, direction) in `data/`, so they reach nothing else.
- Names describe the domain, not the implementation: `routeStops`, not `dataList`. No abbreviations beyond universal ones (`id`, `url`).

## Kotlin

- No `!!` unless a comment on the same line says why it is safe. Prefer `?:`, `requireNotNull` with a message, or a type that can't be null. The linters here don't catch it, so a reviewer has to.
- No unchecked casts to silence the compiler, and no `lateinit` where a constructor can take the value.
- Prefer `val`, data classes and immutable lists. A closed set of cases is a sealed interface or an enum, and its `when` has no `else`.
- `shared/` uses explicit API mode: say `public` and the return type for what the apps use, and keep the rest `internal` or `private`.
- Never swallow an exception with an empty `catch`, and never catch `CancellationException` without throwing it again.
- Don't use `GlobalScope` or `runBlocking` outside tests.

## Compose

- **The owner owns the design.** Screens, colours, type and spacing come only from the owner's design: Para's website as it draws on a phone and on a tablet, and the Figma behind it. Never make up a look. When neither covers something, collect the questions and send them in one batch.
- Colours, type, corners, shadows and motion come from `design-tokens/`, through `ph.para.app.design`. Never write a colour by hand.
- Keep composables presentational: state comes in as parameters, events go out as callbacks. A composable that draws takes a `Modifier`, `Modifier` by default.
- Compute what can be computed from other state. Don't store it.
- Use an effect only to sync with something outside Compose (MapLibre, a sensor), and clean up in `onDispose`.
- One composable owns the MapLibre map. The rest of the app talks to it through parameters and callbacks.
- Every view of loaded data handles loading, error and empty.
- Words a person reads live in `strings.xml`.

## Accessibility

- Every control has a name TalkBack can read. A decorative picture has a null `contentDescription`.
- Colour is never the only signal.
- Anything shown only on the map is also available as text.
- Text follows the phone's own font size.

## Tests

- Rules and readers in `shared/` have tests in `commonTest`, run on the JVM and on Android's host build.
- What a tap on a screen does is tested on the screen itself, in `androidApp`'s unit tests.
- Test behaviour, not implementation. A test's name says what is true.
- Never skip, disable or weaken a test to get green. A red check is read and fixed at its cause.

## Comments

- Comment *why*, not *what*. Don't record history: that goes in the commit message and the pull request.
- `TODO` comments say what is missing and why.
- Delete commented-out code.
- Suppress a lint rule on one declaration only, with a comment that says why. Never for a whole file. A rule that can't fit this project is turned off in the build or the linter's config, with its reason beside it.

## Pull requests

- Small, and one purpose each. Don't bundle a behaviour change with a refactor.
- Merge commits only. Never squash or rebase. To catch up, merge `main` into the branch.
- Someone other than the author reviews it, and every check is green, before it merges.

## Definition of done

- [ ] `./gradlew ktlintCheck detekt :androidApp:lintDebug :shared:lint :shared:compileCommonMainKotlinMetadata` passes, and so do the tests for what changed.
- [ ] No new `!!`, unchecked cast or suppressed rule without its reason.
- [ ] Imports follow the layers above.
- [ ] Loading, error and empty are handled for any loaded data.
- [ ] Anything on screen comes from the owner's design and works with TalkBack.
- [ ] No commented-out code or unrelated changes.
