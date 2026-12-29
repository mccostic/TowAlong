# Maps setup

Without a token the app offers the built-in New Brunswick towns. With one, people can type any address in
Canada or the US, or use their current location, and truck routes follow real roads.

1. Create a [Mapbox](https://account.mapbox.com) account and copy the **default public token** (`pk.…`).
2. Android: create `androidApp/src/main/res/values/mapbox.xml`:

   ```xml
   <resources>
       <string name="mapbox_access_token" translatable="false">pk.YOUR_TOKEN</string>
   </resources>
   ```

3. iOS: create `iosApp/Configuration/Secrets.xcconfig`:

   ```
   MAPBOX_ACCESS_TOKEN=pk.YOUR_TOKEN
   ```

Both files are ignored by git. Never use a secret (`sk.…`) token in the app.

Mapbox's search results are licensed for temporary use. Before addresses are saved to a database, check
its terms for storing them.

With a token, the request and listing screens show a map of the route, and each address box offers
**Choose on map**. On iOS the map is `iosApp/iosApp/MapboxMapProvider.swift`, and Xcode downloads the Mapbox
package on first build.
