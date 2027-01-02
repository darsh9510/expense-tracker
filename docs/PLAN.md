# Expense Tracker: Build Plan

**Created:** 4 December 2026
**Companion files:**
- `README.md`: what the app does (functional requirements).
- `ARCHITECTURE.md`: how the app is built (technical design).
- `PLAN.md` (this file): the order we build it in, release by release.
- `DECISIONS.md`: every locked decision, with the reason and date.
- `DATABASE.md` (written in v0.1): every table, phone and cloud, with a diagram.
- `CLAUDE.md` (in the code, from v0.1): the short rule file the AI reads at the start of every session.
- `specs/` (in the code, from v0.1): one short spec per feature, approved before it is built.

This is the working plan for both of us. Claude builds, Darsh installs, tests and approves. Tick the boxes as we go, so either of us can open this file at any time and see exactly where we are.

---

## Contents

1. [How we work](#how-we-work)
2. [Release overview](#release-overview)
3. [v0.1 Foundation](#v01-foundation)
4. [v0.2 Core money](#v02-core-money)
5. [v0.3 Splits, people and loans](#v03-splits-people-and-loans)
6. [v0.4 Bills and income](#v04-bills-and-income)
7. [v0.5 Reports and views](#v05-reports-and-views)
8. [v0.6 Planning and investments](#v06-planning-and-investments)
9. [v0.7 Cloud sync and login](#v07-cloud-sync-and-login)
10. [v0.8 AI](#v08-ai)
11. [v0.9 Polish](#v09-polish)
12. [v1.0 First complete release](#v10-first-complete-release)
13. [v1.1 Improvements](#v11-improvements)
14. [v1.2 Quicker every day](#v12-quicker-every-day)
15. [v1.3 Know where you stand](#v13-know-where-you-stand)
16. [v1.4 Plan and people](#v14-plan-and-people)
17. [Done when, checked again](#done-when-checked-again)
18. [Backlog](#backlog)
19. [Requirement map](#requirement-map)
20. [Later and out of scope](#later-and-out-of-scope)

---

## How we work

The rules below keep fixes and new features from getting messy. They come from current practice for building software with AI (see the report *Building with AI: practices and plan changes*, 4 December 2026).

### Every feature (one feature = one change)

Each numbered feature in a release goes through these steps on its own. A release's *Flow* is the order its features go through them.

1. **Spec.** Claude writes a short spec in `specs/`: what the feature does, its edge cases (for example the leftover paisa when ₹100 is split three ways) and how to check it. Darsh approves it before any code is written.
2. **Tests first.** Claude writes automatic tests from the spec's checks.
3. **Build.** Claude writes the code on its own branch (a working copy, so the stable version is never touched) until the tests pass. Unfinished screens stay hidden behind the developer switch.
4. **Automatic checks.** GitHub Actions runs every test in the project and builds a test APK. If any test fails, nothing can be merged.
5. **Check on the phone.** Darsh installs the test APK and checks the feature against its spec.
6. **Merge and record.** The branch is merged. If anything changed from the spec or plan, the spec, `DECISIONS.md` and this file are updated in the same change.

### Every release

1. **Agree the scope.** We read the release's section below and confirm nothing has changed.
2. **Build each feature** with the steps above, in the release's *Flow* order.
3. **Release test.** Darsh runs the release's *Test checklist* on the full release APK.
4. **Release.** Once every *Done when* item is ticked, the release is tagged (for example `v0.3`) and published on GitHub Releases.
5. **Learn.** Claude walks Darsh through what was built and why.

### Standard checks (part of every release's *Done when*)

- Every feature in the release has an approved spec and passing tests.
- GitHub Actions is green: all tests pass, including the database migration tests.
- `PLAN.md` boxes are ticked, and `DECISIONS.md`, `DATABASE.md` and `CLAUDE.md` are up to date.

### Bugs

- Bugs are logged as GitHub Issues, one per bug, with steps to reproduce.
- Every fix starts with a test that reproduces the bug, then the fix, through the same feature steps.
- Fixes ship as **patch versions** (for example `v0.2.1`): same signing key, same rollback rule, no new features.
- A bug that loses or miscounts money is fixed before any new feature work continues.

### New ideas and changes of mind

- A new idea is added to the [Backlog](#backlog) and placed into a future release. It is never added to a feature that is being built.
- A change to something already decided gets a new entry in `DECISIONS.md` saying what replaces what and why.

### Database rules

- All tables are designed in v0.1 (`DATABASE.md`), for both the phone and the cloud, and created on the phone in v0.1.
- Later changes only add (new tables or columns). If something ever has to be renamed or removed, it is done in safe steps: add the new one, copy the data, switch the app, and remove the old one only in a later release.
- Room saves the schema of every database version in Git, and an automatic test upgrades every old version to the new one and checks the data.
- The setting that wipes data when a migration is missing is never used.

**Rollback rule for all releases:** every release APK is signed with the same key, so you can always install the previous release from GitHub Releases. The database only ever moves forward through migrations, so before installing a release that changes the database, take a backup (available from v0.2) in case you need to go back.

---

## Release overview

| Release | Theme | What you can do after it |
|---|---|---|
| v0.1 | Foundation | Install a locked, empty app with dark mode, built automatically by GitHub. |
| v0.2 | Core money | Track every expense, income, transfer and refund across your accounts, and search, undo, restore and back up. |
| v0.3 | Splits | Split bills, track loans, see who owes whom and send WhatsApp reminders. |
| v0.4 | Bills and income | Manage credit card cycles, subscriptions and salary, with reminders. |
| v0.5 | Reports | See where money goes with charts, calendar, net worth and CSV or PDF export. |
| v0.6 | Planning and investments | Set budgets and goals, see safe to spend, track SIPs with live NAV and 80C. |
| v0.7 | Cloud sync | Sign in and have your data safely copied to the cloud. |
| v0.8 | AI | Get a monthly AI spending report and chat with your data. |
| v0.9 | Polish | Use the widget, quick add and daily reminder, in a faster, cleaner app. |
| v1.0 | Complete | Use the finished app every day with confidence. Released 11 Dec 2026. |
| v1.1 | Improvements | Pick your own budget alert points and arrange Home your way. |
| v1.2 | Quicker every day | Add entries faster, find things easily, and feel the app respond (D-59). |
| v1.3 | Know where you stand | Account and category pages, fix a balance, how this month compares, a weekly recap, catch up missed days, change many entries (D-59, D-65). |
| v1.4 | Plan and people | Budget pace and carry-over (database version 5), Paid from Coming up, chasing and sharing splits (D-59, D-68). |
| v1.5 | Faster to add | Safe to spend for the accounts you choose, type one line to add, more icon shortcuts, a Quick Settings tile, a "saved twice?" check, swipe an entry (D-75). |
| v1.6 | Statement upload | On hold (D-82): add entries from a bank statement file. Kept on its own branches for later. |
| v1.7 | Calmer screens | Sheets for every Home card, numbers that count up, arrows with colours, kinder wording, steady loading, wallpaper colours, Reports in tabs, clearer empty pages, a logging streak, a see-through top on Entries (D-75, D-82). |
| v1.8 | Plan the year | Month starts on payday, yearly costs saved monthly, one overall budget, bank charges, your year in review (D-75, D-82, D-86). |
| v1.9 | Partner mode | Share chosen accounts and budgets with one other person (D-75, D-82). |

---

## v0.1 Foundation

**Goal:** a working, installable app skeleton with the building pipeline, the database and the security in place. No money features yet, but everything later releases stand on.

### Features

| # | Feature | What we build | Outcome for you |
|---|---|---|---|
| 1.1 | GitHub repository | Private repo with the code, branches and release tags. | The code is safe and every version is recorded. |
| 1.2 | Automatic APK builds | GitHub Actions workflow that builds and signs the APK and publishes it to Releases. A signing key, stored as a GitHub secret. | You download the APK from GitHub on your phone and install it. No Android Studio. |
| 1.3 | Module structure | Empty feature modules (transactions, accounts, splits, investments, subscriptions, planning, reports, AI, sync) and core modules (database, design system, utilities), wired with Hilt. | Later features slot in without disturbing others. |
| 1.4 | Full database design | `DATABASE.md`: the complete schema for every feature in the README, with a table diagram and a plain English description of each table, designed and reviewed together before building. It also covers the matching Supabase cloud tables, which are created in v0.7. Tables: accounts, categories and subcategories, tags, transactions (with refund links), recurring rules, templates, edit history, people, events, the ledger for splits, loans and settlements, credit card cycles, subscriptions, income sources, SIPs, funds and NAV history, budgets, savings goals, reminders, settings, and sync metadata. Relationships and indexes (date, category, account) included. | The whole data model is settled on day one, so later releases don't reshape your data. |
| 1.5 | Encrypted local database | All the tables above created in Room, encrypted, each with the shared row fields (UUID, created, updated, deleted flag, user id), with migration support for small later additions. | Your data is unreadable outside the app, and every table is ready for its feature. |
| 1.6 | Design system | Colours, fonts, spacing, common buttons, cards and inputs. Light and **dark mode** following the phone setting. | A consistent look on every screen, and dark mode from day one. |
| 1.7 | Rupee formatting | Money stored as paise, shown as ₹ with Indian grouping (₹1,23,456.50). | Amounts always look right and add up exactly. |
| 1.8 | Fingerprint lock | Biometric lock on opening the app, with phone PIN as fallback. Toggle in settings. | Nobody can open your finances without your fingerprint. |
| 1.9 | App shell | Bottom navigation with placeholder tabs (Home, Transactions, People, Plan, Reports) and a Settings screen. | You can move around the app's future layout. |
| 1.10 | AI rule file | `CLAUDE.md` in the code: build and test commands, the hard rules (money in paise, layer rules, additive migrations only, never the data-wiping setting) and "read PLAN.md, ARCHITECTURE.md, DECISIONS.md and DATABASE.md first". Kept short. | Every build session follows the same rules, so the code doesn't drift. |
| 1.11 | Decision log | `DECISIONS.md` carried into the code, with every decision made so far. | The reason behind every choice is always on record. |
| 1.12 | Spec template | A `specs/` folder with a one page template: behaviour, edge cases, checks. | Every feature starts from an agreed spec. |
| 1.13 | Tests and CI gate | Test setup for the domain layer and the database, run by GitHub Actions on every change. A pull request turns red when a test fails, and is never merged red (D-10). | Old features can't silently break when new ones arrive. |
| 1.14 | Migration safety | Room schema export saved in Git, a migration test that upgrades every old version, and the data-wiping fallback switched off. | Updates can never silently lose your data. |
| 1.15 | Developer switch | A hidden setting that shows unfinished screens on test builds only. Release builds never show them. | Half built features never appear in your daily app. |

### Flow

1. Create the repo and the GitHub Actions build. Prove that an empty app builds and installs.
2. Create the signing key and store it safely (Darsh keeps a private copy too).
3. Add `CLAUDE.md`, `DECISIONS.md` and the `specs/` template to the code.
4. Add the test setup and make GitHub Actions block merging when a test fails.
5. Add the modules and Hilt wiring.
6. Design the full database schema in `DATABASE.md`, phone and cloud, and review it with Darsh.
7. Create every table in the encrypted database, with the shared row fields and indexes, plus the schema export and migration test.
8. Add the design system and dark mode.
9. Add the fingerprint lock.
10. Add the navigation shell, settings and the developer switch.

### Done when

- [x] Standard checks pass (see [How we work](#how-we-work)).
- [x] Pushing code produces a signed APK on GitHub Releases automatically.
- [x] The APK installs on the S25 and opens behind a fingerprint prompt. (The fingerprint lock was removed in v0.7, D-23.)
- [x] Dark mode switches with the phone setting.
- [x] Installing a newer test build over the old one keeps the app (same signing key).
- [x] The full schema is approved by Darsh and every table exists in the database.
- [x] A failing check turns the pull request red, and Claude doesn't merge it (D-10 replaces "blocks a merge on GitHub").
- [x] `CLAUDE.md`, `DECISIONS.md`, `DATABASE.md` and the spec template are in the code.

### Test checklist for Darsh

- Install, open, unlock with fingerprint, cancel the fingerprint and use PIN.
- Switch the phone between light and dark mode.
- Tap through every tab.

---

## v0.2 Core money

**Goal:** the heart of the app. You can record and manage all your everyday money in it, and stop using anything else for basic tracking.

### Features

| # | Feature | What we build | Outcome for you |
|---|---|---|---|
| 2.1 | Accounts | Create, edit and archive accounts: cash, bank, credit card, UPI wallet, investment. Icon, colour, opening balance, live balance. | See the balance of every account at a glance. |
| 2.2 | Categories | Editable categories and subcategories with icon and colour, with a sensible starting set. | Organise spending your way. |
| 2.3 | Tags | Free tags on any entry (for example `office`, `80C`). | Group entries across categories. |
| 2.4 | Expense and income | Add, edit and delete entries with amount, date, time, category, subcategory, account, note and tags. | Log any spend or income in seconds. |
| 2.5 | Transfer | Move money between two accounts without counting it as spending. | Paying a card bill or topping up UPI keeps balances right. |
| 2.6 | Refund and cashback | Link a refund to its original expense, reducing it. Standalone cashback too. | Returns and cashback don't inflate your spending. |
| 2.7 | Recurring entries | Rules such as "every month on the 1st". Entries are created automatically by a background job. | Regular entries appear by themselves. |
| 2.8 | Quick templates | Save a filled entry (for example "Metro ₹40") and reuse it with one tap. | Frequent entries take one tap. |
| 2.9 | Edit history | Every change to an entry is recorded and viewable. | See what an entry looked like before. |
| 2.10 | Undo | Undo the last add, edit or delete from a snackbar. | Mistakes are fixed instantly. |
| 2.11 | Trash | Deleted entries go to Trash, with restore and permanent delete. | Nothing is lost by accident. |
| 2.12 | Search | Search all entries by text, amount range and date range. | Find any past entry quickly. |
| 2.13 | Transaction list and home | Day-grouped list of entries, and a simple Home with month total and account balances. | One place to see recent activity. |
| 2.14 | Backup and restore | Export the whole database to an encrypted file in phone storage, and restore from it. | A safety net before every upgrade and before cloud sync exists. |

### Flow

1. Accounts, then categories and tags (entries need them).
2. Expense and income entry screen, then the transaction list and home.
3. Transfers, then refunds and cashback.
4. Edit history, undo and trash.
5. Search.
6. Templates, then recurring entries with the background job.
7. Backup and restore.

### Done when

- [x] Standard checks pass (see [How we work](#how-we-work)).
- [x] All four transaction types work and every account balance is correct after a mix of them. (automatic test, see [Done when, checked again](#done-when-checked-again))
- [x] A refund reduces its original expense's effect on totals. (automatic test, see [Done when, checked again](#done-when-checked-again))
- [ ] A recurring entry appears on its date even if the app wasn't opened.
- [x] Undo, edit history, trash restore and permanent delete all work. (automatic test, see [Done when, checked again](#done-when-checked-again))
- [x] Search finds entries by text, amount range and dates. (automatic test, see [Done when, checked again](#done-when-checked-again))
- [x] A backup restored on a fresh install brings everything back. (automatic test, see [Done when, checked again](#done-when-checked-again))

### Test checklist for Darsh

- Use the app for real for a few days alongside whatever you use today, and compare totals.
- Make a backup, uninstall, reinstall, restore.

The other *Done when* boxes are ticked once you have run this checklist on the v0.2 release. Each one is already checked by automatic tests on every build.

---

## v0.3 Splits, people and loans

**Goal:** track shared spending and money between you and friends, so every balance is clear.

### Features

| # | Feature | What we build | Outcome for you |
|---|---|---|---|
| 3.1 | People | A list of people with a name and an optional phone number (picked from contacts). | Add friends once and reuse them. |
| 3.2 | Ledger | The logic that writes every split, loan and settlement to the single "who owes whom" table created in v0.1. | Balances are always calculated, never typed, so they can't drift. |
| 3.3 | Split a bill you paid | Choose people and split equally, by exact amounts, by shares or by percent. Only your share counts as your expense. The rest is owed to you. | Your reports show what you really spent. |
| 3.4 | Bill someone else paid | Record a bill another person paid, with your share owed to them. | Your share is your expense and the debt is tracked. |
| 3.5 | Events | Group splits under an event (for example "Goa trip") with its total and who owes what. | See a whole trip's money in one place. |
| 3.6 | Loans | Money lent and borrowed outside bills. | Personal loans are tracked with everything else. |
| 3.7 | Per person balance | Net amount with each person across all splits, loans and settlements, with the full history. | Know exactly where you stand with everyone. |
| 3.8 | Settle up | Record full or partial repayments, linked to an account. | Partial payments are handled and balances update. |
| 3.9 | WhatsApp reminder and statement | Opens WhatsApp with a ready message, or copies it, for one person. The message lists every unsettled entry with its date, description, category and that person's share, then the total owed (added 4 December 2026, D-12). | Remind a friend politely in one tap, with a breakdown they can check. |

### Flow

1. People, then the ledger logic.
2. Split a bill you paid (equal first, then exact, shares, percent).
3. Bills others paid.
4. Per person balance screen.
5. Settle up with partial payments.
6. Loans.
7. Events.
8. WhatsApp reminder.

### Done when

- [x] Standard checks pass (see [How we work](#how-we-work)).
- [x] All four split methods give correct shares, including rounding to the paisa. (automatic test, see [Done when, checked again](#done-when-checked-again))
- [x] Only your share appears as spending in totals. (automatic test, see [Done when, checked again](#done-when-checked-again))
- [x] Balances are correct after a mix of splits, loans and partial settlements. (automatic test, see [Done when, checked again](#done-when-checked-again))
- [x] An event shows its total and per person amounts. (automatic test, see [Done when, checked again](#done-when-checked-again))
- [x] The WhatsApp message opens with the right breakdown: each entry's date, description, category and share, and the total. (automatic test, see [Done when, checked again](#done-when-checked-again))
- [ ] The Copy button puts the same message on the clipboard, ready to paste.

### Test checklist for Darsh

- Re-enter a real past trip or dinner and compare with what actually happened.
- Settle part of a balance, lend and borrow some money, and check each person's balance.
- Send yourself a reminder on WhatsApp and check the breakdown.

The other *Done when* boxes are ticked once you have run this checklist on the v0.3 release. Each one is already checked by automatic tests on every build.

---

## v0.4 Bills and income

**Goal:** handle the money that repeats: credit card cycles, subscriptions and salary, with reminders so nothing is missed.

### Features

| # | Feature | What we build | Outcome for you |
|---|---|---|---|
| 4.1 | Notifications | A reminder system using WorkManager and Android notifications, with notification permission. | The app can remind you of things. |
| 4.2 | Credit card cycle | Statement date and due date on credit card accounts. Billed amount (last statement) and unbilled amount (since). | Know exactly what to pay and what's coming. |
| 4.3 | Card due reminder | Reminder a chosen number of days before the due date. | No missed card payments. |
| 4.4 | Subscriptions | Name, amount, billing cycle, next due date and account. Auto-creates the expense when due. | Every subscription in one list. |
| 4.5 | Subscription reminders | Reminder before renewal. | Cancel before you're charged, if you want to. |
| 4.6 | Subscription total | Total monthly cost of all subscriptions (yearly ones divided by 12). | See what subscriptions really cost you. |
| 4.7 | Salary | Fixed monthly salary set up as a recurring income entry. | Salary appears automatically each month. |
| ~~4.8~~ | ~~Dad allowance~~ | Dropped by Darsh on 5 December 2026 (D-19). He makes his own category for it. | |

### Flow

1. Notification system.
2. Credit card cycle, then the card reminder.
3. Subscriptions, reminders and monthly total.
4. Salary as recurring income.

### Done when

- [x] Standard checks pass (see [How we work](#how-we-work)).
- [ ] Billed and unbilled amounts match a real card statement.
- [ ] Card and subscription reminders arrive on time, even after a phone restart.
- [x] Salary appears on its date automatically. (automatic test, see [Done when, checked again](#done-when-checked-again))

### Test checklist for Darsh

- Enter your real cards and subscriptions and compare with your bank and card apps.
- Set up your salary, and check its line on Home and on Settings › Income.
- Turn on a card or subscription reminder due in a day or two, restart the phone, and check it arrives around 9 AM.

The other *Done when* boxes are ticked once you have run this checklist on the v0.4 release. Each one is already checked by automatic tests on every build.

---

## v0.5 Reports and views

**Goal:** understand your money: where it goes, how it changes and what you're worth.

### Features

| # | Feature | What we build | Outcome for you |
|---|---|---|---|
| 5.1 | Periods | Weekly, monthly, yearly and custom range, with comparison to the previous period. | See whether this month is better or worse than last. |
| 5.2 | Category breakdown | Donut and bar charts (Vico) by category and subcategory. | See where the money goes. |
| 5.3 | Trends | Spending over time per category or overall. | Spot spending creeping up. |
| 5.4 | Top spends | Biggest entries in the period. | Find the expenses that matter most. |
| 5.5 | Income vs expense and savings rate | Side by side income and expense, and the percentage saved. | Know how much you actually save. |
| 5.6 | Calendar view | A month calendar with daily spending, tap a day to see its entries. | See heavy days at a glance. |
| 5.7 | Net worth | Total of all accounts, investments and money owed to or by you, month over month. | Watch your wealth grow. |
| 5.8 | Filters | Filter every report by account, category, tag and person. | Answer specific questions, like "what did I spend with Rahul?". |
| 5.9 | Export | CSV and PDF export of entries and reports, shared through Android's share sheet. | Keep records or send them anywhere. |

### Flow

1. Period selector and comparison logic.
2. Category breakdown, trends, top spends.
3. Income vs expense and savings rate.
4. Filters across all reports.
5. Calendar view.
6. Net worth with monthly snapshots.
7. CSV export, then PDF export.

### Done when

- [x] Standard checks pass (see [How we work](#how-we-work)).
- [x] Report totals match the transaction list for the same period and filters. (automatic test, see [Done when, checked again](#done-when-checked-again))
- [x] Comparisons with the previous period are correct. (automatic test, see [Done when, checked again](#done-when-checked-again))
- [x] Net worth matches the sum of account balances and balances with people. (automatic test, see [Done when, checked again](#done-when-checked-again))
- [ ] CSV opens correctly in a spreadsheet and the PDF looks clean.

### Test checklist for Darsh

- Pick a past month and check the report against your own sums.
- Filter by one person and one category, and check the totals against the transaction list.
- Open the calendar, tap your heaviest day, and check its entries.
- Check net worth against your Accounts and People screens.
- Export a month as CSV, open it in Google Sheets, then export the PDF and check it reads well.

The other *Done when* boxes are ticked once you have run this checklist on the v0.5 release. Each one is already checked by automatic tests on every build.

**Note:** until v0.6, investments in net worth use the amount invested. From v0.6 they use the live NAV value.

---

## v0.6 Planning and investments

**Goal:** look forward: plan spending, save for goals and track SIPs properly.

### Features

| # | Feature | What we build | Outcome for you |
|---|---|---|---|
| 6.1 | Category budgets | Monthly budget per category, progress bars, alerts at 80% and 100%. | Know before you overspend. |
| 6.2 | Savings goals | Goal with target amount and date, money set aside, progress. | Watch progress towards a goal. |
| 6.3 | Safe to spend | Money left this month after upcoming bills, subscriptions, SIPs and goal savings. Shown on Home. | One number that says what you can spend freely. |
| 6.4 | Upcoming bills | A 30 day timeline of card dues, subscriptions, SIPs and recurring entries. | No surprises in the next month. |
| 6.5 | SIP schedules | Fund, amount, date and account, with an automatic entry or a reminder (your choice per SIP). | SIPs are tracked without manual entry. |
| 6.6 | SIP history | A record of every change to a SIP's amount or fund split over time. | See how your investing changed. |
| 6.7 | Live NAV | Daily download of the AMFI NAV file, keeping only your funds. Current value and returns per SIP and in total. | Know what your investments are worth today. |
| 6.8 | 80C tax helper | Tag items as 80C and see the financial year total against the ₹1.5 lakh limit. | Know how much 80C room is left. |

### Flow

1. Budgets and alerts.
2. Savings goals.
3. SIP schedules and history.
4. AMFI NAV download job and current values.
5. Upcoming bills timeline (needs cards, subscriptions and SIPs).
6. Safe to spend (needs everything above).
7. 80C helper.
8. Switch net worth to NAV values.

### Done when

- [x] Standard checks pass (see [How we work](#how-we-work)).
- [x] Budget alerts fire once each at 80% and 100%. (automatic test, see [Done when, checked again](#done-when-checked-again))
- [x] Safe to spend is correct when checked by hand. (automatic test, see [Done when, checked again](#done-when-checked-again))
- [ ] NAV updates daily and values match a fund app.
- [x] 80C total resets each financial year (April to March). (automatic test, see [Done when, checked again](#done-when-checked-again))

### Test checklist for Darsh

- Add your investment account (for example Groww) under Accounts, then add your funds in Settings > Investments with the units you already own, and your real SIPs.
- Compare each fund's value with your fund app (Kuvera, Groww etc.) after the next morning's NAV update.
- Set a budget for one category and add entries past 80% and past 100%: one notification each.
- Add a goal with a date and add some money to it: your account balances don't change.
- Tap Safe to spend on Home and check each line of the sum by hand.
- Check that Plan > Next 30 days lists your card bill, subscriptions, SIPs and salary.
- Mark a tag as 80C in Settings > Tags, tag an entry with it, and check the 80C card on the Plan tab.

The other *Done when* boxes are ticked once you have run this checklist on the v0.6 release. Each one is already checked by automatic tests on every build.

---

## v0.7 Cloud sync and login

**Goal:** your data is safely copied to the cloud and survives a lost or reset phone.

### Features

| # | Feature | What we build | Outcome for you |
|---|---|---|---|
| 7.1 | Supabase project | Free Supabase project with the cloud tables already designed in `DATABASE.md` in v0.1, and Row Level Security on every table. | A private cloud copy only you can access. |
| 7.2 | Login | Sign in with Google (email login dropped, D-23). The app still works offline after the first sign in. | One account ties your data to you. |
| 7.3 | Pending changes | Every local change is marked as pending until uploaded. | Offline changes are never lost. |
| 7.4 | Sync engine | Pushes pending changes and pulls newer ones. Runs after each change when online and every few hours. Last edit wins on conflicts. | Data stays in step without you thinking about it. |
| 7.5 | First upload | Uploads all existing local data on first sign in. | Everything from v0.2 onwards goes to the cloud. |
| 7.6 | Restore from cloud | On a fresh install, sign in and download everything. | Phone lost or reset, data back. |
| 7.7 | Sync status | Last synced time and a manual "sync now" in settings. | You can see that it works. |
| 7.8 | Remove fingerprint lock | The app opens straight to Home (D-23). | No prompt you don't need. |

### Flow

1. Create Supabase, the tables from `DATABASE.md` and the Row Level Security rules.
2. Login screens.
3. Pending change tracking.
4. Push, then pull, then conflict handling.
5. First upload and restore from cloud.
6. Sync status in settings.
7. Remove the fingerprint lock.

### Done when

- [x] Standard checks pass (see [How we work](#how-we-work)).
- [x] Data entered offline uploads when back online. (automatic test, see [Done when, checked again](#done-when-checked-again))
- [x] A fresh install restores everything after sign in. (automatic test, see [Done when, checked again](#done-when-checked-again))
- [x] A different test account cannot see your rows. (automatic test, see [Done when, checked again](#done-when-checked-again))
- [x] Editing the same entry in two places keeps the latest edit. (automatic test, see [Done when, checked again](#done-when-checked-again))
- [x] The other "Done when" boxes are ticked after Darsh's test checklist on the release build.

### Test checklist for Darsh

Before testing: follow `docs/CLOUD-SETUP.md` once (Supabase project, Google sign-in, the three GitHub secrets). The SHA-1 it asks for is printed in each build's Actions summary.

1. Take a backup first (Settings > Backup and restore).
2. Open the app: it goes straight to Home, with no fingerprint prompt.
3. Settings > Cloud sync > **Sign in with Google**. Your email shows, then "Last synced today …" and "Everything is backed up" within a minute.
4. In Supabase > Table editor > transactions, your entries are there.
5. Turn on flight mode, add 3 entries. Cloud sync shows "3 changes waiting to upload". Turn flight mode off: it goes back to "Everything is backed up" on its own.
6. Edit one entry in Supabase's table editor (change the note and set `updated_at` to a larger number), then tap **Sync now**: the app shows your edit.
7. Uninstall, reinstall the same APK, open it: the welcome screen offers **Restore with Google**. Tap it: everything comes back, with a progress line.
8. Sign out: your data stays on the phone.

---

## v0.8 AI

**Goal:** an AI that explains your spending and answers questions, without ever seeing raw entries.

### Features

| # | Feature | What we build | Outcome for you |
|---|---|---|---|
| 8.1 | Edge Function | One Supabase cloud function that holds the AI keys and calls Groq first, falling back to Gemini Flash (D-26). | The AI key never sits on your phone. |
| 8.2 | Summary builder | Turns your data into totals by category, period, account and person, with no notes or descriptions. | The AI gets only summaries, protecting your privacy. |
| 8.3 | Monthly report | Generated automatically at month end, with suggestions on where to cut back. Saved in the app. | A monthly money review without effort. |
| 8.4 | On demand report | Generate a report for any period with a button. | Ask for a review whenever you want. |
| 8.5 | AI chat | Ask questions such as "How much did I spend on food in October?" and get answers from your summaries. | Talk to your data in plain language. |
| 8.6 | Limits and errors | Friendly messages when offline or the free limit is reached. | The app never breaks when the AI is unavailable. |

### Flow

1. Edge Function with Groq, then Gemini fallback (D-26).
2. Summary builder, reviewed together for privacy.
3. On demand report, then the automatic monthly report.
4. AI chat.
5. Offline and limit handling.

### Done when

- [x] Standard checks pass (see [How we work](#how-we-work)).
- [x] Reports and chat answers match your real numbers. (automatic test, see [Done when, checked again](#done-when-checked-again))
- [x] Inspecting what is sent shows summaries only, no notes or descriptions. (automatic test, see [Done when, checked again](#done-when-checked-again))
- [x] Turning Groq off makes Gemini answer instead (D-26). (automatic test, see [Done when, checked again](#done-when-checked-again))
- [x] The other "Done when" boxes are ticked after Darsh's test checklist on the release build.

### Test checklist for Darsh

Before testing: follow `docs/AI-SETUP.md` once (Groq key, Gemini key, Supabase access token as GitHub secrets). You must be signed in under Settings > Cloud sync.

1. Reports tab > **AI review and chat** > **What the AI sees**: only totals, no notes, and people show as Person 1, Person 2.
2. **Write a review** of last month. Within about 20 seconds it opens. Its numbers match the Reports tab for that month. It says which AI wrote it.
3. Copy and Share work. Delete it, then tap Undo: it comes back.
4. **Ask a question**: ask five questions you already know the answers to (for example "How much did I spend on food in October?", "How much does <a friend> owe me?"). Your friend's real name shows in the answer.
5. Flight mode on, ask again: "You're offline". The question stays in the box; flight mode off, **Try again** works.
6. In Supabase > Edge Functions > Secrets, set `AI_ORDER` to `gemini,groq` (or delete `GROQ_API_KEY`) and ask again: the answer says Gemini. Then set it back.
7. Settings > AI: "Monthly review on the 1st" is on. On 1 January a December review should arrive by itself.

---

## v0.9 Polish

**Goal:** make the app quicker to use every day, and tidy, fast and reliable.

### Features

| # | Feature | What we build | Outcome for you |
|---|---|---|---|
| 9.1 | Quick add | A small add card that opens over the home screen from an app icon shortcut (long press), the widget and the daily reminders. Amount, your most used categories, default account, Save. | Log an expense in a couple of seconds. |
| 9.2 | Home screen widget | Small and medium widgets: today's and this month's spending and safe to spend, with a + button for quick add. Option to hide amounts. | Check your money without opening the app. |
| 9.3 | Daily reminders | Three notifications a day at times you choose (1:30, 6:30 and 9:30 PM by default) to log what you spent. Each is skipped if you added an entry yourself since the one before. | Build the habit without nagging. |
| 9.4 | Automatic clean up | Delete Trash entries after a set time (default 90 days), and the history of entries deleted forever 90 days later. Remove old temporary files. (There are no automatic local backups to trim: backups go where you choose, and the cloud keeps a copy.) | Storage stays small. |
| 9.5 | Performance | Speed tests with ten years of test data on every pull request, indexes where needed, and a test-builds-only "Use test data" switch that never touches your data. | The app stays instant. |
| 9.6 | Finishing touches | Screen pictures of every screen in each pull request, your list of what to fix, empty states, loading states, error messages, animations and accessibility. | It feels like a finished app. |
| 9.7 | App icon | Its own adaptive icon (you pick from three), a themed icon, and a TEST band on test builds. | The app looks like yours on the home screen. |
| 9.8 | Simpler Add entry and default account | Add entry shows type, amount, category, account, date, note and Save, with split, tags, time and the rest under More options. A Cash account is the default from the start, and + New account works from inside an entry. | Adding an entry is obvious and quick. |

### Flow

1. Screen pictures (9.6a), so every later pull request shows its screens.
2. Simpler Add entry and default account, then quick add, then the widget.
3. Daily reminders.
4. Clean up jobs.
5. Performance testing with large data.
6. App icon.
7. Finishing touches across every screen, from Darsh's list.

### Done when

- [x] Standard checks pass (see [How we work](#how-we-work)).
- [ ] Widget and quick add work from the home screen.
- [x] Daily reminders arrive and are skipped when you already logged. (automatic test, see [Done when, checked again](#done-when-checked-again))
- [x] Screens stay fast with ten years of test data. (automatic test, see [Done when, checked again](#done-when-checked-again))

### Test checklist for Darsh

- Use the app daily for a week and list anything annoying.

---

## v1.0 First complete release

**Goal:** a stable app you rely on every day.

### Steps

1. Fix everything from the v0.9 week of use.
2. Run every earlier *Done when* checklist again.
3. Full backup and restore test, and a full cloud restore test.
4. Update `README.md`, `ARCHITECTURE.md`, `DATABASE.md`, `DECISIONS.md`, `CLAUDE.md` and this file to match what was built.
5. Tag `v1.0` and publish the release.

### Done when

- [x] Standard checks pass (see [How we work](#how-we-work)).
- [x] Every requirement in the map below is ticked.
- [x] No open GitHub Issues that lose or miscount money.
- [x] Darsh signs it off. (Release v1.0 published by Darsh on 11 December 2026. The docs step moved to v1.1, spec 11.3.)

---

## v1.1 Improvements

**Goal:** small improvements Darsh picked from the Backlog after v1.0, and the docs brought up to date.

### Features

| # | Feature | What we build | Outcome for you |
|---|---|---|---|
| 11.1 | Your own alert points | An "+ Your own" chip on a budget: any whole percent from 1 to 500, up to 10 per budget | Warn at 65% or 120%, not only the ready choices |
| 11.2 | Home your way | A live editor on Home: hold and drag cards, show or hide them, chips that pick each card's fields (D-56). New cards: Budgets, People, Goals | Home shows what you care about, in your order |
| 11.3 | Docs and release | Every document matches the app; every earlier Done when checked again | Docs you can trust, and release v1.1 |

Also in v1.1: Start-up timings moved out of Settings into the test app's Developer section (Darsh, 11 Dec 2026). A third app icon to choose from, Savings rings; the trend line stays the default (D-58). Dropped: reading bank SMS (D-54).

### Done when

- [ ] Standard checks pass (see [How we work](#how-we-work)).
- [ ] Darsh's phone checklist below passes on the v1.1 test APK.
- [ ] The PC folder copies of the docs match the repo.
- [ ] Darsh signs it off and creates release v1.1.

### Test checklist (on your phone)

- [ ] Add a 65% alert point to a budget; it shows in the list text and the alert arrives when you pass it.
- [ ] Hold a card on Home, drag Accounts to the top, hide Latest, change a few field chips, tap Done: Home matches.
- [ ] Reset brings back the v1.0 Home.
- [ ] Earlier phone checks (see below) still hold on the v1.1 APK.

---

## v1.2 Quicker every day

**Goal:** the ideas Darsh picked on 12 Dec 2026 from a walk through every screen and research into what people want from expense trackers, part 1 of 3 (D-59). Mostly small changes you notice every day. No database change. Specs in `specs/v1.2/`.

### Features

| # | Feature | What we build | Outcome for you |
|---|---|---|---|
| 12.1 | Small vibrations | A light tick on save, wheels, dragging and chips; a switch in Settings > Look | The app feels solid and responsive |
| 12.2 | No-spend days | Rings on the Reports calendar and a count, "No-spend days: 6 of 11 so far" | A gentle nudge to spend less |
| 12.3 | A livelier daily reminder | Today's spent and received, the last entry time, and a question that varies | Reminders worth reading |
| 12.4 | Templates on the widget | New template from scratch; pick up to 4 templates as widget buttons; one tap adds | Log a chai in one tap from the home screen |
| 12.5 | Back goes to where you were | The app remembers the trail of pages | Back never loses your place |
| 12.6 | Easier to find | Money shortcuts on Plan instead of Settings; search on every tab | Subscriptions, investments and search are one tap away |
| 12.7 | Add again and press and hold | Add again on an entry; a hold menu with Add again, Edit, Move to Trash | Repeat spends in seconds |
| 12.8 | Sums and Save and add another | + − = keys under the amount (D-61); save and keep the form open | Faster bills and catch-ups |
| 12.9 | Swipe between months | Swipe the Entries list sideways | Change month without the wheels |
| 12.10 | A sign that it saved | The saved entry glows softly where it landed | You see it worked, with no pop-up |
| 12.11 | Docs and release | Every doc matches the app | Release v1.2 |

Also in v1.2: Accounts, Subscriptions, Income, Investments, Recurring and Templates left Settings for the Plan shortcuts; Settings keeps Default account, Categories and Tags under "Entries". Build choices are in D-61.

### Done when

- [ ] Standard checks pass (see [How we work](#how-we-work)).
- [ ] Darsh's phone checklist below passes on the v1.2 test APK.
- [ ] The PC folder copies of the docs match the repo.
- [ ] Darsh signs it off and creates release v1.2.

### Test checklist (on your phone)

- [ ] Saving, turning a wheel and dragging a Home card each give a light tick; the switch turns them off.
- [ ] Reports > Calendar rings the days you spent nothing, and the count matches.
- [ ] A daily reminder shows today's real spent and received and your last entry time; the lock screen hides the amounts.
- [ ] Make a template from scratch, put it on the large widget, tap it: Spent today rises and the "Added" line opens the entry.
- [ ] Person > entry > Back returns to the person; budget > entry > Back returns to the budget.
- [ ] Subscriptions and Investments open from Plan; search opens from every tab.
- [ ] Hold an entry, Add again, save: both entries are there.
- [ ] Type 120+45+30 as an amount; add three entries with Save and add another.
- [ ] Swipe Entries back three months and forward again; scrolling a long month never changes it.
- [ ] A saved entry glows where it lands; an edit makes the changed values glow on the entry page.
- [ ] Backdate an entry to another month: "Saved in <month> · Show" appears on Entries and Show opens it.
- [ ] Earlier phone checks still hold on the v1.2 APK.

---

## v1.3 Know where you stand

**Goal:** part 2 of the ideas Darsh picked on 12 Dec 2026 (D-59): new pages that show where your money stands. Specs in `specs/v1.3/` (13.1 to 13.9), approved by Darsh on 12 Dec 2026 (D-65).

| Idea | Feature |
|---|---|
| D1 | A page for each account: balance, its entries month by month, a balance line, Add entry, Transfer and Edit |
| D2 | Fix a wrong balance: type the real balance and the app adds one balance fix entry that isn't spending or income |
| A4 | One page per category, the same from Home, Where it went and Reports |
| E1 | Compared with last month so far, under Spent on Home |
| E4 | A line when a category is running well ahead of its usual |
| E3 | A calm weekly recap notification on Sunday evening |
| B5 | Catch up missed days: "Nothing added on Tue and Wed", with a tap to add for that day |
| C3 | Choose many entries and change their category, account or tag, or move them to Trash, together |

| Spec | Feature | Outcome |
|---|---|---|
| 13.1 | A page for each account | Balance, balance line, money in and out by month, entries, Add entry and Transfer |
| 13.2 | Fix a wrong balance | One balance fix entry, never spending or income |
| 13.3 | One page per category | The same page from Home, Where it went, budgets and Reports |
| 13.4 | Compared with last month | "₹1,800 less than this time last month" under Spent |
| 13.5 | Running ahead | One line when a category is well ahead of its usual |
| 13.6 | Weekly recap | A Sunday evening notification about your week |
| 13.7 | Catch up missed days | "Nothing added on Tue and Wed", tap a day to add for it |
| 13.8 | Change many entries at once | Category, account, tags or Trash for many entries together |
| 13.9 | Docs and release | Every doc matches the app; release v1.3 |

Build choices are in D-66.

### Done when

- [ ] Standard checks pass (see [How we work](#how-we-work)).
- [x] An account page's month in and out add up to its change in balance (`AccountPageTest`).
- [x] A balance fix moves the balance and never spending (`BalanceFixTest`, `AccountPageTest`).
- [x] A category page's totals match Where it went, refunds in their expense's month (`CategoryPageTest`).
- [x] Compared with last month uses the same day of last month (`VsLastMonthTest`).
- [x] Running ahead only shows a clear, real lead (`RunningAheadTest`).
- [x] The weekly recap's numbers, first week and Hide amounts (`WeeklyRecapTest`).
- [x] Missed days skip automatic entries, checked days and days before your first entry (`CatchUpTest`, `CatchUpDaysTest`).
- [x] Changing many entries leaves the right ones alone, records history and adds a tag once (`BulkEditTest`, `SelectManyTest`).

### Your phone, on the v1.3 test APK

- [ ] Tap an account on Home: its page, line and months; Add entry from there picks that account.
- [ ] Fix balance on an account: the balance matches, Spent doesn't change.
- [ ] Tap Food in Where it went: its page; tap a subcategory to filter.
- [ ] The "compared with last month" line under Spent; tap it for Reports.
- [ ] Settings › Reminders › Weekly recap: set it a few minutes ahead on a Sunday and see it arrive.
- [ ] Skip a day: the next morning Home names it; tap the day and save.
- [ ] Hold an entry › Select, pick three, change the category, and check Where it went.
- [ ] Earlier phone checks still hold on the v1.3 APK.

## v1.4 Plan and people

**Goal:** part 3 of the ideas Darsh picked on 12 Dec 2026 (D-59). Budget carry-over needs a database change, so it gets a release of its own. Specs in `specs/v1.4/` (14.1 to 14.6), approved by Darsh on 12 Dec 2026 (D-68).

| Idea | Feature |
|---|---|
| F1 | Budget pace: a tick on each budget bar showing where even spending would be today |
| F2 | Budget carry-over: unspent money (or overspending) moves into next month, chosen per budget. Database change and one cloud step for Darsh |
| F3 | A Paid button on each Coming up row |
| G1 | Remind me to chase someone in 3, 7 or 14 days |
| G2 | Share a whole event on WhatsApp: the total, each share, who owes whom |

| Spec | Feature | Outcome |
|---|---|---|
| 14.1 | Budget pace | A tick on each budget bar and "under pace", "ahead of pace" or "On pace" |
| 14.2 | Budget carry-over | A Carry over switch per budget; "₹5,000 + ₹1,200 carried = ₹6,200" |
| 14.3 | Paid on Coming up | One tap records the bill the right way and moves it on |
| 14.4 | Remind me to chase | A 9 AM nudge with WhatsApp and Later |
| 14.5 | Share an event | One message for the group, with Copy and Open WhatsApp |
| 14.6 | Docs and release | Every doc matches the app; release v1.4 |

Build choices are in D-69.

### Done when

- [ ] Standard checks pass (see [How we work](#how-we-work)).
- [x] Pace is today's share of the month; under, ahead and on pace read right; no line before the 3rd or once over (`BudgetPaceTest`).
- [x] The carry builds up, takes overspends off, never goes below ₹0, and follows a later refund (`CarryOverTest`, `CarryOverRepositoryTest`).
- [x] Old phones upgrade from database version 4 to 5 with carry-over off (`MigrationTest`); backup, restore and sync keep it (`RoundTripTest`, `CloudRoundTripTest`).
- [x] Paid records one instalment or entry and moves the bill on; rules that add themselves have no button (`UpcomingPayTest`, `InvestmentRepositoryTest`, `RecurringRepositoryTest`).
- [x] A chase reminder shows once on its day, Later moves it 3 days, a new one replaces the old, settling up drops it (`ChaseRemindersTest`, `ChaseRepositoryTest`).
- [x] An event's message adds up, says "is settled", and groups over 30 bills by category (`EventShareTest`).

### Before installing the v1.4 test APK

- [ ] Run `supabase/migrations/0004_budget_carry_over.sql` in Supabase's SQL Editor (as with 0003).
- [ ] Back up first (Settings › Backup › Back up now): the database version goes up.

### Your phone, on the v1.4 test APK

- [ ] Plan: each budget bar has a tick about where today falls in the month, and a pace line under it.
- [ ] Edit a budget, turn on Carry over, save. On the 1st, next month's amount shows "+ … carried".
- [ ] Coming up: tap Paid on a subscription and see it move to its next renewal; Paid on a card opens Pay card with the amount due.
- [ ] Someone who owes you: Remind me to chase › Pick a day › tomorrow. At 9 AM the notification comes; try Later and WhatsApp.
- [ ] An event: Share summary › Open WhatsApp › pick a chat, and the message looks right.
- [ ] Tap Safe to spend on Home, and the Safe to spend tile on Entries: a sheet slides up with one amount per account (not added up) and "How it's worked out"; Home and Entries stay one clean number (D-72).
- [ ] Earlier phone checks still hold on the v1.4 APK.

---

## v1.5 Faster to add

**Goal:** part 1 of the ideas Darsh picked on 13 and 14 Dec 2026 (D-75): fewer taps to add an entry, and Safe to spend for the accounts you spend from. Specs in `specs/v1.5/` (15.1 to 15.7). 15.1 was approved and built first (D-73, D-74).

| Spec | Feature | Outcome |
|---|---|---|
| 15.1 | Safe to spend for chosen accounts | Tick All accounts or only some; Home and Entries show that figure |
| 15.2 | Type one line to add | "120 chai cash" fills in the quick add card |
| 15.3 | More icon shortcuts | Transfer and your first widget template on the app icon |
| 15.4 | Quick Settings tile | Add expense from the pull-down panel in any app |
| 15.5 | Saved twice? | A line in the form when the same entry is already there |
| 15.6 | Swipe an entry | Left for Trash (with Undo), right for Add again |
| 15.7 | Docs and release | Every doc matches the app; release v1.5 |

Build choices are in D-77.

### Done when
- [ ] Every v1.5 spec's checks pass on CI, and Darsh has tried each one on his phone.
- [ ] The docs match the app (spec 15.7).

### Your phone, on the v1.5 test APK

- [ ] Safe to spend: tick two accounts in the sheet; Home and the Entries tile ("Available") show just those.
- [ ] Quick add: type "120 chai cash" (use your own category and account names) and see the fields fill in; try the keyboard mic.
- [ ] Hold the app icon: Transfer opens a Transfer form; your first widget template adds its entry.
- [ ] Settings > Home screen > Add the tile for me; pull down the panel from WhatsApp and tap Add expense.
- [ ] Add the same amount from the same account twice today: the second shows "Same as …".
- [ ] Entries: swipe a row left (Undo brings it back), and right (Add again opens filled in). Swiping the month header still changes month.
- [ ] Earlier phone checks still hold on the v1.5 APK.

Idea U6 (fewer taps on Add entry) is already in the app: the amount is ready with the keyboard up, the last account is picked, and Save sits above the keyboard (specs 9.1, 9.8). So it has no spec.

---

## v1.7 Calmer screens

**Goal:** part 2 of the ideas Darsh picked on 13 and 14 Dec 2026 (D-75): calmer, clearer screens. Built on v1.5, since v1.6 is on hold (D-82). Specs in `specs/v1.7/` (17.1 to 17.11).

| Spec | Feature | Outcome |
|---|---|---|
| 17.1 | Sheets for every Home card | One number per card on Home; the list opens in a bottom sheet |
| 17.2 | Numbers that count up | Big numbers roll to their new value after you save |
| 17.3 | Arrows with colours | Every red or green figure also has an arrow or a word |
| 17.4 | Kinder wording | Lines say what happened and never scold |
| 17.5 | Loading that keeps its shape | Grey placeholder rows, so nothing jumps |
| 17.6 | Colours from your wallpaper | A Material You colour choice in Settings > Look |
| 17.7 | Reports in tabs | Spending, Trend and Net worth, one at a time |
| 17.8 | Clearer empty pages | One line and one button on every empty page |
| 17.9 | Logging streak | "12 days in a row" under Latest |
| 17.10 | See-through top on Entries | The list scrolls behind the title, as on Home |
| 17.11 | Docs and release | Every doc matches the app; release v1.7 |

Build choices are in D-84.

### Done when
- [ ] Every v1.7 spec's checks pass on CI, and Darsh has tried each one on his phone.
- [ ] The docs match the app (spec 17.11).

### Your phone, on the v1.7 test APK

- [ ] Home: Accounts, Coming up, Budgets, People and Goals each show one number and one line. Tap each: a sheet with the list; tap a row, then Back, and you're on Home with the sheet closed.
- [ ] Add an expense and watch Safe to spend and Spent roll to the new number.
- [ ] Red and green have arrows or words: "compared with last month" on Home, Reports' Spent and Income, a budget over its limit ("over") in the Budgets sheet.
- [ ] Read Home, Plan, Reports and a budget alert: nothing sounds like a telling-off.
- [ ] With ten years of test data, open Reports and Home: grey shapes, then the numbers, with no jumping.
- [ ] Settings > Look > Colour > From your wallpaper; change your wallpaper and reopen the app.
- [ ] Reports: tap and swipe between Spending, Trend and Net worth; Export from the icon by the filter.
- [ ] Fresh install (or cleared data): each empty page has one line and one button (Accounts, Templates, an empty month in Entries, a search with no results).
- [ ] Log something on two days in a row: "2 days in a row" under Latest.
- [ ] Entries: scroll down and the month header slides away, with no rows showing through under the title; swipe the other way and it comes back. Swiping the month header still changes month.
- [ ] Earlier phone checks still hold on the v1.7 APK.

---


## v1.8 Plan the year

**Goal:** part 3 of the ideas Darsh picked on 13 and 14 Dec 2026 (D-75): plan beyond this month. Specs in `specs/v1.8/` (18.1 to 18.7). No database change. GST on purchases was dropped by Darsh (D-86).

| # | Feature | Outcome |
|---|---|---|
| 18.1 | Month starts on payday | Pick the day your month starts; every "this month" follows it |
| 18.2 | Yearly costs, saved monthly | Yearly subscriptions spread over 12 months on Plan and in Safe to spend |
| 18.3 | One monthly budget over all | The overall budget shows how much the category budgets take up |
| 18.4 | Bank charges | A Bank charge tag and its total in Reports |
| 18.5 | Your year in review | Swipeable pages for the year, from Reports and Home in January |
| 18.6 | What's pending with a person | A person's page lists what they owe you and what you owe them, item by item |
| 18.7 | Docs and release | Every doc matches the app; release v1.8 |

Build choices are in D-88.

### Done when
- [ ] Every v1.8 spec's checks pass on CI, and Darsh has tried each one on his phone.
- [ ] The docs match the app (spec 18.7).

### Your phone, on the v1.8 test APK

- [ ] Settings > Entries > Month starts on: pick your payday (say the 25th). Entries shows the month's dates under its name ("25 Nov – 24 Dec"); Home's Spent, budgets, Safe to spend and Reports' Month follow it. Set it back to the 1st if you prefer.
- [ ] Plan > Yearly costs > Add a yearly cost (your insurance). The card says "Put aside ₹X this month", and Safe to spend's "How it's worked out" tab shows the same line.
- [ ] With an overall budget and some category budgets: the overall card on Plan (and its row in the Home Budgets sheet) says how much the category budgets take up. Edit the overall budget: it shows what the category budgets add up to.
- [ ] Add an expense and tap the Bank charge chip under Tags. Reports > Spending shows "Bank charges ₹X · 1 entry"; tap it and the report shows only charges.
- [ ] Reports > Year > Your 2026 so far: swipe through the pages, then Close.
- [ ] People > someone who owes you and whom you owe: the Pending section lists both sides item by item, and the overall matches the headline. Tap an item to open its entry.
- [ ] Earlier phone checks still hold on the v1.8 APK.

## v1.9 Partner mode

**Goal:** idea N12 (D-75): share the accounts and budgets you choose with one other person, who sees them in their own app. Specs in `specs/v1.9/` (19.1 to 19.4). The phone's database stays at version 5; the cloud gets `supabase/migrations/0005_partner.sql`, which Darsh runs once.

| # | Feature | Outcome |
|---|---|---|
| 19.1 | Invite a partner | Link with one person by a 6-letter code; either can stop sharing |
| 19.2 | Choose what to share | Tick the accounts and budgets they can see; notes stay private unless you switch them on |
| 19.3 | Your partner's page | See what they share, from the People tab, without it mixing into your own numbers |
| 19.4 | Docs and release | Every doc matches the app; release v1.9 |

Build choices are in D-92. Darsh won't test with a second phone for now (D-91), so the phone checks below stay open until he does.

### Done when
- [ ] Every v1.9 spec's checks pass on CI. Darsh has run `0005_partner.sql` in Supabase.
- [ ] Darsh has tried it with a second phone (later, D-91).
- [ ] The docs match the app (spec 19.4).

### Your phone, on the v1.9 test APK (two phones, two Google accounts)

- [ ] Supabase › SQL Editor: run `supabase/migrations/0005_partner.sql` once.
- [ ] Phone A: Settings › Partner › Invite a partner. A 6-letter code appears with Copy and Share.
- [ ] Phone B (signed in with another Google account): Settings › Partner › I have a code, type it, Link. Both phones say "Linked with … since …".
- [ ] Phone A: tick one account and the overall budget. Sync (Settings › Cloud sync › Sync now).
- [ ] Phone B: People shows "… shares 1 account and 1 budget" at the top. Open it: the balance, This month and the budget match phone A. Tap the account for its entries. Nothing can be changed.
- [ ] Phone B offline: the page still opens, with "Offline. Showing what … shared at …".
- [ ] Either phone: Stop sharing. The row on People goes away.

## v1.9.2 Calmer screens, and v1.10 Your own colour

**Goal:** Darsh's feedback on v1.9 (issue 192, D-93, D-95), then idea 20.1 (D-94). v1.9.2 = PR 193: Filter reports folded into four rows, a person's page shows the pending message itself with Copy, Settings rows lined up (reminder times as a pill to tap), Entries days fold, clearer font sizes, and a screen test that measures every card's spacing from its picture and stops the build on an uneven one. v1.10 = PR 194: Settings > Make your own colour (spec `specs/v1.10/20.1-your-own-colour.md`). No database change.

### Done when
- [x] Every check passes on CI.
- [x] Darsh said "Looks good" on test build 720 (23 Dec 2026).

## v1.11 Planned entries

**Goal:** an entry dated in the future can be found again and doesn't change today's balance (D-96). Spec `specs/v1.11/21.1-planned-entries.md`. No database change. The test build also has Transfers to send back (spec 21.2), the Transfers chip (spec 21.3) and filters on Entries (spec 21.4).

### Done when
- [ ] Every check in spec 21.1 passes on CI.
- [ ] Darsh has checked the test build on his phone.

## v1.11 Transfers to send back

**Goal:** see every transfer you still have to send back in one list, whatever its month (D-97). Spec `specs/v1.11/21.2-transfers-to-send-back.md`. No database change.

### Done when
- [ ] Every check in spec 21.2 passes on CI.
- [ ] Darsh has checked the test build on his phone.

## Done when, checked again

Every earlier *Done when* line (v0.2 to v0.9), sorted into what an automatic test checks on every change and what needs your phone. The automatic ones are ticked in their release above.

| Release | Line | Checked by |
|---|---|---|
| v0.2 | Four transaction types and every balance | `AccountBalanceTest`, `MoneyAddsUpTest` |
| v0.2 | A refund lowers its expense | `EntryListTest`, `MoneyAddsUpTest` |
| v0.2 | Recurring entry appears without opening the app | `RecurringRepositoryTest` (the rule) and **your phone** (the daily job) |
| v0.2 | Undo, history, trash, permanent delete | `HistoryUndoTrashTest`, `HistoryTest` |
| v0.2 | Search by text, amount and dates | `SearchQueryTest`, `SearchRulesTest` |
| v0.2 | Backup restored on a fresh install | `BackupTest`, `RoundTripTest` |
| v0.3 | Split methods and rounding | `SplitTest` |
| v0.3 | Only your share counts | `MoneyAddsUpTest`, `SplitEntryTest` |
| v0.3 | Balances after splits, loans and settle ups | `PersonBalanceTest`, `SettleTest`, `SettleUpTest` |
| v0.3 | Event totals | `EventsTest` |
| v0.3 | WhatsApp message breakdown | `ReminderTest` |
| v0.3 | Copy puts the message on the clipboard | **your phone** |
| v0.4 | Billed and unbilled match a real statement | `CardCycleTest` (the rules) and **your phone** (a real statement) |
| v0.4 | Reminders on time, even after a restart | `ReminderEngineTest`, `SubscriptionRemindersTest` and **your phone** (restart) |
| v0.4 | Salary on its date | `IncomeRepositoryTest`, `RecurringRepositoryTest` |
| v0.5 | Report totals match the list | `MoneyAddsUpTest`, `ReportRepositoryTest` |
| v0.5 | Comparisons with the previous period | `PeriodsTest` |
| v0.5 | Net worth | `NetWorthTest`, `NetWorthRepositoryTest`, `MoneyAddsUpTest` |
| v0.5 | CSV opens in a spreadsheet, PDF looks clean | `CsvExportTest` and **your phone** (the PDF's look) |
| v0.6 | Budget alerts fire once at each point | `BudgetRepositoryTest`, `BudgetAlertPointsTest`, `OwnAlertPointsTest` |
| v0.6 | Safe to spend | `PlannerTest`, `MoneyAddsUpTest` |
| v0.6 | NAV daily and matches a fund app | `AmfiTest`, `NavUpdaterTest` and **your phone** (compare with a fund app) |
| v0.6 | 80C resets each April | `Tax80CTest` |
| v0.7 | Offline changes upload later | `PendingChangesTest`, `SyncEngineTest` |
| v0.7 | Fresh install restores after sign in | `RestoreTest`, `CloudRoundTripTest` |
| v0.7 | Another account can't see your rows | `CloudSchemaTest` (every cloud table has its own-rows rule) |
| v0.7 | Last edit wins | `SyncRulesTest`, `SyncEngineTest` |
| v0.8 | AI numbers match yours | `AiSummaryTest`, `ReportAiTest` |
| v0.8 | Summaries only | `AiSummaryTest` |
| v0.8 | Gemini answers when Groq is off | The cloud function's own tests (CI job `ai-function`) |
| v0.9 | Widget and quick add | `WidgetTest`, `QuickAddSaveTest` and **your phone** (from the home screen) |
| v0.9 | Daily reminders, skipped when logged | `DailyRemindersTest` |
| v1.2 | Vibrations | `TickGateTest`, `HapticsTest` and **your phone** (the feel) |
| v1.2 | No-spend days | `NoSpendDaysTest` |
| v1.2 | Reminder wording | `ReminderNoteTest` |
| v1.2 | Widget templates | `WidgetTemplatesTest`, `TemplateQuickAddTest` and **your phone** (from the home screen) |
| v1.2 | Back to where you were | `TrailTest`, screen test "Plan shortcut then Back" |
| v1.2 | Plan shortcuts and search on every tab | Screen tests "Plan shortcut", "search on every tab" |
| v1.2 | Add again | `AddAgainTest` |
| v1.2 | Sums and Save and add another | `AmountSumTest`, `SumsAndAddAnotherTest` |
| v1.2 | Swipe months | `MonthSwipeTest` and **your phone** (the gesture) |
| v1.2 | Saved glow | `SavedGlowTest` and **your phone** (the look) |
| v1.3 | Account page and balance fix | `AccountMoneyTest`, `BalanceFixTest`, `AccountPageTest`, screen test "account page" |
| v1.3 | Category page | `CategoryPageTest`, screen test "category page" |
| v1.3 | Compared with last month, running ahead | `VsLastMonthTest`, `RunningAheadTest` |
| v1.3 | Weekly recap | `WeeklyRecapTest` and **your phone** (the notification) |
| v1.3 | Catch up missed days | `CatchUpTest`, `CatchUpDaysTest` |
| v1.3 | Change many entries | `BulkEditTest`, `SelectManyTest`, screen test "select many" |
| v1.4 | Budget pace | `BudgetPaceTest` and **your phone** (where the tick sits) |
| v1.4 | Budget carry-over | `CarryOverTest`, `CarryOverRepositoryTest`, `MigrationTest`, `RoundTripTest`, `CloudRoundTripTest` |
| v1.4 | Paid on Coming up | `UpcomingPayTest`, `InvestmentRepositoryTest`, `RecurringRepositoryTest` and **your phone** (a subscription leaves Coming up) |
| v1.4 | Remind me to chase | `ChaseRemindersTest`, `ChaseRepositoryTest` and **your phone** (the notification) |
| v1.4 | Share an event | `EventShareTest` and **your phone** (WhatsApp) |
| v1.7 | Sheets for every Home card | `HomeLinesTest`, screen test "home card opens its sheet" |
| v1.7 | Numbers that count up | `CountUpTest`, `CountUpMoneyTest` and **your phone** (the feel) |
| v1.7 | Arrows with colours | `ArrowsTest` |
| v1.7 | Kinder wording | `KindWordsTest`, `BudgetsTest` |
| v1.7 | Loading that keeps its shape | `WhenLoadedTest`, `SpeedTest` and **your phone** (no jumping) |
| v1.7 | Colours from your wallpaper | `WallpaperTest` and **your phone** (your wallpaper) |
| v1.7 | Reports in tabs | `ReportTabTest`, screen test "report tabs" |
| v1.7 | Clearer empty pages | Screen test "empty accounts page adds an account" |
| v1.7 | Logging streak | `StreakTest`, `StreakHomeOptionTest` |
| v1.7 | See-through top on Entries | Screen test "entries top is see-through" and **your phone** (the look) |
| v1.8 | Month starts on payday | `PayMonthTest`, `VsLastMonthTest`, `PaydayMonthTest`, screen test "month starts on payday" |
| v1.8 | Yearly costs | `YearlyCostsTest`, screen test "yearly costs card adds a yearly cost" |
| v1.8 | Overall budget line | `OverallBudgetTest` |
| v1.8 | Bank charges | `BankChargeTest`, `BankChargesTest` |
| v1.8 | Year in review | `YearReviewTest`, screen test "year in review opens from reports" and **your phone** (the January line) |
| v1.8 | Pending with a person | `PendingTest`, screen test "person page lists what's pending" |
| v1.9 | Invite a partner by code | `PartnerRulesTest`, `CloudSchemaTest.partnerTablesArePrivate` and **your phone** (two phones) |
| v1.9 | Only what you tick is shared, never people | `PartnerRulesTest`, `PartnerJsonTest` and **your phone** |
| v1.9 | Your partner's page, read-only and kept apart | `PartnerRulesTest` and **your phone** |
| v0.9 | Fast with ten years of data | `SpeedTest` |

**Your phone, once on the v1.1 APK:** a recurring entry appears on its day without opening the app; Copy on a WhatsApp reminder; billed and unbilled against a real card statement; a reminder after restarting the phone; a PDF export looks clean; a fund's NAV matches a fund app; the widget and quick add from the home screen.

---

## Backlog

New ideas that come up while building go here, never into the feature being built. Each one gets a release before work starts.

| Date | Idea | Release |
|---|---|---|
| 4 Dec 2026 | Per person, copy-ready WhatsApp statement listing each entry's date, description, category and share, plus the total owed. Uses existing data, no database change. | v0.3, as part of 3.9 (D-12) |
| 5 Dec 2026 | Tax for the financial year (April to March), beyond the 80C helper. Darsh will decide the details after the current releases are built. | To be decided |
| 11 Dec 2026 | Alert points chosen per budget (for example 50%, 75%, 90%, 100%, or none) instead of the fixed 80% and 100%. | v1.0, spec 10.6 (Darsh) |
| 11 Dec 2026 | Warn when an entry is saved with a date before its account's opening date, since such entries don't count in the balance or safe to spend. | v1.0, spec 10.1 (Darsh) |
| 11 Dec 2026 | Budget alert points you type in yourself (any percent, such as 65% or 120%), added to the ready choices. 80% and 100% stay the default for a new budget. | v1.1, spec 11.1 (Darsh) |
| 11 Dec 2026 | Home sections you can choose and put in your own order: show or hide each card (safe to spend, accounts, where it went, upcoming bills, and so on) and drag them up or down. Each card's contents can be set too (Darsh). | v1.1, spec 11.2 (Darsh) |
| 12 Dec 2026 | Ease-of-use ideas from a walk through every screen and research into what people want from expense trackers (A1 to H2), plus Darsh's own: templates on the widget that he picks, and a livelier daily reminder. | v1.2, v1.3 and v1.4 (D-59) |
| 12 Dec 2026 | Hide amounts inside the app (E2) and importing a bank statement file (K1). | Not picked by Darsh |
| 13 Dec 2026 | Ideas from research into what people want and nicer screens: N1 to N12 and U1 to U10 (all picked by Darsh). | v1.5 to v1.9 (D-75, D-82) |
| 14 Dec 2026 | Upload a bank statement in Settings and tick the rows to add as entries. | Later (Darsh, D-75); v1.6, on hold (D-82) |
| 17 Dec 2026 | A see-through top on Entries, like Home and the other tabs. | v1.7, spec 17.10 (Darsh) |

---

## Requirement map

Every requirement in `README.md`, and the release that delivers it.

| README section | Requirement | Release | Built |
|---|---|---|---|
| 1 Transactions | Expense, income, transfer, refund or cashback (refund reduces original) | v0.2 | Yes |
| 1 Transactions | Fields: amount, date, time, category, subcategory, account, note, tags | v0.2 | Yes |
| 1 Transactions | Editable categories with subcategories, icon, colour | v0.2 | Yes |
| 1 Transactions | Editable accounts with types, icon, colour, opening and live balance | v0.2 | Yes |
| 1 Transactions | Recurring entries and quick templates | v0.2 | Yes |
| 1 Transactions | Edit history and undo | v0.2 | Yes |
| 1 Transactions | Trash with restore and permanent delete | v0.2 | Yes |
| 2 Search | Search by text, amount range and date | v0.2 | Yes |
| 3 Credit cards | Statement and due date, billed and unbilled, due reminder | v0.4 | Yes |
| 4 Splits | Split equally, exact, shares, percent | v0.3 | Yes |
| 4 Splits | Only own share counts as expense | v0.3 | Yes |
| 4 Splits | Bills others paid | v0.3 | Yes |
| 4 Splits | Events | v0.3 | Yes |
| 4 Splits | Loans lent and borrowed | v0.3 | Yes |
| 4 Splits | Per person balance | v0.3 | Yes |
| 4 Splits | Settle up with partial payments | v0.3 | Yes |
| 4 Splits | WhatsApp reminder | v0.3 | Yes |
| 5 Income | Salary as recurring entry | v0.4 | Yes |
| 5 Income | Dad allowance, variable, own line in reports | Dropped (D-19): a category Darsh makes himself | Dropped |
| 6 SIPs | SIP schedules with auto entry or reminder | v0.6 | Yes |
| 6 SIPs | SIP amount and fund history | v0.6 | Yes |
| 6 SIPs | Live NAV from AMFI, value and returns | v0.6 | Yes |
| 6 SIPs | 80C tax helper | v0.6 | Yes |
| 7 Subscriptions | Fields, renewal reminder, monthly total | v0.4 | Yes |
| 8 Planning | Budgets with 80% and 100% alerts | v0.6; points per budget v1.0 (10.6); your own points v1.1 (11.1) | Yes |
| 8 Planning | Savings goals | v0.6 | Yes |
| 8 Planning | Safe to spend | v0.6 | Yes |
| 8 Planning | Upcoming bills, next 30 days | v0.6 | Yes |
| 9 Reports | Periods and custom ranges with comparison | v0.5 | Yes |
| 9 Reports | Category, trends, top spends, income vs expense, savings rate | v0.5 | Yes |
| 9 Reports | Calendar view | v0.5 | Yes |
| 9 Reports | Net worth month over month | v0.5 (NAV values from v0.6) | Yes |
| 9 Reports | Filters by account, category, tag, person | v0.5 | Yes |
| 9 Reports | CSV and PDF export | v0.5 | Yes |
| 10 AI | Monthly or on demand report with suggestions | v0.8 | Yes |
| 10 AI | AI chat | v0.8 | Yes |
| 10 AI | Free hosted LLM API, summaries only | v0.8 | Yes |
| 11 Basics | Offline first | v0.1 onwards | Yes |
| 11 Basics | Cloud sync | v0.7 | Yes |
| 11 Basics | Home screen widget and quick add | v0.9 | Yes |
| 11 Basics | Fingerprint lock | v0.1, removed in v0.7 (D-23) | Dropped |
| 11 Basics | Backup and restore | v0.2 (cloud copy v0.7) | Yes |
| 11 Basics | Dark mode | v0.1 | Yes |
| 11 Basics | Indian rupee default | v0.1 | Yes |
| 11 Basics | Daily log reminder | v0.9 | Yes |
| 11 Basics | Home your way (live editor) | v1.1 (11.2) | Yes |
| 11 Basics | Widget template buttons | v1.2 (12.4) | Yes |
| 11 Basics | Vibrations, Back trail, Plan shortcuts, search on every tab, swipe months, saved glow | v1.2 (12.1, 12.5, 12.6, 12.9, 12.10) | Yes |
| 1 Transactions | Add again, press-and-hold menu, sums, Save and add another | v1.2 (12.7, 12.8) | Yes |
| 9 Reports | No-spend days on the calendar | v1.2 (12.2) | Yes |
| 11 Basics | Livelier daily reminder | v1.2 (12.3) | Yes |
| 1 Transactions | Account pages, fix a balance, category pages | v1.3 (13.1, 13.2, 13.3) | Yes |
| 1 Transactions | Change many entries at once, catch up missed days | v1.3 (13.8, 13.7) | Yes |
| 8 Planning | Compared with last month, running ahead | v1.3 (13.4, 13.5) | Yes |
| 11 Basics | Weekly recap | v1.3 (13.6) | Yes |
| 8 Planning | Budget pace, budget carry-over, Paid on upcoming bills | v1.4 (14.1, 14.2, 14.3) | Yes |
| 4 Splits | Remind me to chase, share an event | v1.4 (14.4, 14.5) | Yes |

---

## Later and out of scope

- **Later:** uploading a bank statement in Settings to pick rows to add as entries (Darsh, 14 Dec 2026, D-75).
- **Out of scope:** automatic reading of bank SMS messages (D-54: Play Protect blocks the app when it asks for SMS permission), receipt photos, debt simplification, automatic category suggestions, XIRR, LLM market analysis.
