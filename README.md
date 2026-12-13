# Trips-Android

A native Android front end for a self-hosted trip planner and flight tracker
(a small Flask app, "flightstatus", that follows flights via FlightAware AeroAPI
and Amtrak trains via API.SH). The app mirrors the web UI's look and adds real
push notifications for flight and train changes.

- Trips and itinerary: flights, trains, hotels, rental cars, activities, restaurants and more, with add / edit / delete
- Live flight status: departure and arrival boards in airport-local time, delays, terminal and gate
- Amtrak live status
- Push alerts through Firebase Cloud Messaging; tapping one opens the trip
- Check-in reminders on their own notification channel, with a button that opens the airline's check-in page
- Token-based sign-in; the token is stored encrypted with the Android Keystore
- You enter your own server address on the sign-in screen (HTTPS only)

Kotlin, Jetpack Compose, OkHttp. Min SDK 26.

## Install

Download the APK from the [latest release](../../releases/latest) and open it on your phone
(allow "install unknown apps" for your browser or file manager). The release is signed with the
project's release key. On first launch enter your server address, username and password.

Note: the published APK is wired to the maintainer's Firebase project, so push notifications
only work against a server configured with that project's key. To get push on your own server,
build the app yourself with your own Firebase project (below).

## Build it yourself

Requirements: Android Studio (or JDK 17+ and the Android SDK) and a Firebase project.

1. In the [Firebase console](https://console.firebase.google.com) create a project and register an
   Android app with package name `live.faucher.trips` (change `applicationId` in `app/build.gradle.kts`
   if you prefer another).
2. Download its `google-services.json` into `app/` (see `app/google-services.json.example`).
   This file is git-ignored.
3. `./gradlew :app:assembleDebug`

For a signed release, create a keystore and a git-ignored `keystore.properties`:

```
storeFile=/path/to/release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

then `./gradlew :app:assembleRelease`.

## Server side

The backend is a separate Flask app. This repo carries the changes the mobile app needs as a patch,
`server/flightstatus-mobile.patch` (apply with `patch -p1` or `git apply` from the server project root).
It adds:

- `POST /api/token`, `DELETE /api/token`: sign in with username and password and get a revocable bearer
  token (stored hashed, with a login rate limit); bearer auth works on every existing `/api/...` route
- `POST` / `DELETE /api/devices`: register a phone's FCM token
- `mobile.py`: sends FCM messages (HTTP v1) when a flight or train alert fires

Create a Firebase service-account key (Project settings, Service accounts), mount it read-only at
`/app/.fcm-service-account.json`, and keep it out of version control. Messages are data-only, and the app
builds the notification itself.

## Privacy and security notes

- The app talks only to the server address you enter, plus Firebase Cloud Messaging for push delivery.
- Put the server behind HTTPS; the app refuses plain `http://`.
- No analytics or crash reporting is included.

## License

MIT, see [LICENSE](LICENSE).
