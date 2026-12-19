# Fika

Fika is a ride-hailing service for Tanzania, built as two native Android apps that talk to a shared REST backend.

- **`app/`** — the passenger app: register, pick a destination, choose a vehicle (Boda, Bajaj or Car), watch the driver approach on a Mapbox map, and rate the trip.
- **`driver/`** — the driver app: go online, receive ride requests, accept, and drive the trip to completion.

Both are written in Kotlin with Jetpack Compose and Material 3.

## Status

Working prototype. Booking runs end to end against a backend, but there is no authentication yet and the backend lives in a separate project. See the [build roadmap](#roadmap) below.

## Tech stack

| Area | Choice |
| --- | --- |
| Language | Kotlin 2.2 |
| UI | Jetpack Compose, Material 3 |
| Maps | Mapbox Maps SDK v11 + Search Box & Directions APIs |
| Location | Google Play Services (fused provider) |
| Async | Kotlin coroutines + `StateFlow` |
| Build | Gradle 9.6, AGP 9.5, version catalog, JDK 25 toolchain |
| Min / target SDK | 24 / 37 |

## Project layout

```
app/        Passenger app
  domain/   Pure business rules (fares, frequent places) — unit-tested, no Android deps
  data/     Repositories: ride API, account, location, places, routes, history
  ui/       Compose screens + PassengerViewModel
driver/     Driver app (own API client, screens and view model)
gradle/     Version catalog (libs.versions.toml) and wrapper
```

## Getting started

### 1. Prerequisites

- Android Studio (latest stable) and a device or emulator on API 24+.
- A [Mapbox](https://account.mapbox.com/) account.

### 2. Secrets

Secrets are kept out of git. Create two files:

**`local.properties`** in the project root:

```properties
sdk.dir=/path/to/Android/sdk
# Mapbox public token (pk.*)
MAPBOX_ACCESS_TOKEN=pk.your_public_token
# Backend base URL. 10.0.2.2 is the host machine as seen from the emulator.
FIKA_API_BASE_URL=http://10.0.2.2:8080/api/
```

**`~/.gradle/gradle.properties`** (your Gradle home, not the project) with a Mapbox
secret download token that has the `DOWNLOADS:READ` scope, so Gradle can fetch the
Mapbox SDK:

```properties
MAPBOX_DOWNLOADS_TOKEN=sk.your_secret_download_token
```

### 3. Backend

The apps expect a REST backend (not in this repo) exposing, among others:

- `POST /api/passengers`, `POST /api/rides`, `GET /api/rides/{id}`, `POST /api/rides/{id}/rating`
- `GET /api/drivers`, `GET /api/drivers/{id}`, `POST /api/drivers/{id}/online`, `/location`, `/requests`, `/rides/{id}/{accept|start|complete}`

Point `FIKA_API_BASE_URL` at your running server.

### 4. Build and run

```bash
./gradlew :app:installDebug      # passenger app
./gradlew :driver:installDebug   # driver app
```

## Tests

```bash
./gradlew test        # unit tests (domain rules + wire parsing)
./gradlew lintDebug   # Android Lint
```

CI (`.github/workflows/ci.yml`) runs both on every push and pull request. It needs two
repository secrets: `MAPBOX_DOWNLOADS_TOKEN` and `MAPBOX_ACCESS_TOKEN`.

## Roadmap

The professional build is planned in six phases — foundations, bug fixes, a shared
module restructure, authentication, real-time tracking, and product polish (Swahili,
accessibility, mobile-money payments). See the code-review document for the full plan
and the target architecture.

> **Note:** the application ID is still `com.example.fikaapp`, which Google Play rejects.
> Pick a real ID (for example `com.menyendoye.fika`) before the first release.
