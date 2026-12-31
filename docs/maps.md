# Maps

The app can draw, search and route with **Mapbox** (the default) or **Google Maps**. One setting picks which;
Koin then binds the map, place search and routing to that provider (`MapsModule.kt`).

| | Setting | Keys |
|---|---|---|
| Android | `towalong.mapProvider` in `gradle.properties`, or `-Ptowalong.mapProvider=google` | `androidApp/src/main/res/values/mapbox.xml` or `google_maps.xml` |
| iOS | `MAP_PROVIDER` in `iosApp/Configuration/Config.xcconfig` | `iosApp/Configuration/Secrets.xcconfig` |

None of the key files are committed.

## Google setup

In Google Cloud (project `towalongservice`), with billing on, enable: **Maps SDK for Android**,
**Maps SDK for iOS**, **Places API (New)**, **Geocoding API** and **Routes API**. Make two kinds of key:

- **Map key**, one per platform: restricted to your Android app (package and SHA-1) or iOS bundle ID, and to
  that platform's Maps SDK.
- **Services key**: restricted to Places (New), Geocoding and Routes. It is called over HTTPS, so it can't be
  restricted to an app as set up here; give it a daily quota.

Android, `androidApp/src/main/res/values/google_maps.xml`:

```xml
<resources>
    <string name="google_maps_api_key" translatable="false">MAP_KEY</string>
    <string name="google_maps_services_key" translatable="false">SERVICES_KEY</string>
</resources>
```

iOS, `iosApp/Configuration/Secrets.xcconfig`:

```
MAP_PROVIDER=google
GOOGLE_MAPS_API_KEY=MAP_KEY
GOOGLE_MAPS_SERVICES_KEY=SERVICES_KEY
```

For builds from GitHub Actions, add the secrets `GOOGLE_MAPS_API_KEY` and `GOOGLE_MAPS_SERVICES_KEY`.

## Terms to check before going live with Google

A truck's listed route is saved in Firestore. Google Maps Platform terms limit storing what its APIs return,
so check them before using Google routes in production.
