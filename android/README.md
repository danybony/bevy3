# Bevy 3.0 — Android

A native **Kotlin + Jetpack Compose** rebuild of the Bevy organizer app, using
**Material 3 Expressive**. It talks to the same Bevy REST backend as the legacy
app (see [`../REVERSE_ENGINEERING.md`](../REVERSE_ENGINEERING.md) for the full
endpoint map) and adds the features the old app lacked.

## Features

| Area | Screen | Backend |
|------|--------|---------|
| Sign in | Community discovery → Google SSO (Custom Tab) or password | `client/discovery`, `auth_token/` |
| Events | Check-in events with live check-in progress; chapter logo in the top bar | `event/?checkin=True`, `chapter/{id}/` |
| Attendees + check-in | Search, collapsing header, pull to refresh, tap or QR check-in (CameraX + ML Kit), undo | `attendee/`, `PUT attendee/checkin/` |
| Add attendee | Walk-in registration, optional immediate check-in | `POST attendee/?event=&chapter=` |
| **Team** (new) | Chapter team list with roles; change role / remove | `chapter/{id}/team/` |
| **Add team member** (new) | Community member search, assign a role (e.g. Check-in Staff) | Algolia user index, `POST chapter/{id}/team/` |
| **Statistics** (new) | Chapter KPIs, event pipeline, active months, past-events attendance | `chapter/{id}/`, `event/` `status_counter`, `event/?status=Completed` |

Screens and actions are gated on `chapter/{id}/my-permission/` (e.g.
`attendee.checkin`, `attendee.add`, `chapterteam.add/change/delete`) and, on top
of that, on the user's role on the chapter (`data/ChapterRole.kt`, read from
`user/me/` and refreshed each time the app resumes):

| Role | Tabs | Events | Team | Check-in + add attendees |
|------|------|--------|------|--------------------------|
| Organizer | All | Create, edit | Add, change, remove | Yes |
| Team Member | Events, Stats (Bevy refuses them the team list) | View | – | Yes |
| Check-in Staff, or any other role | Events only, no navigation bar | View | – | Yes |

## Architecture

- **UI**: Jetpack Compose, **Material 3 Expressive** (material3 1.5.0-beta01):
  `MaterialExpressiveTheme` + `MotionScheme.expressive()`, dynamic color (brand
  fallback < Android 12), increased corner scale, emphasized type weights.
  Official expressive components: `ContainedLoadingIndicator` / `LoadingIndicator`,
  `LinearWavyProgressIndicator` / `CircularWavyProgressIndicator`,
  `SegmentedListItem`, `MaterialShapes` (cookie / sunny / soft-burst … via
  `ui/theme/Shape.kt`), shape-morphing buttons (`ButtonDefaults.shapes()`),
  `MediumExtendedFloatingActionButton`, `MediumFlexibleTopAppBar`.
- **Navigation**: Navigation-Compose with type-safe routes. Root graph (home ↔ attendee detail)
  inside a `SharedTransitionLayout`: the event banner morphs (bounds + corner radii) from its card
  into the detail header, and the title follows (`ui/common/SharedTransitions.kt`). Home = `ShortNavigationBar`
  for Events / Team / Stats under a collapsing `MediumFlexibleTopAppBar` (tab title + chapter subtitle).
- **Stats**: chapter KPIs, event-status pipeline, and **past-events attendance**
  (registered vs checked in) from `event/?status=Completed&order_by=-start_date`,
  using the counts carried on each event (`total_attendees` / `total_rsvps_sold` /
  `total_tickets_sold`, `checkin_count`).
- **State**: one `ViewModel` per screen, `StateFlow` + `collectAsStateWithLifecycle`.
- **Data**: Retrofit + OkHttp + kotlinx.serialization. `ApiFactory` injects the
  Bevy headers (`Authorization: Token …`, `Accept: application/json; version=bevy.1.0`).
  `BevyRepository` owns the session and rebuilds the tenant API when the
  `api_root` changes (multi-tenant discovery).
- **Session**: `SessionStore` (DataStore) persists token + api_root + chapter.
- **DI**: a tiny manual `AppContainer` (no Hilt/kapt) to keep the build lean.

```
data/
  model/Models.kt        DTOs mirroring the API
  net/Apis.kt            DiscoveryApi + BevyApi (Retrofit)
  net/ApiFactory.kt      Retrofit/OkHttp builders + auth headers
  SessionStore.kt        DataStore persistence
  BevyRepository.kt      session + all API calls (+ Roles ids)
ui/
  login/ events/ attendees/ checkin/ team/ stats/   feature packages
  main/MainScaffold.kt   nav host + bottom bar
  theme/                 M3 Expressive color / type / shape
```

## Build & run

Toolchain: **AGP 9.4.1** (built-in Kotlin, no kotlin-android plugin), **Gradle 9.8.1**,
**Kotlin 2.4.21**, compose-bom 2026.09.00, **compileSdk / targetSdk 37** (minSdk 24).
Needs a recent Android Studio or a JDK **17+** + Android SDK with platform 37.
If your default JDK is too new for Gradle, set `org.gradle.java.home` in
`gradle.properties` (a commented example is there) or run with `JAVA_HOME`
pointing at JDK 21. Verified building here with Azul Zulu 21.

```bash
# from this directory
./gradlew :app:assembleDebug        # build the debug APK (verified green)
./gradlew :app:installDebug         # install on a connected device/emulator
```

`local.properties` must point at your SDK (`sdk.dir=…`); Android Studio writes
it automatically.

## Known scaffold gaps (wired for, not finished)

1. **SSO token capture** — implemented. Login opens the provider in a Custom Tab
   at `{login_url}?next=/mobile-app-redirect/bevygeneric`; after auth the Bevy
   backend serves that page, which redirects to `bevygeneric://token/<token>`,
   captured by `MainActivity`'s intent filter. The scheme **must** be
   `bevygeneric` — Bevy whitelists it server-side; an arbitrary scheme 404s on
   `/mobile-app-redirect/<scheme>/`. **Caveat:** the legacy app (`com.bevylabs`)
   also claims `bevygeneric://token`, so with both installed Android shows an app
   chooser on redirect — uninstall the legacy app, or pick this one. (Bevy would
   need to whitelist a dedicated scheme to avoid the clash.) Password login
   against `auth_token/` also works for communities that allow it.
2. **Add-team-member search** — done: the dialog searches community members by
   name via Algolia, the same index the dashboard uses. The secured key comes
   from `chapter/<id>/team/` (`algolia_key`, ~1-year validity, index read from
   the key's `restrictIndices`); the app id from `config/algolia/`. Search is
   community-wide (not limited to chapter members) and emails are masked.
3. **Token storage** — persisted via DataStore. For production wrap it with
   Keystore / `EncryptedSharedPreferences` (the legacy app used the secure
   enclave via expo-secure-store).
4. **Offline check-in queue** — the legacy app cached attendees and retried
   check-ins offline. Not yet ported; add a Room-backed queue behind
   `BevyRepository.setCheckedIn`.
5. **material3 is a beta** — `1.5.0-beta01` is the newest release and the
   first line with the Expressive APIs public (no stable 1.5 yet). Expressive
   APIs are `@ExperimentalMaterial3ExpressiveApi`; move to `1.5.0` stable when
   it ships and re-check for renames (1.5 already renamed `MenuAnchorType` →
   `ExposedDropdownMenuAnchorType` and made `ExposedDropdownMenu` an extension).
