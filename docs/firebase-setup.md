# Firebase setup

You do this once. Until the two config files are added, the app runs in demo mode.

## 1. Create the project

In the [Firebase console](https://console.firebase.google.com):

1. **Add project**.
2. **Build → Authentication → Sign-in method**: enable **Email/Password**.
3. **Build → Firestore Database → Create database**, in production mode. Pick a Canadian region
   (`northamerica-northeast1`); it cannot be changed later.

## 2. Publish the security rules

Either paste `firebase/firestore.rules` into **Firestore → Rules** and press **Publish**, or:

```bash
npx firebase-tools deploy --only firestore:rules --project YOUR_PROJECT_ID
```

Until this is done the app can sign in but shows "Your account can't do that yet".

## 3. Android

1. **Project settings → Your apps → Add app → Android**, package name `com.towalong.app`.
2. Download `google-services.json` into `androidApp/`.
3. Build and run.

## 4. iOS

1. **Add app → iOS**, bundle ID: the `PRODUCT_BUNDLE_IDENTIFIER` shown in Xcode under
   **Signing & Capabilities** (it is set in `iosApp/Configuration/Config.xcconfig`).
2. Download `GoogleService-Info.plist` into `iosApp/iosApp/`. Xcode picks it up from the folder.
3. Open `iosApp` in Xcode and wait for the Swift packages to resolve (the first time takes a few minutes).

`iosApp/KotlinMultiplatformLinkedPackage` links the Firebase Apple SDK. If Xcode says the Swift package
linkage is missing or out of date, regenerate it on the Mac and build again:

```bash
XCODEPROJ_PATH="$PWD/iosApp/iosApp.xcodeproj" ./gradlew :shared:integrateLinkagePackage
```

## Approving a towing company

A new company is `PENDING`. After checking it, open **Firestore → companies → (its document)** and change
`status` to `APPROVED` (or `REJECTED`). The app updates on its own. Only you can do this: the rules stop
the app from changing `status`.

## What is stored

| Where | Fields |
|---|---|
| Authentication | email, password (hashed by Firebase) |
| `users/{uid}` | `name`, `phone`, `role` (`CUSTOMER` or `TOWING_COMPANY`, chosen once) |
| `companies/{uid}` | business name, truck, `status`, where it is taking jobs |
