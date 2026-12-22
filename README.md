# Attendance Tracker

An offline-first attendance tracker. A Kotlin Android app (Jetpack Compose) records
who attended which center on which day, backed by a Node.js REST API and PostgreSQL.
The app works with no network at all — everything is stored locally in Room — and
synchronizes with the server whenever a connection is available.

Repository layout:

| Folder | What it is |
| --- | --- |
| `backend/` | Express + Prisma REST API (see `backend/README.md` for the full route list) |
| `mobile/` | Android app (package `com.example.attendance`) |
| `AGENTS.md` | Working rules for AI-assisted development |

## What the app does

- **Dashboard** — bar chart of attendees per center plus a comparison table.
- **Centers** — list of centers with people counts; admins can add, edit and delete.
- **People** — the people of one center; admins can add, edit and delete.
- **Attendance** — read-only list by date and center (present/absent), plus an
  admin-only **Take attendance** screen: pick a center and a date, tick checkboxes
  (pre-filled from existing records), "Mark all present", then save the whole day
  in one request.
- **Admin login** — admins sign in with a username/password (JWT); the app works
  as a read-only viewer with no login at all.
- **Offline** — the app reads and writes to a local Room database; it syncs at
  startup, at the tap of the Sync button, when the network comes back, every
  15 minutes in the background, and after every admin change.

## Architecture (three layers)

```
+----------------------------------------------------------+
|  L1  Presentation  (mobile/)                             |
|      Compose screens  +  ViewModels (StateFlow)          |
|      Dashboard / Centers / People / Attendance /         |
|      Login / Take attendance                             |
+---------------------------+------------------------------+
                            | calls
+---------------------------v------------------------------+
|  L2  Repositories  (mobile/data/repository)              |
|      SyncRepository   - download changes into Room       |
|      AdminRepository  - API write, then sync             |
|      SessionManager / SyncPreferences  (DataStore)       |
+------------+-----------------------------+---------------+
             |                             |
+------------v-------------+   +-----------v----------------+
|  L3a  Local source       |   |  L3b  Remote source        |
|  Room (SQLite)           |   |  Retrofit + OkHttp         |
|  centers, people,        |   |  JSON over HTTP,           |
|  attendance              |   |  Bearer token attached     |
+--------------------------+   +-----------+----------------+
                                           |
                            +--------------v---------------+
                            |  Backend  (separate process) |
                            |  Express + Prisma + JWT auth |
                            |  PostgreSQL                  |
                            +-----------------------------+
```

- **L1 Presentation** — every screen is a Composable; each screen has a ViewModel
  that exposes `StateFlow`s the UI collects. The top app bar (title, "Last synced",
  Sync button, login/logout) lives in `MainActivity.kt`.
- **L2 Repositories** — the only place that knows *when* to talk to the network.
  `SyncRepository` pulls changes; `AdminRepository` performs admin writes against
  the API (never Room directly) and then runs a sync so Room learns the result.
- **L3 Sources** — Room is the single source of truth for what the UI shows;
  Retrofit is the only way out to the network. `AppContainer` wires everything
  together (database, OkHttp/Retrofit, repositories, session).

## Data model

### PostgreSQL (backend, `backend/prisma/schema.prisma`)

| Table | Fields |
| --- | --- |
| `Center` | `id` uuid PK, `name`, `location?`, `createdAt`, `updatedAt`, `deletedAt?` |
| `Person` | `id` uuid PK, `fullName`, `centerId` → `Center`, `createdAt`, `updatedAt`, `deletedAt?` |
| `AttendanceRecord` | `id` uuid PK, `personId` → `Person`, `date` (DATE), `present` bool, `createdAt`, `updatedAt`, `deletedAt?`; **unique (`personId`, `date`)** — one row per person per day |
| `User` | `id` uuid PK, `username` unique, `passwordHash` (bcrypt), `role` (default `"ADMIN"`), `createdAt` |

