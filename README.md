# TowAlong

A towing marketplace for Android and iOS, starting in New Brunswick. A truck about to drive home empty sets
where it is heading and is listed; drivers along the way book it. Anyone can also send a request to trucks nearby.

One app, two views: customers get Request, Jobs and Account; towing companies get Drive, Jobs and Account.
The account type is chosen at sign-up. A company can be listed and take jobs once it is approved.

## Run it

Open in Android Studio and run `androidApp`, or open `iosApp` in Xcode (needs a Mac).

With no configuration the app runs in **demo mode**: in-memory data, any email and any 6-digit code,
one seeded truck (Moncton → Fredericton) and one waiting job. Provider applications are approved
instantly and nothing is saved.

## Connect Supabase

1. Create a project (PostGIS must not already be enabled in the `public` schema).
2. Run `supabase/migrations/*.sql` in the SQL editor, or `supabase db push`.
3. In Authentication → Email Templates → Magic Link, include `{{ .Token }}` so the email shows a code.
4. Add to `local.properties` (not committed):

   ```properties
   towalong.supabaseUrl=https://YOUR-PROJECT.supabase.co
   towalong.supabaseAnonKey=YOUR-ANON-KEY
   ```

   CI can use `TOWALONG_SUPABASE_URL` and `TOWALONG_SUPABASE_ANON_KEY`. Only ever use the anon key.

Approve a provider after checking their documents (Storage → `provider-documents`):

```sql
update providers set status = 'APPROVED' where business_name = '...';
```

## Layout

```
androidApp/  iosApp/     Platform entry points
shared/                  Composition root: DI, navigation, iOS framework
feature/                 auth, request, jobs, drive, account
core/model               Domain types and route matching (pure Kotlin)
core/mvi                 MviViewModel and effect collection
core/data                Repository interfaces and the demo backend
core/supabase            Supabase implementation of those interfaces
core/designsystem        Tokens, theme and components (no Material); see docs/design-system.md
build-logic/             Gradle convention plugins
supabase/                Schema, access rules and their tests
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
./supabase/tests/run.sh              # database rules; needs local Postgres with PostGIS
```

The matching rules exist twice, in `RouteMatcher.kt` and `match_trips` (SQL). Change them together.

## Not built yet

- Maps, dropped pins and device location: places are picked from a list of towns, and routes follow a
  built-in highway list. "Added minutes" is an estimate, not real driving time.
- Live truck tracking and push notifications.
- Card payments (Stripe Connect). Trips only show the provider's asking price.
- French. All text is English and lives in the code.
- A review screen for applications; approval is the SQL above.

Before launch: check New Brunswick towing, commercial vehicle and insurance requirements, and who is
liable for damage in transit.
