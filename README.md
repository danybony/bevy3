# Bevy 3.0

A native Android app for organizers of [Bevy](https://bevy.com)-powered communities
(such as Google Developer Groups on `gdg.community.dev`). It rebuilds the legacy Bevy
organizer app in Kotlin and Jetpack Compose with **Material 3 Expressive**, and adds team
management and statistics the old app lacked.

It talks to the same Bevy REST API as the official apps. That API is not public; the
endpoints were mapped from the legacy app.

> **Unofficial project.** Not affiliated with, endorsed by, or connected to Bevy Labs, Inc.
> or Google. Provided as is, without warranty. See [Disclaimer](#disclaimer).

<p align="center">
  <img src="docs/screenshots.png" alt="Screenshots: sign in, events, check-in, adding a walk-in attendee, editing an event, team, stats and past events attendance" width="900">
</p>

<p align="center"><sub>Screenshots use made-up data.</sub></p>

## Install

Download the APK from the [latest release](https://github.com/danybony/bevy3/releases/latest)
and install it on an Android 7.0+ device (you may need to allow installs from your browser or
file manager). Each release also lists a SHA-256 checksum.

Earlier test builds were signed with a different key, so if you installed one of those,
uninstall it once before installing a release.

## Features

**Sign in**
- Opens on the sign-in options of Google Developer Groups (`gdg.community.dev`), or of the
  last community you used; another Bevy community is one tap away.
- After sign-in your chapter is picked from your chapter teams. On more than one, tap the
  chapter name or logo to switch chapter.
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

## Disclaimer

This is an independent, community-made project. It is **not affiliated with, endorsed by,
sponsored by, or in any way officially connected to Bevy Labs, Inc.** ("Bevy"), Google, or
Google Developer Groups. "Bevy", "Google Developer Groups", "GDG" and any related names and
logos are trademarks of their respective owners and are used here only to describe what the
app works with.

The app uses Bevy's private, undocumented API, which may change or stop working at any time,
and using it may be subject to Bevy's terms of service. You are responsible for how you use
it and for the data you access with your own account.

The software is provided **"as is", without warranty of any kind**, express or implied. The
authors are not liable for any claim, damages or other liability arising from its use,
including loss or corruption of data in your Bevy chapter.

## License

Copyright 2026 Daniele Bonaldo

Licensed under the Apache License, Version 2.0. See [`LICENSE`](LICENSE).