`deletedAt` is a **soft delete** flag: rows are never removed from PostgreSQL.

### Room (mobile, `mobile/.../data/local/`)

| Table | Fields |
| --- | --- |
| `CenterEntity` | `id` PK (String), `name`, `location?`, `updatedAt` (ISO-8601) |
| `PersonEntity` | `id` PK, `fullName`, `centerId`, `updatedAt` (index on `centerId`) |
| `AttendanceEntity` | `id` PK, `personId`, `date` (`"yyyy-MM-DD"` string), `present` bool, `updatedAt` (indexes on `personId`, `date`) |

No `deletedAt` column locally: when sync reports a row with `deletedAt != null`,
the app deletes that row from Room instead.

### DataStore (mobile)

| File | Keys |
| --- | --- |
| `sync_preferences` | `last_sync_time` — ISO-8601 UTC timestamp of the last successful sync |
| `session_preferences` | `auth_token`, `auth_username`, `auth_role` — the admin session |

## Admin vs viewer access

**Viewer is the default.** With no login the app shows all read-only screens and
nothing else.

Enforced in two places — the server is the source of truth:

1. **Backend** (`backend/src/middleware/auth.js`) — every write route
   (`POST`/`PUT`/`DELETE` on `/api/centers`, `/api/people`, `/api/attendance`)
   is wrapped in `requireAdmin`: it verifies the `Authorization: Bearer <token>`
   JWT with `JWT_SECRET` and requires `role === "ADMIN"`
   (401 missing/invalid/expired token, 403 non-admin role). All `GET` routes and
   `POST /api/auth/login` are public. Errors are always `{ "error": "message" }`.
2. **App** —
   - `SessionManager` stores the token/username/role after login and exposes
     `session` and `isAdmin` (`role == "ADMIN"`) flows.
   - Every admin control is rendered only `if (isAdmin)`: the Add FABs on
     Centers/People, the edit/delete icons on each row, and the
     **Take attendance** button.
   - `AuthInterceptor` adds `Authorization: Bearer <token>` to every request and
     clears the session automatically when any response is 401.
   - Even if the UI were bypassed, the backend rejects writes without a valid
     admin token.

## Offline sync

1. **`lastSyncTime`** lives in DataStore. It is written **only after** a sync has
   fully succeeded, so it always marks a real high-water point.
2. A sync calls `GET /api/sync?since=<lastSyncTime>` (no `since` = everything).
   The response is `{ serverTime, centers, people, attendance }` containing every
   row **updated after `since`** — including soft-deleted rows
   (`deletedAt != null`).
3. The app applies the response in **one Room transaction** (all or nothing):
   - rows arriving with `deletedAt != null` are deleted from Room by id,
   - the rest are upserted, in order centers → people → attendance.
4. Only after the transaction succeeds is `serverTime` stored as the new
   `lastSyncTime`. The top bar's "Last synced" label is a live DataStore flow, so
   it updates after **every** sync — startup, button, network callback and the
   background worker alike.
5. If the network is down, the sync fails cleanly: local data is untouched and
   the snackbar shows *"Offline – showing saved data"*.
6. **Sync triggers:** app startup, the Sync button, a `ConnectivityManager`
   callback when the network becomes available, a WorkManager periodic task
   (every 15 minutes, only while `NetworkType.CONNECTED`), and finally after
   every successful admin write — `AdminRepository` always calls the API first
   and then syncs, so Room is only ever updated from server data.
7. **Soft deletes:** the backend never hard-deletes. Deleting a center cascades
   (`deletedAt` set on the center, its people and their records), deleting a
   person cascades to their records. Because those rows flow through
   `/api/sync` with `deletedAt` set, the app removes them locally on the next
   sync.

## Tech stack

