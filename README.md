# Family Finder

Family Finder is a native Android app for consent-based family location sharing and ring alerts.

## Features

- Email/password accounts through Firebase Authentication.
- Family invitations by email with explicit accept/decline consent.
- Live location sharing through a foreground location service.
- Optional High accuracy mode with a Normal / battery-saving default.
- Family members can open a shared location in Maps.
- Free-version ring requests use Firestore realtime listeners and deliver vibration and ringtone while the receiving app is open.
- Members can revoke a connection, which immediately stops location access.
- Firestore security rules restrict location reads to accepted connections.

## Free-plan limitation

This version does not use Cloud Functions or a paid billing plan. A ring alert is delivered by the receiving device only while that app is open and its Firestore listener is active. Reliable background or closed-app ring alerts require Cloud Functions or another server and may require the Firebase Blaze plan.

## Tech stack

- Kotlin, AndroidX, Material Components.
- Firebase Authentication, Firestore and Cloud Messaging.
- Gradle 8.7, Android Gradle Plugin 8.5.2, compile SDK 34, min SDK 26.
- GitHub Actions builds unit tests and a debug APK.

## Firebase setup

1. Create a Firebase project and register an Android app with package name `com.familyfinder.app`.
2. Enable Email/Password authentication and Cloud Firestore. Cloud Messaging is optional for this free version.
3. Open Firebase project settings and copy the web app configuration values into `local.properties`.

```bash
cp local.properties.example local.properties
```

Fill in:

```properties
FIREBASE_API_KEY=
FIREBASE_APP_ID=
FIREBASE_PROJECT_ID=
FIREBASE_AUTH_DOMAIN=
FIREBASE_STORAGE_BUCKET=
FIREBASE_MESSAGING_SENDER_ID=
```

`local.properties` is ignored by Git. Do not commit Firebase credentials.

## Deploy Firestore rules

Install the Firebase CLI, sign in, select the project and deploy only the rules:

```bash
npm install -g firebase-tools
firebase login
firebase use YOUR_FIREBASE_PROJECT_ID
firebase deploy --only firestore:rules
```

No Cloud Functions deployment or paid plan is required.

## Build and install

With JDK 17 and Android SDK 34 installed:

```bash
./gradlew testDebugUnitTest assembleDebug
```

Install `app/build/outputs/apk/debug/app-debug.apk` on an Android device.

GitHub Actions runs the same checks and uploads `family-finder-debug-apk` as a workflow artifact. For Firebase sign-in and Firestore, the three mandatory GitHub Actions secrets are `FIREBASE_API_KEY`, `FIREBASE_APP_ID`, and `FIREBASE_PROJECT_ID`. `FIREBASE_AUTH_DOMAIN`, `FIREBASE_STORAGE_BUCKET`, and `FIREBASE_MESSAGING_SENDER_ID` are optional for this free version and may be blank. Without the three mandatory values, authentication remains unavailable.

## Use the app

1. Every family member creates an account using the email address they want to be invited with.
2. One member enters the other member's email and selects **Add family member**.
3. The invited member opens the app and accepts the invitation.
4. Each member enables **Share my live location** and grants location access.
5. Leave **High accuracy** off for Normal / battery-saving updates, or turn it on when precise GPS location is needed. High accuracy uses more battery.
6. For continuous background sharing, choose **Allow all the time** for location and allow notifications. Battery optimization may also need to be disabled for Family Finder.
7. With the receiving app open, use **Ring** on a connected member's card to send a vibration and ringtone alert.

Android can reset background location permission on some devices or after app updates. The app may ask for permission again. Enable notifications for ring alerts.

## Data model

- `users/{uid}`: basic profile readable by signed-in users so email invitations can find an account; only the owner can write it.
- `familyLinks/{linkId}`: pending, accepted, declined or revoked connections. Client writes are validated by security rules.
- `locations/{uid}`: live location written only by its owner and readable only by accepted connections.
- `fcmTokens/{uid}`: optional push token owned by the current user.
- `ringRequests/{requestId}`: accepted members can create a ring for a connected target; only the target can mark it seen.

## Verification

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```
