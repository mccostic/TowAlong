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

**Before launch:** trips and requests now store the chosen address and its coordinates in Firestore, and
Mapbox licenses Search Box results for temporary use only. Check its terms, or move to a service or plan that
allows storing results.

With a token, the request and listing screens show a map of the route, and the Route screen's active field has
a pin button that opens the map to choose a spot. On iOS the map is `iosApp/iosApp/MapboxMapProvider.swift`, and Xcode downloads the Mapbox
package on first build.
