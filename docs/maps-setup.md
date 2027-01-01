# Maps setup

Without a token the app offers the built-in New Brunswick towns. With one, people can type any address in
Canada or the US, or use their current location, and truck routes follow real roads.

1. Create a [Mapbox](https://account.mapbox.com) account and copy the **default public token** (`pk.…`).
2. From the project's folder on your computer, run the script and paste the token when it asks:

   ```bash
   scripts/setup-keys.sh
   ```

## Where the keys live

No key is in the repository. The same three names are used everywhere:

| Name | What it is |
|---|---|
| `MAPBOX_ACCESS_TOKEN` | Mapbox public token, `pk.…` (GitHub secret: `MAPBOX_PUBLIC_TOKEN`) |
| `GOOGLE_MAPS_API_KEY` | Google map key |
| `GOOGLE_MAPS_SERVICES_KEY` | Google key for places and routes |

- **Your computer:** `local.properties` for Android, `iosApp/Configuration/Secrets.xcconfig` for iOS. The script writes
  both, and both are ignored by git.
- **GitHub Actions:** repository secrets (Settings → Secrets and variables → Actions). `scripts/setup-keys.sh --github`
  sets them for you with the [GitHub CLI](https://cli.github.com). GitHub never shows a secret again, so your computer
  can't read them back from there.

An environment variable of the same name wins over `local.properties`. Never use a secret (`sk.…`) Mapbox token in
the app.

**Before launch:** trips and requests now store the chosen address and its coordinates in Firestore, and
Mapbox licenses Search Box results for temporary use only. Check its terms, or move to a service or plan that
allows storing results.

With a token, the request and listing screens show a map of the route, and the Route screen's active field has
a pin button that opens the map to choose a spot. On iOS the map is `iosApp/iosApp/MapboxMapProvider.swift`, and Xcode downloads the Mapbox
package on first build.
