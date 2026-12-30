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

## Approving a towing company

A company hands in its driver's licence, vehicle registration and insurance with its application, and is
`PENDING`. To review one:

1. Open **Storage → companies → (the company's id)** and check all three files.
2. Open **Firestore → companies → (the same id)** and change `status` to `APPROVED` or `REJECTED`.

The app updates on its own. A rejected company can send its application again. Only you can approve: the
rules stop the app from setting `status` to anything but `PENDING`, and stop an approved company from
replacing its documents. To make a company hand them in again, set `status` back to `PENDING` and delete its
`documents` field.

## Suspending a towing company

In **Firestore → companies → (its id)**, change `status` to `SUSPENDED`. The app shows the company an
"Account suspended" screen at once, and the rules stop it listing, taking or working jobs, or applying again.
Set `status` back to `APPROVED` to lift it.

Also delete its document under **Firestore → trips**, if there is one: the app only removes the listing itself
once the company next opens it. A job it had already accepted stays with it, so tell that customer to cancel.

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
