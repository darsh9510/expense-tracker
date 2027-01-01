# CLAUDE.md

Rules for any AI session working on this code. Keep this file short.

## Read first
`docs/PLAN.md` (where we are and how we work), `docs/ARCHITECTURE.md`, `docs/DECISIONS.md`, `docs/DATABASE.md`.
The requirements are in `docs/README.md`. Darsh also keeps copies of these docs in his project folder on his PC: keep both in step.

## Commands
- No Android SDK is needed locally: GitHub Actions builds everything (`.github/workflows/build.yml`).
- Tests: `./gradlew test`. Build: `./gradlew assembleDebug assembleRelease`.
- `debug` is the test build (shows the Developer section: unfinished screens, ten-year test data, start-up timings). `release` is the daily app. Both are signed with the same key.
- Each pull request publishes a pre-release `pr-N` with both APKs; a push to `main` publishes `build-N`. Darsh creates each `vX.Y` release on GitHub (sessions can't push tags).
- Plain Kotlin `core:common` tests can run outside Android Studio in a small Gradle project; everything else is checked on CI.

## How we work
1. One feature = one spec in `specs/` (from `specs/_TEMPLATE.md`), approved by Darsh before code.
2. Tests first, written from the spec's checks.
3. One branch and one pull request per feature. Never merge a pull request unless every check is green (D-10). Pull requests with a visible change wait for Darsh's OK on the test APK.
4. Unfinished screens are hidden behind the developer switch.
5. Bugs: a GitHub Issue, then a failing test that reproduces it, then the fix, shipped as a patch version (vX.Y.Z).
6. New ideas go to the Backlog in `docs/PLAN.md`, never into the feature being built.
7. Every decision gets a new dated entry in `docs/DECISIONS.md`. Old entries are never edited.

## Patterns
- Navigation (`app/.../ui/AppShell.kt`): `route = X` opens a page on the trail, `back()` returns to the page you came from, `replaceWith(X)` swaps a finished form for a new page, `startAt(X)` begins a fresh trail from a notification (spec 12.5).
- Entry rows in lists go through `EntryHold` in `core:designsystem`: tap opens, press and hold shows Add again, Edit, Move to Trash, and a just-saved entry glows (`SavedGlow`, specs 12.7 and 12.10).
- Choosing many entries (spec 13.8): `EntrySelection` in `core:designsystem` is turned on only for Entries, search, the account page and the category page; each of those calls `OfferForSelection(ids)` for Select all. Changes run through `BulkEditor` (one database transaction).
- Coming up rows (spec 14.3): each feature's `UpcomingSource` sets `payRoute` for the Paid button; `UpcomingPay.firstOnly` keeps it on the soonest date of each bill.
- Notification buttons (spec 14.4): `Notice.actions`; a button with `inBackground` goes to `NoticeActionReceiver` in `app/reminders` instead of opening the app.
- One-line add (spec 15.2): `OneLine` in `feature:transactions` domain matches only the user's own category, subcategory and account names, never past entries.
- Swiping entry rows (spec 15.6) lives in `EntryHold`: a swipe to Trash waits 5 seconds for Undo, then calls `EntryActions.moveToTrash`.
- Home cards (spec 17.1): `SummaryCard` (one number, one line) opens a `HomeSheet` in `core:designsystem`; a row closes the sheet before opening its page.
- Big numbers roll with `rememberCountUp` (spec 17.2); red or green comparisons go through `ChangeLine` and `Arrows` (spec 17.3); loading uses `LoadingCard`, `LoadingRows` and `WhenLoaded` (spec 17.5).
- App text never scolds and has no "!" (spec 17.4, `KindWordsTest`).
- Months (spec 18.1): every "this month" goes through `PayMonth` in `core:common` (`now`, `of`, `range`, `start`, `end`), never `YearMonth.now()` or `atDay(1)`. Flows follow `PayMonth.day`. Tests that call `PayMonth.setDay` set it back to 1. Calendar months stay for income, recurring dates, card cycles, net worth and the year in review.
- Planned entries (spec 21.1): an entry dated after today stays out of every balance until its date. Balance queries take `:today`; screens follow `AppDay.days()`, which moves on at midnight. Month wheels and swiping stop at `EntryRepository.observeLastMonth()`.
- Partner mode (spec 19): the partner only reads `partner_snapshots`, a JSON copy your phone writes after each sync (`PartnerPublisher`); it lives in a private file, never in Room. `partners` and `partner_snapshots` are `CLOUD_ONLY_TABLES`.
- To send back (spec 21.2): a transfer carrying the `SendBack.TAG` tag; its returns are transfers with `refundOfId` set, so anything that reads `refundOfId` as a refund must check the type is `REFUND`.
- Feedback is a vibration through `LocalHaptics` (respects the Settings switch, spec 12.1), never a pop-up.

## Hard rules
- Money is always `Long` paise. Never `Float` or `Double` for money.
- Layers: UI -> ViewModel -> domain -> data. The domain layer has no Android imports.
- Every table has the shared columns from `docs/DATABASE.md` section 1.
- Database changes are additive numbered migrations with a migration test. Never use `fallbackToDestructiveMigration`.
- Room schemas are exported to `core/database/schemas/` and committed.
- The AI never receives notes or raw entries, only summaries.
- Icons come from Material Symbols via `AppIcon` in `core/designsystem`. Never emoji (D-11, enforced by a test).
- The daily APK must stay under 15 MB (D-13, checked by CI). Add a library only when it earns its size.
- Never commit signing keys, passwords or API keys. The repository is public.
- No pop-up or snackbar bars anywhere in the app; messages are lines on the screen.
- No SMS permission (D-54).
- Explain things to Darsh in plain English: he has no app development experience.
