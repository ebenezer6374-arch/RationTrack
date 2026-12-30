# RationTrack

Ration quota, stock and complaint tracking. Spring Boot 3 + React + PostgreSQL, served as one app.
This is a portfolio/demo project, not connected to any government system. Do not store real ration card or Aadhaar data.

| Role | Can do |
|---|---|
| Cardholder | See quota and shop stock, file and track complaints, see purchases |
| Shopkeeper | Issue rations (quota and stock checked), add stock, view shop complaints |
| Officer | Dashboard, resolve complaints, add shops and users |

## Run locally
    docker compose up --build
Open http://localhost:8080. Demo logins: `shopkeeper` / `demo-pass-123`, `card1001` / `demo-pass-123`, `officer` / `officer-local-pass`.

## Tests
Needs an empty local database `rationtrack` (user and password `postgres`). Then `cd backend && mvn verify`.
Pushing to GitHub also runs them (Actions tab).

## Deploy free (Neon + Render)
1. Push this folder to a new GitHub repo and wait for the test run to pass.
2. Create a free PostgreSQL database on Neon (Singapore region is close to India).
3. On Render, choose New > Blueprint and select the repo.
4. Enter DB_URL as `jdbc:postgresql://HOST/DBNAME?sslmode=require` (use the direct, non-pooled host), then DB_USER, DB_PASSWORD and a strong ADMIN_PASSWORD.
5. Open the Render URL, log in as `officer`, add a shop and users.

For a public demo, set DEMO_DATA=true. Anyone can then use the demo passwords above, so keep it to sample data.
Free hosts sleep when idle: the first request is slow, and overdue complaints escalate when the app wakes.
Check current free-tier limits on each provider's site.

## REST API
All except login need `Authorization: Bearer <token>`.

| Method | Path | Role |
|---|---|---|
| POST | /api/login | anyone |
| GET | /api/items, /api/shops, /api/complaints | logged in (results depend on role) |
| GET | /api/quota | cardholder, shopkeeper (`?cardholderId=`) |
| GET | /api/transactions | cardholder, shopkeeper |
| GET | /api/stock, /api/cardholders | shopkeeper |
| POST | /api/stock | shopkeeper, officer |
| POST | /api/issue | shopkeeper |
| POST | /api/complaints | cardholder |
| PATCH | /api/complaints/{id} | officer |
| GET | /api/dashboard | officer |
| POST | /api/shops, /api/users | officer |

## Not built yet
Password change, login rate limiting, pagination, editing or deleting records. Add these before any real use.