| Side | Technologies |
| --- | --- |
| Backend | Node.js, Express 5, Prisma 6, PostgreSQL, bcryptjs, jsonwebtoken, zod, nodemon, dotenv, cors |
| Mobile | Kotlin, Jetpack Compose (Material 3), Navigation Compose, Room (KSP), DataStore, Retrofit 3 + OkHttp 5 + kotlinx-serialization-json, WorkManager, MVVM (`ViewModel` + `StateFlow`) |
| Build | Gradle (Kotlin DSL), Android Gradle Plugin, version catalog (`mobile/gradle/libs.versions.toml`); min SDK 26, target SDK 37 |

## Run everything locally (Windows)

### 0. Prerequisites

- **Node.js** LTS (includes npm)
- **PostgreSQL** running locally on port `5432`
- **Android Studio** (provides the Android SDK, an emulator, and the JDK used by Gradle)
- PowerShell

### 1. PostgreSQL

Create a database (any name/user works — put them in `DATABASE_URL` next step):

```powershell
psql -U postgres
```

```sql
CREATE DATABASE attendance;
\q
```

### 2. Backend

```powershell
cd C:\projects\attendance-app\backend
npm install
```

Create `backend\.env` (it is never committed; there is no `.env.example` in the
repo, so create the file yourself, e.g. `notepad .env`):

```ini
DATABASE_URL=postgresql://postgres:YOUR_DB_PASSWORD@localhost:5432/attendance
PORT=3000
JWT_SECRET=put-a-long-random-string-here
ADMIN_USERNAME=admin
ADMIN_PASSWORD=choose-a-password
```

Then create the tables, seed, and start the server:

```powershell
npx prisma migrate dev --name init   # creates the tables (first run)
npx prisma db seed                   # admin user + demo centers/people/attendance
npm run dev                          # restarts on change; npm start = plain node
```

The server listens on `http://0.0.0.0:3000`. Check it:

```powershell
Invoke-RestMethod http://localhost:3000/api/health
# { status = 'ok'; db = 'connected' }
```

The seed is safe to re-run (it upserts the admin and skips demo data if centers
already exist). The full API reference is in `backend/README.md`.

### 3. Android emulator

In Android Studio: **Tools → Device Manager → Create Device** (e.g. Pixel 7,
API 34+), then start it. The emulator reaches your laptop at **`10.0.2.2`** —
the app is already configured for `http://10.0.2.2:3000/`
(`mobile/.../data/remote/ApiConfig.kt`). On a physical device you would point
`BASE_URL` at your laptop's LAN IP instead.

### 4. Build and install the app

```powershell
cd C:\projects\attendance-app\mobile
# If Gradle complains about JAVA_HOME, use Android Studio's JBR:
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'

.\gradlew.bat assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

(Or open the `mobile/` folder in Android Studio and press **Run**.)

Keep the backend running while you use the app — but you don't have to: the app
starts offline, shows *"Offline – showing saved data"* if it can't reach the
server, and syncs automatically when a connection appears.

### 5. Try it

1. Launch the app — after the startup sync the Dashboard, Centers and Attendance
   fill with the seeded data, and the top bar shows **Last synced: …**.
2. Tap the **person icon** in the top bar, sign in with `ADMIN_USERNAME` /
   `ADMIN_PASSWORD` from `.env`. You now get the chip **Admin: admin**, Add/Edit/
   Delete controls, and **Take attendance** on the Attendance tab.
3. Tap the **sync icon** to sync manually; stop the backend and tap it again to
   see the offline message. Toggle airplane mode to watch the network-callback
   sync fire when connectivity returns.
4. Don't log in (or tap the logout icon) to see the app exactly as a viewer:
   read-only, no admin controls.

## Quick API check from PowerShell

```powershell
# Login
$login = Invoke-RestMethod -Method Post -Uri http://localhost:3000/api/auth/login `
  -ContentType 'application/json' `
  -Body '{"username":"admin","password":"YOUR_ADMIN_PASSWORD"}'
$login.token

# Download changes since a timestamp (or omit since for everything)
Invoke-RestMethod -Uri "http://localhost:3000/api/sync" | ConvertTo-Json -Depth 5
```
