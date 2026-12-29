# TowAlong

A towing marketplace for Android and iOS, starting in New Brunswick. A truck about to drive home empty sets
where it is heading and is listed; drivers along the way book it. Anyone can also send a request to trucks nearby.

One app, two views: customers get Request, Jobs and Account; towing companies get Drive, Jobs and Account.
The account type is chosen at sign-up. A company can be listed and take jobs once it is approved.

## Run it

Open in Android Studio and run `androidApp`, or open `iosApp` in Xcode (needs a Mac).

With no Firebase configuration the app runs in **demo mode**: any phone number and any 6 digits,
in-memory data with one seeded truck and one waiting job, and nothing is saved.

For real accounts, follow [docs/firebase-setup.md](docs/firebase-setup.md). Accounts, roles and company
profiles are then stored in Firebase. **Trips and jobs are still in memory on each device**, so two phones
don't see each other yet.

## Layout

```
androidApp/  iosApp/     Platform entry points
shared/                  Composition root: DI, navigation, iOS framework
feature/                 auth, request, jobs, drive, account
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

- Shared trips and jobs in Firebase, with rules so a job can only be accepted once.
- Uploading company documents.
- Maps, dropped pins and device location: places are picked from a list of towns, and routes follow a
  built-in highway list. "Added minutes" is an estimate, not real driving time.
- Live truck tracking, and sending push notifications (phones register for them).
- Card payments (Stripe Connect). Trips only show the provider's asking price.
- French. All text is English and lives in the code.
- A review screen for applications; approval is a field edited in the Firebase console.

Before launch: check New Brunswick towing, commercial vehicle and insurance requirements, and who is
liable for damage in transit.
