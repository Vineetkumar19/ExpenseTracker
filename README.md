# Paisa — Personal UPI Expense Tracker (Web)

A personal finance web app: one unified ledger across every UPI app and card, recurring
commitments tracked separately from day-to-day spending, monthly/yearly analytics, a
downloadable PDF report — and **automatic transaction import from bank SMS and email**.

- **Frontend:** React + TypeScript + Vite (hand-written CSS design system)
- **Backend:** Spring Boot 3 (Java 17) + Spring Data JPA
- **Database:** MySQL 8

## Automatic import — how it works

| Channel | Priority | Why |
|---|---|---|
| **SMS** | **Primary** | Every Indian bank texts you for every debit/credit, on every card and UPI app. |
| Email | Backup | Only some banks email every transaction, but it catches things like card statements. |

Both channels feed the **same** parser and de-duplication logic:

```
SMS / Email → sender rule match → junk filter → amount + type + merchant → de-dup → ledger
```

**De-duplication.** If the same payment arrives on both channels, SMS wins: the row created
from email is upgraded in place rather than counted twice. Anything you entered manually is
never overwritten. Matching is on amount + direction within a 3-day window
(`INGEST_DEDUP_WINDOW_DAYS`), and every message is keyed by a unique id so re-delivery is a no-op.

**Junk filter.** A message must clear an ignore-list (OTPs, promos, "available balance is…",
loan offers) *and* contain an explicit debit/credit word before it can become a transaction.
A missed transaction is annoying; a fabricated one is much worse.

Pre-loaded rules ship for **SBI, Axis and slice** (plus HDFC, ICICI, Kotak), on both channels.
Bank message formats vary and change, so treat these as a strong starting point — the
**Auto-Import** page shows exactly what happened to every message and lets you tune any rule.

## Prerequisites

- Java 17+ and Maven 3.9+
- Node.js 18+ and npm
- MySQL 8 running locally

## 1. Database

```sql
CREATE DATABASE expense_tracker CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

Tables are created and migrated automatically on startup (`hibernate.ddl-auto=update`).

> Upgrading from an earlier build? The old `email_rules` / `processed_emails` tables are
> replaced by `ingestion_rules` / `processed_messages`. The old ones are simply left behind
> and unused — drop them if you like.

## 2. Backend

```powershell
cd backend

$env:DB_URL="jdbc:mysql://localhost:3306/expense_tracker?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Kolkata"
$env:DB_USERNAME="root"
$env:DB_PASSWORD="yourpassword"

# Enables the SMS endpoint. Use any long random string - the phone sends it back as a header.
$env:INGEST_TOKEN="<your-ingest-token>"

mvn spring-boot:run
```

Runs on **http://localhost:8080** and seeds default categories, payment sources and bank rules
on first start.

## 3. Frontend

```powershell
cd frontend
npm install
npm run dev
```

Opens on **http://localhost:5173** and proxies `/api/*` to the backend.

## 4. SMS forwarding (the important one)

Your phone forwards bank SMS to the backend over your local network. Any SMS-forwarding app
works; free options on Android include **SMS to URL Forwarder** (F-Droid, open source) and
**MacroDroid**/**Tasker**.

**Find your PC's LAN IP** (`ipconfig` on Windows → the IPv4 address, e.g. `192.168.1.7`).
Phone and PC must be on the same Wi-Fi.

Configure the app with:

| Setting | Value |
|---|---|
| URL | `http://192.168.1.7:8080/api/ingest/sms` |
| Method | `POST` |
| Content-Type | `application/json` |
| Header | `X-Ingest-Token: <the INGEST_TOKEN you set>` |
| Body | `{"sender":"%from%","body":"%text%"}` |

The placeholder names differ per app (`%from%` / `%sender%`, `%text%` / `%message%`) — check
its documentation. Optionally include `"receivedAt":"2026-08-23T14:30:00"`; it defaults to now.

Restrict forwarding to your bank senders (SBI, AXISBK, SLICE…) so you aren't shipping every
personal message to the app.

Two things to know: the backend must be running when the SMS arrives (there's no queue on the
phone side), and this is plain HTTP on your own LAN — fine at home, but don't expose port 8080
to the internet without putting HTTPS in front of it.

Test the endpoint without a phone:

```powershell
curl -X POST http://localhost:8080/api/ingest/sms `
  -H "Content-Type: application/json" `
  -H "X-Ingest-Token: <your-ingest-token>" `
  -d '{\"sender\":\"AD-SBIUPI\",\"body\":\"Dear UPI user A/C X1234 debited by Rs.200.0 on date 23Aug26 trf to SWIGGY Refno 123456789\"}'
