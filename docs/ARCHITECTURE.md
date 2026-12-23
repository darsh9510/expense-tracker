# Expense Tracker: Architecture

**Status:** Locked on 4 December 2026 · Brought up to date for v1.9 (23 December 2026)
**Device:** Samsung Galaxy S25 (Android)
**Companion files:** `README.md` holds the functional requirements (what the app does). This file explains how it is built. `PLAN.md` is the build order, `DECISIONS.md` records every decision, and `DATABASE.md` (written in v0.1) describes every table.

This is a reference for coming back to later. It is written for someone with no app development experience, so every technical term is explained the first time it appears.

---

## 1. The big picture

The app is **local first**. Almost everything happens on the phone, and the cloud only keeps a copy and runs the AI.

| Part | What it is | What it does |
|---|---|---|
| **Phone app** | The Android app you install | All screens, the database and every calculation. Works fully offline. |
| **Supabase** | A free hosted Postgres database with login | Keeps a synced copy of your data so nothing is lost if the phone is. Handles sign in. |
| **One Edge Function** | A small program that runs in Supabase's cloud | Holds the AI key, sends your *summarised* data to the AI and returns the report. |
| **Groq** (Gemini Flash as fallback, D-26) | Free hosted AI models | Write the monthly report and answer AI chat questions. |
| **AMFI** | The public mutual fund NAV file | The app downloads it once a day to value your SIPs. |
| **GitHub** | Where the code lives | GitHub Actions builds a signed APK for each version, and you install it from GitHub Releases. |

**No Android Studio is needed.** The app is built in the cloud by GitHub Actions, and you only ever download and install the finished APK.

---

## 2. The technology stack

| Piece | Choice | Plain English |
|---|---|---|
| Language | **Kotlin** | Google's recommended language for Android apps. |
| Screens | **Jetpack Compose** | Google's modern way to draw screens in Kotlin. |
| Local database | **Room on SQLite, encrypted** | A database file on the phone. Encrypted, so it is unreadable without the app. |
| Cloud sync and login | **Supabase** with **Row Level Security** | Cloud copy of the data. Each user can only ever see their own rows. |
| AI gateway | **Supabase Edge Function** | The only place the AI key lives. The app never holds it. |
| AI models | **Groq**, **Gemini Flash** as fallback (D-26) | Free tiers. If Groq is down or over its limit, Gemini is used. Groq keeps nothing by default. |
| Charts | **Vico** | A chart library made for Jetpack Compose. |
| Background jobs | **WorkManager** | Android's reliable way to run tasks later, even after a restart. |
| Wiring | **Hilt** (dependency injection) | Automatically hands each part of the app the tools it needs, so parts stay loosely connected and easy to swap or test. |
| Code and builds | **Git, GitHub, GitHub Actions** | Version history, tagged releases and automatic signed APK builds. |

---

## 3. Inside the app: layers (Clean Architecture + MVVM)

The app is built in layers. Each layer only talks to the one below it, so any part can be replaced without breaking the rest.

1. **UI layer (screens).** Jetpack Compose screens. They only show information and pass on your taps. No calculations happen here.
2. **ViewModels.** Each screen has one. It holds what the screen is showing and survives things like rotating the phone. *MVVM* (Model, View, ViewModel) is the name of this pattern.
3. **Domain layer (the rules).** Pure business logic with no Android code in it: split maths, safe to spend, budget alerts, credit card cycles and so on. Because it is pure logic, it is the easiest part to test.
4. **Data layer (repositories).** Decides where data comes from: the local Room database, the sync engine, AMFI or the AI function. The layers above never need to know which.
5. **Background jobs (WorkManager).** Sync, creating recurring entries, NAV refresh, reminders and the daily backup.

*Clean Architecture* is the name for this "rules in the middle, details on the outside" layering.

---

## 4. Modular code

The code is split into separate **modules** (self-contained parts):

