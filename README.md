# TowAlong

A towing marketplace for Android and iOS, starting in New Brunswick. A truck about to drive home empty sets
where it is heading and is listed; drivers along the way book it. Anyone can also send a request to trucks nearby.

A request is made in five steps (route, vehicle, when and condition, photos and notes, summary). The vehicle's published curb
weight comes from Transport Canada's specifications where the model is listed. The driver adds a photo to
mark a tow delivered.

One app, two views: customers get Request, Jobs and Account; towing companies get Drive, Jobs and Account.
The account type is chosen at sign-up. A company can be listed and take jobs once it is approved.

The team running the service approves and suspends companies in the web [admin panel](docs/firebase-setup.md#admin-panel).

## Run it

Open in Android Studio and run `androidApp`, or open `iosApp` in Xcode (needs a Mac).

With no Firebase configuration the app runs in **demo mode**: any phone number and any 6 digits,
in-memory data with one seeded truck and one waiting job, and nothing is saved.

For real accounts, follow [docs/firebase-setup.md](docs/firebase-setup.md). Accounts, company profiles, listed
trucks and tows are then stored in Firebase and shared between phones. For street addresses and maps, follow
[docs/maps-setup.md](docs/maps-setup.md); without a Mapbox token places are picked from a list of towns.

## Languages

The app is in English and Canadian French. All its text is in
`core/designsystem/src/commonMain/composeResources/values/strings.xml` and `values-fr/strings.xml`; add a
string to both. People can choose the language on the Settings tab, or leave it following their phone.
Errors travel as `Problem` values and are worded by the UI.

## Layout

```
androidApp/  iosApp/     Platform entry points
shared/                  Composition root: DI, navigation, iOS framework
feature/                 auth, request, jobs, drive, account, settings
core/model               Domain types and route matching (pure Kotlin)
core/mvi                 MviViewModel and effect collection
core/data                Repository interfaces and the demo backend
core/network             The shared HTTP client, safe calls and the logger
core/firebase            Native Firebase SDKs: accounts, profiles, push, analytics, crashes
core/designsystem        Tokens, theme and components (no Material); see docs/design-system.md
build-logic/             Gradle convention plugins
firebase/                Firestore security rules and their tests
```

### MVI

```
Intent → handle() → Mutation → reduce() → State
              └──→ Effect (one-off: navigation)
```

- Each screen declares `State`, `Intent`, `Mutation` and, if needed, `Effect` in a `*Contract.kt`.
- Only `reduce` changes state, and it is pure.
- Repositories return `Outcome<T>`; SDK exceptions stop at the data layer.
- `launchOnce` ignores double taps; `launchLatest` cancels stale work.

### Adding a module

Apply one convention plugin: `towalong.kmp.library`, `towalong.kmp.compose` or `towalong.kmp.feature`.
A feature may not depend on another feature (the build fails); connect them in `shared`.

## Tests

```bash
./gradlew testAndroidHostTest        # unit tests and an end-to-end UI flow (no device needed)
cd firebase && npm ci && npm test    # security rules on the local emulator; needs Java 21 and Node
```

## Not built yet

- Renewing documents once a company is approved (for example when insurance expires).
- "Added minutes" is an estimate, not real driving time.
- Live truck tracking, and sending push notifications (phones register for them).

## Formatting and linting

[ktlint](https://pinterest.github.io/ktlint/) (run by Spotless) formats the Kotlin, as set in `.editorconfig`, and
[detekt](https://detekt.dev) lints it, as set in `config/detekt.yml`. CI runs both. Before pushing:

```bash
./gradlew spotlessApply detekt
```

The commit that first formatted everything is listed in `.git-blame-ignore-revs`. To skip it in `git blame`:

```bash
git config blame.ignoreRevsFile .git-blame-ignore-revs
```

## Seeing network traffic

A debug build records its HTTP requests and replies with [KtorMonitor](https://github.com/CosminMihuMDC/KtorMonitor).
Open it from **Settings → Network inspector**, or from its notification. It shows what goes through the app's Ktor
client (routes, addresses, vehicle details), not Firebase or the map SDKs. Keys in headers are hidden, but one in a
URL shows. Release builds get an empty version instead: on Android by build type, on iOS by Xcode's configuration.
