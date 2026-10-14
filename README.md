# Bevy 3.0

A native Android app for organizers of [Bevy](https://bevy.com)-powered communities
(such as Google Developer Groups on `gdg.community.dev`). It rebuilds the legacy Bevy
organizer app in Kotlin and Jetpack Compose with **Material 3 Expressive**, and adds team
management and statistics the old app lacked.

It talks to the same Bevy REST API as the official apps. That API is not public; the
endpoints were mapped from the legacy app and are documented in
[`REVERSE_ENGINEERING.md`](REVERSE_ENGINEERING.md).

> Unofficial project, not affiliated with or endorsed by Bevy.

## Features

**Sign in**
- Enter your community's domain; the app discovers its API and sign-in options.
- Google SSO (via a Custom Tab) or username and password.

**Events**
- Upcoming and live events open for check-in, with banner, date and status.
- Live check-in progress per event (animated count and progress bar).
- Chapter logo and name in the top bar.

**Check-in**
- Attendee list with search, a collapsing event header and pull to refresh.
- Check people in with a tap, or by scanning their ticket QR code.
- Undo a mistaken check-in (with confirmation).
- Add walk-in attendees, optionally checking them in straight away.
- Event images morph from the event card into the check-in screen (shared-element transition).

**Team**
- Chapter team list with roles.
- Add members by searching the community by name, and assign roles such as Check-in Staff.
- Change roles or remove members.

**Stats**
- Chapter KPIs: members, upcoming events, events held, tickets sold, average check-ins.
- Event pipeline by status, and how many of the last 12 months had events.
- Past events attendance: registered vs checked in, overall and per event.

Actions are shown only when your chapter role allows them (e.g. adding attendees or
managing the team).

## Tech

Kotlin, Jetpack Compose, Material 3 Expressive (material3 1.5), Navigation Compose,
Retrofit + kotlinx.serialization, DataStore, CameraX + ML Kit (QR scanning), Coil.
Min SDK 24, target SDK 37.

## Build

Requires JDK 17+ (21 recommended) and the Android SDK with platform 37.

```bash
cd android
./gradlew :app:assembleDebug     # debug APK in app/build/outputs/apk/debug/
./gradlew :app:testDebugUnitTest # unit tests
```

Architecture, toolchain details and known gaps: [`android/README.md`](android/README.md).