- **App module** (`app`): the app shell (bottom tabs and navigation), Settings, backup screens, the widget and its template buttons, quick add and the weekly recap notification. Navigation keeps a **trail** of the pages you opened (up to 20, saved with the screen), so Back always returns to the page you came from (spec 12.5); a page opened from a notification starts a new trail and goes back to its natural parent.
- **Feature modules** (`feature:`): transactions (entries, categories, tags, Home and its live editor, search, templates, recurring, Trash, the account and category pages, balance fixes, choosing many entries and the rules behind the weekly recap), accounts, splits (people, ledger, splits, loans, events, settle up, WhatsApp), investments (SIPs, live NAV), subscriptions, planning (budgets, goals, safe to spend, upcoming bills, 80C), reports (periods, charts, calendar, net worth, export), AI (summary, monthly review, chat), sync (Google sign-in, upload, restore).
- **Core modules (shared):** `core:database` (Room tables, DAOs, settings, backup), `core:designsystem` (colours, fonts, Material Symbols icons through `AppIcon`, common cards and buttons, vibrations, the press-and-hold entry menu and the saved glow), `core:common` (plain Kotlin helpers with no Android code: money formatting and sums in the amount box, card cycles, reminders and their wording (and notification buttons), chase reminders, the Paid button's rules, the Home layout, the page trail, month swiping, account balances by month, balance fixes, missed days, backup encryption).

A new feature becomes a new module, and a broken feature cannot take down the others.

---

## 5. Data design

These choices make the data correct today and ready for growth later.

- **Money is stored as whole paise.** ₹12.50 is saved as 1250. Decimals are never used for money, so totals never drift by a paisa.
- **Every row has the same five extra fields:**
  - a **UUID** (a unique id that can be created offline without clashing),
  - **created** and **updated** timestamps,
  - a **deleted** flag (powers the trash and restore),
  - a **user id** (ready for more users later).
  These make sync, trash, edit history and multi-user support work without a redesign.
- **One ledger table for splits, loans and settle-ups.** Every split, loan and repayment is a "who owes whom how much" line. Per-person balances are always calculated from this table, so they can never go out of sync.
- **Indexes on date, category and account.** An index is like a book's index: it lets reports find entries instantly, even with years of data.
- **The full schema is designed and created in v0.1.** Every table for every feature in the README exists from the first release. Later releases only build features on top of them.
- **Versioned database migrations.** If a later update still needs a database change, it is a small additive step (adding, never removing), numbered so it converts your existing data safely.
- **The schema lives in `DATABASE.md`.** It holds a table diagram and a plain English description of every table, for both the phone and the matching Supabase cloud tables. Both are designed together in v0.1, so the cloud can't drift from the phone.
- **Schema history and migration tests.** Room saves the layout of every database version as a file in Git. An automatic test upgrades every old version to the newest one and checks that the data survives.
- **Never wipe data.** Room's setting that deletes all data when an upgrade step is missing is switched off.
- **Expand and contract.** If something ever has to be renamed or removed, it happens in safe steps: add the new column, copy the data, switch the app over, and remove the old column only in a later release. That keeps rolling back safe.

---

## 6. Sync

- **Offline first.** Every change is saved on the phone straight away and marked as *pending*.
- **Sync job.** Pushes pending changes up and pulls newer ones down. It runs after each change when online, and every few hours otherwise. Sync starts only after you sign in with Google; signing in is optional.
- **Phone-only data.** Some rows never leave the phone: device settings (such as the theme and the cloud sign-in), NAV history and the sync bookkeeping tables.
- **Conflicts: last edit wins.** If the same entry was changed in two places, the most recent edit is kept.
- **Row Level Security (RLS).** A rule inside Supabase that means each user can only read and write their own rows. Adding more users later needs no rebuild.
- **Partner mode (v1.9).** Your partner never reads your tables. After each sync your own phone writes one *shared copy* (`partner_snapshots`): only the accounts and budgets you ticked, without people's names, and without notes unless you switched them on. The partner's app reads that one row (RLS lets only the linked person read it) and keeps it in a private file, never in their own tables, so it can't mix into their totals, backup, sync or AI. Links are made and ended only through cloud functions (`create_partner_code`, `link_partner`, `end_partner`).

---

## 7. Security

- **Encrypted local database** on the phone.
- **Login with Google** through Supabase (D-23).
- **The AI key lives only in the cloud function**, never inside the app.
- **The AI sees summaries only:** totals and categories, never individual raw entries or notes. People's names are replaced by "Person 1", "Person 2" and so on.
- **No SMS access.** Reading bank SMS was dropped (D-54): Play Protect blocks installing the app when it asks for SMS permission.

---

## 8. Storage size

The app stays small.

| Item | Estimate |
|---|---|
| One entry | About 300 to 500 bytes |
| One year (about 20 entries a day, about 7,000 entries) | About 3 to 5 MB, including edit history, splits and indexes |
| Ten years | Under about 50 MB |
| The app itself | About 10 MB (budget: under 15 MB, D-13, checked by CI) |
| **Total after one year** | **Under about 30 MB** |

What keeps it small:

- No receipt photos (excluded in the requirements). Photos are what usually fill storage.
- NAV history is saved only for funds you hold, not the whole AMFI list.
- Trash and old edit history can be cleaned up automatically after a set time, such as 90 days.
- Local backups keep only the last few copies.

---

## 9. Versions and releases

The app is built in stages. Each stage is a stable point you can roll back to.

| Version | Stage |
|---|---|
| v0.1 | Foundation (project setup, full database design with all tables, design system, build pipeline; the app lock was later removed, D-23) |
| v0.2 | Core money (transactions, categories, accounts, search, trash) |
| v0.3 | Splits (split methods, events, loans, balances, settle up) |
| v0.4 | Bills and income (credit card cycles, subscriptions, salary) |
| v0.5 | Reports (periods, comparisons, calendar, net worth, export) |
| v0.6 | Planning and investments (budgets, goals, safe to spend, SIPs, NAV, 80C) |
| v0.7 | Cloud sync and login (Google) |
| v0.8 | AI (monthly report and chat) |
| v0.9 | Polish (widget, quick add, reminders, dark mode, performance) |
| v1.0 | First complete release (released 11 December 2026) |
| v1.1 | Your own budget alert points, Home your way (live editor), docs brought up to date |
| v1.2 | Quicker every day: vibrations, no-spend days, a livelier reminder, templates on the widget, Back to where you were, Plan shortcuts and search everywhere, Add again, sums and Save and add another, swipe months, the saved glow |
| v1.3 | Know where you stand: a page for each account and each category, fix a wrong balance, compared with last month, running ahead, a weekly recap, catch up missed days, change many entries at once |
| v1.4 | Plan and people: budget pace, budget carry-over (database version 5), a Paid button on Coming up, remind me to chase someone, share a whole event on WhatsApp |
| v1.5 | Faster to add: Safe to spend for chosen accounts, type one line to add, more app icon shortcuts, a Quick Settings tile (`AddExpenseTile`), "Saved twice?", swipe an entry. No database change |
| v1.5.1 | Fix: the empty Latest card on a fresh install has an "Add your first entry" button (issue 162) |
| v1.6 | Statement upload: on hold (D-82), kept unmerged on its own branches |
| v1.7 | Calmer screens: sheets for the Home cards (`SummaryCard`, `HomeSheet`), numbers that count up (`rememberCountUp`), arrows with colours (`ChangeLine`, `Arrows`), kinder wording (`KindWordsTest`), loading that keeps its shape (`LoadingCard`, `WhenLoaded`), colours from your wallpaper (`Wallpaper`), Reports in tabs (`ReportTab`), clearer empty pages, a logging streak (`Streak`), a see-through top on Entries. No database change |
| v1.9 | Partner mode: link with one person by a code (`PartnerRepository`, `PartnerCode`), tick what they see (`PartnerShares`), their read-only page from People (`PartnerPageScreen`). Cloud tables `partners` and `partner_snapshots` (`supabase/migrations/0005_partner.sql`). No phone database change |
| v1.8 | Plan the year: month starts on payday (`PayMonth` in `core:common`, followed by every "this month"), yearly costs (`YearlyCosts`), the overall budget line, bank charges (`BankCharge`, `BankChargesLine`), your year in review (`YearReview`, route `year_review:YYYY`), what's pending with a person (`PendingList`). No database change |

Every version up to v1.7 has been released on GitHub Releases (and v1.5.1). v1.6 is on hold; v1.8 and v1.9 follow D-75 and D-82.

For every version:

- The code gets a **Git tag** (a named bookmark in the history, such as `v0.3`).
- **GitHub Actions** builds an APK and publishes it as a **GitHub Release**.
- Every APK is signed with the **same signing key**. That is what lets an update install over the old app and keep your data.
- **Rolling back** means installing an older APK from Releases.
- **Patch versions** (for example `v0.2.1`) carry bug fixes between releases, with the same key and rollback rule.

---

## 10. Testing and quality

- **Automatic tests.** Every business rule in the domain layer (split maths, card cycles, budgets, safe to spend and so on) has automatic tests. They are written from each feature's spec before the code.
- **CI gate.** CI (continuous integration) means GitHub Actions checks every change automatically. It runs all tests, including the migration tests, before building an APK. If anything fails, the change can't be merged.
- **Bug fixes start with a test** that reproduces the bug, so the same bug can't come back.
- **Developer switch.** Unfinished screens are hidden behind a setting that only exists on test builds, so the main code can always build a usable app. The test app's Developer section also holds the ten-year test data and the start-up timings.
- **Money adds up and restores are whole (v1.0).** One test checks that every total in the app agrees to the paisa, and another round-trips every table through a backup file and through the cloud.
- **Speed and size.** A speed test with ten years of made-up data keeps each screen under its time limit, and CI fails if the daily APK grows past 15 MB.

---

## 11. How the AI builds it

- **One feature per change.** Each feature gets its own branch, spec, tests and test APK, so every change is small enough to review and easy to undo.
- **Feature specs.** Before coding, each feature gets a short spec in `specs/` with its behaviour, edge cases and checks, approved by Darsh.
- **`CLAUDE.md`.** A short rule file in the code that the AI reads at the start of every session: build and test commands, the hard rules, and which documents to read first.
- **`DECISIONS.md`.** A dated log of every decision. A changed decision gets a new entry that says what it replaces, so the reasons are never lost.
- **Docs stay current.** Updating the plan, decisions, database file and `CLAUDE.md` is part of every release's checklist.

---

## 12. Decisions locked on 4 December 2026

The full, dated list with reasons is in `DECISIONS.md`. In short:

- Local first app, with Supabase as a thin cloud for sync and login.
- Kotlin, Jetpack Compose, Room (encrypted), Hilt, WorkManager, Vico.
- Clean Architecture + MVVM, split into feature modules.
- Money in paise, and UUID, timestamps, deleted flag and user id on every row.
- One ledger table for splits, loans and settle-ups.
- Sync conflicts: last edit wins.
- Supabase Row Level Security.
- Login with Google (D-23).
- AI through one Edge Function, with Groq first and Gemini Flash as fallback (D-26), seeing summaries only.
- No Android Studio. Builds come from GitHub Actions as signed APKs on GitHub Releases.
- Ten stages from v0.1 to v1.0, each tagged and released.
- The full database (phone and cloud) is designed in v0.1, and later changes only add.
- Login is built in v0.7, with cloud sync.
- Building with AI follows specs, tests, a CI gate, one feature per change, a decision log and `CLAUDE.md`.