```

You should get `{"status":"CREATED"}` and see the transaction appear.

## 5. Email import (optional backup channel)

1. Turn on 2-Step Verification: https://myaccount.google.com/security
2. Create an App Password: https://myaccount.google.com/apppasswords (16 characters)
3. Enable IMAP in Gmail → Settings → Forwarding and POP/IMAP

```powershell
$env:EMAIL_SYNC_ENABLED="true"
$env:EMAIL_ADDRESS="you@gmail.com"
$env:EMAIL_APP_PASSWORD="the16charapppassword"
```

Polls every 5 minutes, looking back 3 days. Strictly read-only — no flags set, nothing moved
or deleted. The Auto-Import page has a **Sync email now** button for an immediate check.

## Environment variables

| Variable | Default | Purpose |
|---|---|---|
| `DB_URL` / `DB_USERNAME` / `DB_PASSWORD` | localhost / root / empty | MySQL connection |
| `INGEST_TOKEN` | *(empty — SMS off)* | Shared secret for the SMS endpoint |
| `INGEST_DEDUP_WINDOW_DAYS` | `3` | Days either side to match a duplicate payment |
| `EMAIL_SYNC_ENABLED` | `false` | Turn on email polling |
| `EMAIL_ADDRESS` / `EMAIL_APP_PASSWORD` | empty | Gmail address + App Password |
| `EMAIL_POLL_INTERVAL_MS` | `300000` | How often to poll (ms) |
| `EMAIL_LOOKBACK_DAYS` | `3` | How far back each poll scans |
| `CORS_ORIGINS` | `http://localhost:5173` | Allowed frontend origins |
| `SEED_DEFAULTS` | `true` | Seed categories/sources/rules on startup |

## Features

- Transaction ledger with search, filters (category, source, type, date range, amount range), pagination
- Recurring payments as committed spend, normalised to a monthly figure (weekly ×4.33, yearly ÷12)
- Budget: Total → Committed recurring → Variable allowance → Remaining, with overspend handling
- Dashboard: month summary, budget progress, scrollable upcoming-recurring and recent-transaction lists
- Analytics: expense/income toggle driving the daily trend, category donut, top merchants/sources
- Compare: two monthly PDF reports in, a full month-vs-month breakdown out (see below)
- Monthly PDF report generated backend-side, so it always agrees with the dashboard

## Monthly reset workflow

The free hosted Postgres instance expires roughly every 30 days, so this app is
built around that rather than pretending otherwise:

1. At the end of each month, download the PDF report from **Reports**.
2. Let the database lapse (or clear it) and start the next month clean.
3. To look across months, go to **Analytics → Compare** and upload two of those
   PDFs. You get totals, per-category and per-merchant movement, what was new,
   what stopped, and a written summary of what actually changed.

Each report carries its own figures inside the PDF file, so a comparison never
touches the database and keeps working years later. Keep the PDFs somewhere you
won't lose them — they are the only long-term record.

> There is deliberately no "Yearly" view. Building one from stored rows would
> show an empty or misleading year given the monthly reset, so cross-month
> analysis lives in Compare, where the data actually survives.
>
> Reports downloaded **before** this feature existed do not carry the embedded
> figures. Re-download any month you still have live data for.
- Merchant-keyword category prediction (Swiggy → Food), always overridable
- Auto-Import: SMS + email rules, activity log, per-rule tuning

## Project structure

```
expense-tracker/
├── backend/
│   └── src/main/java/com/expensetracker/
│       ├── entity/        # JPA entities
│       ├── repository/    # Spring Data repositories
│       ├── service/       # transactions, recurring, budget, analytics, PDF report
│       ├── ingest/        # SMS + email ingestion, shared parser, de-duplication
│       ├── controller/    # REST endpoints
│       ├── dto/           # request/response DTOs
│       ├── mapper/ exception/ config/
└── frontend/
    └── src/
        ├── pages/         # Dashboard, Transactions, Recurring, Budget, Analytics, Reports, Auto-Import, Settings
        ├── components/    # shared UI
        ├── api/           # typed API clients
        └── types/         # shared TypeScript types
```

## Build verification

The frontend is built and type-checked (`npm run build`) as part of development. The backend
is written against standard Spring Boot 3 / Spring Data JPA / Jakarta Mail / OpenPDF
conventions and machine-checked for structural consistency (imports resolve, builder chains
match entity fields, accessors exist, enum switches are exhaustive, regex literals compile).
The SMS/email parsing rules were validated against real-world message formats from SBI, Axis,
slice, HDFC and ICICI, including the OTP/promo/balance messages that must *not* import.

Maven Central isn't reachable from the environment this was written in, so `mvn spring-boot:run`
on your machine is the first real compile. If anything trips, send me the error and I'll fix it.
