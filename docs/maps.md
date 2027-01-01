# Maps

The app can draw, search and route with **Mapbox** (the default) or **Google Maps**. One setting picks which;
Koin then binds the map, place search and routing to that provider (`MapsModule.kt`).

| | Setting | Keys |
|---|---|---|
| Android | `towalong.mapProvider` in `gradle.properties`, or `-Ptowalong.mapProvider=google` | `local.properties`, or environment variables |
| iOS | `MAP_PROVIDER` in `iosApp/Configuration/Config.xcconfig` | `iosApp/Configuration/Secrets.xcconfig` |

None of these are committed: see [where the keys live](maps-setup.md#where-the-keys-live).

## Google setup

In Google Cloud (project `towalongservice`), with billing on, enable: **Maps SDK for Android**,
**Maps SDK for iOS**, **Places API (New)**, **Geocoding API** and **Routes API**. Make two kinds of key:

- **Map key**, one per platform: restricted to your Android app (package and SHA-1) or iOS bundle ID, and to
  that platform's Maps SDK.
- **Services key**: restricted to Places (New), Geocoding and Routes. It is called over HTTPS, so it can't be
  restricted to an app as set up here; give it a daily quota.

Then run `scripts/setup-keys.sh` (add `--github` to set the CI secrets too), and for iOS add `MAP_PROVIDER=google`
to `iosApp/Configuration/Secrets.xcconfig`.

## Terms to check before going live with Google

A truck's listed route is saved in Firestore. Google Maps Platform terms limit storing what its APIs return,
so check them before using Google routes in production.
