# Attendance API (backend)

Node.js + Express + Prisma + PostgreSQL REST API for the attendance app.

## 1. Install

```powershell
cd backend
npm install
```

## 2. Configure

Copy the example file and fill in your own values (never commit `.env`):

```powershell
Copy-Item .env.example .env
```

| Key | Meaning |
| --- | --- |
| `DATABASE_URL` | PostgreSQL connection string, e.g. `postgresql://user:password@localhost:5432/attendance` |
| `PORT` | Port the server listens on (default `3000` if unset) |
| `JWT_SECRET` | Secret used to sign login tokens — use a long random string |
| `ADMIN_USERNAME` | Username created by the seed script |
| `ADMIN_PASSWORD` | Password for that user (hashed by the seed script) |

## 3. Create the tables and seed

```powershell
npx prisma migrate dev    # creates tables in the database
npx prisma db seed        # creates the admin user + demo centers/people/attendance
```

The seed is safe to run more than once.

## 4. Run

```powershell
npm run dev               # development, restarts on change
npm start                 # production, plain node
```

The server listens on `http://0.0.0.0:3000`. The Android emulator reaches it at
`http://10.0.2.2:3000`.

## 5. API routes

Access: **public** = no token needed, **admin** = `Authorization: Bearer <token>`.

| Method | Path | Access | Purpose |
| --- | --- | --- | --- |
| GET | `/api/health` | public | Health check, also pings the database |
| POST | `/api/auth/login` | public | Exchange username/password for a JWT (12h) |
| GET | `/api/auth/me` | admin | Return the logged-in user's username and role |
| GET | `/api/centers` | public | List non-deleted centers, ordered by name |
| POST | `/api/centers` | admin | Create a center (409 on duplicate name) |
| PUT | `/api/centers/:id` | admin | Rename/move a center |
| DELETE | `/api/centers/:id` | admin | Soft-delete a center, its people and their records |
| GET | `/api/people` | public | List people (optional `?centerId=`), ordered by fullName |
| POST | `/api/people` | admin | Create a person |
| PUT | `/api/people/:id` | admin | Rename/move a person |
| DELETE | `/api/people/:id` | admin | Soft-delete a person and their attendance records |
| GET | `/api/attendance` | public | List records; filters `?date=`, `?from=&to=`, `?centerId=` |
| POST | `/api/attendance/bulk` | admin | Save one day's marks for many people (upsert) |
| DELETE | `/api/attendance/:id` | admin | Soft-delete one attendance record |
| GET | `/api/sync` | public | Download changes; optional `?since=<ISO timestamp>` |

Errors are always JSON: `{ "error": "message" }`. Unknown paths return 404 in the
same format.

## 6. Examples

### Login

```powershell
curl -X POST http://localhost:3000/api/auth/login `
  -H "Content-Type: application/json" `
  -d '{"username":"admin","password":"YOUR_ADMIN_PASSWORD"}'
```

```json
{
  "token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
  "username": "admin",
  "role": "ADMIN"
}
```

### Bulk attendance

```powershell
curl -X POST http://localhost:3000/api/attendance/bulk `
  -H "Content-Type: application/json" `
  -H "Authorization: Bearer YOUR_TOKEN" `
  -d '{"date":"2026-12-21","records":[{"personId":"PERSON_UUID_1","present":true},{"personId":"PERSON_UUID_2","present":false}]}'
```

```json
{ "date": "2026-12-21", "saved": 2 }
```

### Sync

```powershell
curl "http://localhost:3000/api/sync?since=2026-12-20T00:00:00.000Z"
```

```json
{
  "serverTime": "2026-12-21T12:34:56.789Z",
  "centers": [
    { "id": "…", "name": "Central", "location": "Central district", "updatedAt": "2026-12-20T10:00:00.000Z", "deletedAt": null }
  ],
  "people": [
    { "id": "…", "fullName": "Amina Yusuf", "centerId": "…", "updatedAt": "2026-12-20T10:00:00.000Z", "deletedAt": null }
  ],
  "attendance": [
    { "id": "…", "personId": "…", "date": "2026-12-21", "present": true, "updatedAt": "2026-12-21T08:00:00.000Z", "deletedAt": null }
  ]
}
```

Without `since`, `/api/sync` returns all live rows. With `since`, it returns every
row updated after that time, including soft-deleted ones (so the app can remove
them locally).
