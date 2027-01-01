# Firebase setup

You do this once. Until the two config files are added, the app runs in demo mode.

## 1. Create the project

In the [Firebase console](https://console.firebase.google.com):

1. **Add project**.
2. **Build → Authentication → Sign-in method**: enable **Phone** and **Google**.
   - **Text messages cost money and need the Blaze (pay-as-you-go) plan.** To try things for free, add
     numbers under **Phone → Phone numbers for testing**, each with a fixed code. Nothing is sent to them.
   - Under **Authentication → Settings → SMS region policy**, allow Canada (and anywhere else you need).
3. **Build → Firestore Database → Create database**, in production mode. Pick a Canadian region
   (`northamerica-northeast1`); it cannot be changed later.

## 2. Publish the security rules

Either paste `firebase/firestore.rules` into **Firestore → Rules** and press **Publish**, or:

```bash
npx firebase-tools deploy --only firestore:rules --project YOUR_PROJECT_ID
```

Until this is done the app can sign in but shows "Your account can't do that yet". **Publish them again
whenever the file changes**: trips and requests are refused by older rules. No indexes need creating.

### Documents and photos (Cloud Storage)

Towing companies cannot sign up without this, customers cannot add photos of a vehicle, and drivers cannot
mark a tow delivered.

1. **Build → Storage → Get started**. It needs the **Blaze** plan: there is a free allowance, but a billing
   card is required. Pick the same region as Firestore.
2. Publish `firebase/storage.rules` under **Storage → Rules**, or:

   ```bash
   npx firebase-tools deploy --only storage --project YOUR_PROJECT_ID
   ```

   The first time, accept the prompt to let Storage rules read Firestore: that is how approved documents are
   locked and how photos are kept to the two sides of a tow. If you paste the rules in the console instead,
   accept the same prompt there. **Publish these again** if you set Storage up before photos were added.
3. Download `google-services.json` and `GoogleService-Info.plist` again if you added them before creating
   the bucket, so that they name it.

## 3. Android

1. **Project settings → Your apps → Add app → Android**, package name `com.towalong.app`.
2. Add your signing certificate's **SHA-1 and SHA-256** to that app. Phone and Google sign-in both
   fail without them. For debug builds, run `./gradlew :androidApp:signingReport`.
3. Download `google-services.json` into `androidApp/`. Do this after enabling Google and adding the
   fingerprints, or download it again.
4. Build and run. Google sign-in needs a device or emulator with Google Play and a Google account.

## 4. iOS

1. **Add app → iOS**, bundle ID: the `PRODUCT_BUNDLE_IDENTIFIER` shown in Xcode under
   **Signing & Capabilities** (it is set in `iosApp/Configuration/Config.xcconfig`).
2. Download `GoogleService-Info.plist` into `iosApp/iosApp/`. Xcode picks it up from the folder.
3. In `iosApp/Configuration/Config.xcconfig` set:
   - `GOOGLE_URL_SCHEME` to `REVERSED_CLIENT_ID` from `GoogleService-Info.plist`
   - `FIREBASE_URL_SCHEME` to the **Encoded App ID** under **Project settings → your iOS app**
4. Open `iosApp` in Xcode and wait for the Swift packages to resolve (the first time takes a few minutes).

`iosApp/KotlinMultiplatformLinkedPackage` links the Firebase Apple SDK. It is generated; if Xcode says the
Swift package linkage is out of date, regenerate it on the Mac and build again:

```bash
XCODEPROJ_PATH="$PWD/iosApp/iosApp.xcodeproj" ./gradlew :shared:integrateLinkagePackage
```

## 5. Analytics and Crashlytics

Enable **Google Analytics** on the project (offered when you create it) and open **Crashlytics** once in the
console. Both then work with no more setup.

- Events: `login` (with the method), `account_set_up` (with the role) and `company_applied`. The only identifier
  sent is the Firebase user id: no names, emails, phone numbers or places.
- Android uploads its symbol mappings in the build; iOS uploads dSYMs from the "Upload Crashlytics
  symbols" build phase. A Kotlin crash on iOS may show a less helpful stack than a Swift one.
- Crashlytics shows a new app only after a first crash arrives from a run without the debugger attached.

## 6. Push notifications

The app asks permission after sign-in and saves the phone's token under `users/{uid}/devices`. **Nothing
sends notifications yet**: that needs a server function. To try delivery, use
**Messaging → New campaign → Send test message** with the id copied from Firestore (the document name under
`devices`). Android registers a Firebase installation ID, so a server has to send to `fid`; iOS registers an
FCM token, so it sends to `token`. The `platform` field says which.

- Android needs nothing more. Test on a device or an emulator with Google Play.
- iOS needs a paid Apple Developer account and a real iPhone:
  1. In Xcode, **Signing & Capabilities → + Capability → Push Notifications**.
  2. In the Apple developer site, create an **APNs key** (`.p8`).
  3. Upload it in **Firebase → Project settings → Cloud Messaging**.

  The capability is not committed because it stops the app being signed with a free Apple account.

## Admin panel

A web page for your team, in `admin/`. Each person signs in with Google and gets one role:

| | Owner | Manager | Reviewer | Support |
| --- | --- | --- | --- | --- |
| See towing companies | yes | yes | yes | yes |
| Open company documents | yes | yes | yes | |
| Approve or reject applications | yes | yes | yes | |
| Suspend companies and lift suspensions | yes | yes | | |
| See jobs and contact details | yes | yes | | yes |
| Cancel jobs | yes | yes | | yes |
| Add and remove admins, and set their roles | yes | | | |

The security rules enforce this table, not only the page.

### Set it up once

1. In **Project settings → Your apps**, add a **Web app** and tick Firebase Hosting. Nothing needs copying.
2. In **Firestore**, make the collection `admins`, with a document whose **id is your Google address in lower
   case** and one field, `role` (string) = `OWNER`.
3. Deploy (this builds the page, so Node must be installed):

```bash
firebase deploy --only hosting,firestore:rules,storage
```

The panel is then at `https://<project-id>.web.app`. Add everyone else from its **Team** tab. You can't change
or remove yourself, so there is always an owner.

### Suspending a company

**Companies → Suspend** shuts the company out of the app at once and takes its listing down. Lifting it puts
the company back as it was, so a company that was never approved goes back to waiting. A job it had already
accepted stays with it: cancel it from the **Jobs** tab.

### Trying it on your machine

```bash
npm --prefix admin ci && npm --prefix admin run build
```

```bash
firebase emulators:start --only auth,firestore,storage,hosting --project demo-towalong
```

Open `http://localhost:5050/?emulator`. Make the first owner in the emulator's database as above.

## What is stored

| Where | Fields |
|---|---|
| Cloud Storage `companies/{id}/` | driver's licence, vehicle registration and insurance, readable by that company and you |
| Cloud Storage `jobs/{customer id}/{job id}/` | up to four photos of the vehicle, readable by the customer and the trucks that could take the job |
| Cloud Storage `proof/{job id}/{company id}` | the driver's delivery photo, readable by the customer and that company |
| Authentication | phone number, or the Google account's name and email |
| `users/{uid}` | `name`, `phone`, `role` (`CUSTOMER` or `TOWING_COMPANY`, chosen once) |
| `companies/{uid}` | business name, truck, `status`, where it is taking jobs |
| `users/{uid}/devices/{token}` | `ANDROID` or `IOS`; removed on sign-out |

A listing lasts 1 hour. The app hides it after that, and the `stopOldListings` function deletes it (it runs
every 5 minutes, through Cloud Scheduler), so deploy both after changing either:

```bash
firebase deploy --only functions,firestore:rules
```

Taking a job takes the listing down too (`stopListingOfBusyTruck`, as well as the app). Closing the app does not.

Trips are in `trips/{provider id}` and tows in `jobs/{id}`. Names and phone numbers for a tow are in
`jobs/{id}/contacts`, readable only by the two sides once a truck has accepted. Any signed-in person can see
which trucks are listed and where they are heading, and any approved company can see an unclaimed request,
including its addresses.

## Good to know

- A phone sign-in and a Google sign-in are **separate accounts**, even for the same person. Linking them is
  not built.
- On iOS, without push set up (section 6), phone sign-in first shows a short browser check.
- Google's branding rules expect its logo on the "Continue with Google" button. Add the official asset
  before releasing.

## Sending test builds (Android)

[App Distribution](https://firebase.google.com/docs/app-distribution) emails testers a link to install the app.

1. In the Firebase console, open **App Distribution** and click **Get started** for the Android app.
2. Under **Testers & Groups**, add a group whose name (alias) is `testers` and put their email addresses in it.
3. Once per computer: `npm install -g firebase-tools`, then `firebase login`.
4. Once, make the release key, in the project folder. It asks for a password:

   ```bash
   keytool -genkeypair -v -keystore towalong-release.jks -alias towalong -keyalg RSA -keysize 2048 -validity 10000
   ```

5. Put a file named `keystore.properties` beside it:

   ```properties
   storeFile=towalong-release.jks
   storePassword=your password
   keyAlias=towalong
   keyPassword=your password
   ```

6. Add the key's SHA-1 and SHA-256 to the Android app in **Project settings**, or phone and Google sign-in will fail.
   `./gradlew :androidApp:signingReport` prints them, under `Variant: release`.
7. Each time: `scripts/distribute-android.sh "What to try"`. It sends the feature release build.

The version testers see, such as `Build: 2.5.0.1-payment(640065)`, comes from `version.properties`. Change
`versionNameSuffix` there (e.g. `-onboarding`) when you start on a new feature. There are three flavors: `feature`, `uat` and `prod`
(for example `./gradlew :androidApp:assembleProdRelease`). All use the same app ID and Firebase project.

**Back up the key and its password somewhere safe.** Neither is in the repository, and an app can only be updated by a
build signed with the same key.

### From GitHub instead of your computer

The **Send Android build to testers** workflow does the same, run by hand from the repository's **Actions** tab. The key
is not pushed: it is kept in the repository's encrypted secrets, with the other private settings. Make the key as above
(steps 4 and 6), then add these under **Settings → Secrets and variables → Actions**:

| Secret | What goes in it |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | the key file as text: `base64 -i towalong-release.jks \| pbcopy` on a Mac |
| `ANDROID_KEYSTORE_PASSWORD` | the key's password |
| `MAPBOX_PUBLIC_TOKEN` | your public Mapbox token, `pk.…` |
| `GOOGLE_MAPS_API_KEY`, `GOOGLE_MAPS_SERVICES_KEY` | only for [Google maps](maps.md) |
| `FIREBASE_SERVICE_ACCOUNT` | the whole JSON key of a service account with the **Firebase App Distribution Admin** role only |

The workflow expects the key's alias to be `towalong`, and one password for the store and the key, which is what
`keytool` gives.

