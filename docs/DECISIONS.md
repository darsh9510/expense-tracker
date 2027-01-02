# Expense Tracker: Decision Log

Every important decision, newest first. Each entry says what was decided, why, and what it affects.

**Rules for this file:**
- Old entries are never edited or deleted.
- If a decision changes, add a new entry that says which entry it replaces, and mark the old one *Replaced by D-xx*.
- Numbers only go up (D-01, D-02, ...).

---

## D-100: Filters get their own button on Entries, and accounts
**Date:** 2 January 2027 · **Status:** Active

**Decision:** Darsh asked for accounts in the filter list, and said that having the filters inside search isn't intuitive. Entries gets a filter button next to the search button (spec 21.4). It opens the same page with the filters unfolded and no keyboard. Several accounts can be picked, and a transfer is found from either of its accounts. Show N entries folds the filters into one line.

**Why:** the filters could only be found by opening search first, and they pushed the results off the screen.

**Affects:** `SearchForm`, `SearchScreen`, `SearchViewModel`, `TransactionDao.search`, the top bar on Entries.

---

## D-99: Transfers only, on Entries
**Date:** 2 January 2027 · **Status:** Active

**Decision:** Darsh asked to see only the transfers ("Need that filter as well"). Entries gets a Transfers chip under the month's totals (spec 21.3). It shows only when the month has transfers, and stays on while changing month, like the Spent and Income filters. Search can already show transfers from every month.

**Why:** transfers were mixed in with everything else, and only Spent and Income could be tapped to filter.

**Affects:** `TotalFilter` and `EntryList.filtered`, `TransactionsScreen`.

---

## D-98: Earlier transfers get their own list to mark from (v1.11, spec 21.2)
**Date:** 1 January 2027 · **Status:** Active

**Decision:** on the first test build Darsh couldn't see transfers made before it. They showed only after opening each one, tapping Edit and turning the switch on. The Accounts page now has Transfers to send back: every saved transfer of any month, newest first, each with a switch. The Home sheet opens it too.

**Dated ahead:** Darsh's own transfer is dated a month ahead, which Entries couldn't reach. The list includes those, marked "Planned for 1 Feb 2027". Until that date they stay out of the total and have no Send back button, because the money hasn't moved (spec 21.1).

**Why:** the app can't know which earlier transfers have to go back, so you still choose, but choosing should be one tap and easy to find. It is on Accounts because Home's card stays hidden while nothing is marked.

**Affects:** `MarkTransfersScreen`, `EntryRepository`, `TransactionDao`, the Accounts page, Home's To send back sheet.

---

## D-97: Transfers to send back approved (v1.11, spec 21.2)
**Date:** 1 January 2027 · **Status:** Active

**Decision:** Darsh asked to see the transfers marked to be transferred again, overall and not by month, and approved spec 21.2 ("Yes, build it"). A transfer gets a "Send this back later" switch. Home gets a To send back card, there only while something is marked, whose sheet lists every marked transfer of any month. Send back opens the transfer the other way round for what is left, so it can go back in parts.

**Build choices:** the mark is an ordinary tag, "Send back", as Bank charge is, and a return points to its transfer through `refund_of_id`, so neither the phone nor the cloud database changes. Renaming or deleting that tag on the Tags page therefore clears the marks. A return stays when its transfer goes to Trash, because that money did move. (D-96 is planned entries, on its own pull request.)

**Why:** nothing in the app could mark a transfer before, and every list is by month, so money borrowed from one of your own accounts was easy to forget.

**Affects:** `SendBack` and `HomeLayout` in `core/common`, `TransactionDao`, `EntryRepository`, `EntryForm`, the entry form, the entry's page, Home.

---

## D-96: Future-dated entries become planned entries
**Date:** 1 January 2027 · **Status:** Active · **Replaces:** the "Future months can't be picked" line of D-33

**Decision:** An entry dated after today stays allowed and becomes a planned entry: you can open its month, it shows in Coming up, and it stays out of balances until its date. The month wheels list only months that can be opened. Darsh chose this ("Go with the first one") over only opening up the months, or not allowing future dates. The details are in spec 21.1 (v1.11).

**Why:** Darsh could save an entry in a future month but not go there, and the wheels could rest on December 2027 in January 2027. Future entries also changed today's balance as soon as they were saved.

**Affects:** `MonthChoice`, `MonthSwipe`, `MonthPicker`, Reports' month wheels, the balance queries, people's balances, net worth, Coming up, Safe to spend.

---

## D-95: The pending message is shown on the person's page, not a Copy button on People
**Date:** 23 December 2026 · **Status:** Active · **Replaces:** the People line of D-93

**Decision:** Darsh meant the Copy on a person's page: he wants the message itself to show, not only a button. Each person's page now has a "Message to send" card under the overall line, with the message written out exactly as Copy pastes it, and Copy at its top. The Copy icon on People tab rows (D-93) is taken back out; Darsh said "Not on the peoples tab".

**Why:** Darsh, 23 Dec 2026, with a screenshot of Om's page.

**Affects:** `PersonScreen`, `PeopleScreen`, `PeopleViewModel`, `ScreenPictures`.
## D-94: Your own colour theme approved (v1.10, spec 20.1)
**Date:** 23 December 2026 · **Status:** Active

**Decision:** Darsh asked for users to choose their own colour palette and approved the plan ("Yes, build it"): keep the ready-made colours, add Make your own with a colour slider and a strength slider and a live preview, and build the rest of the palette from that one colour so text stays readable. It's v1.10, spec 20.1. The headings became App theme and Colour theme.

**Why:** a fully free palette can easily make text unreadable; one colour plus worked-out shades can't.

**Affects:** `OwnColour` and `AccentColors` in `core/designsystem`, Settings › Look, setting `theme_own_colour`.

---

## D-93: Calmer screens after v1.9 (issues 190 and 192)
**Date:** 23 December 2026 · **Status:** Active

**Decision:** From Darsh's feedback on v1.9:
- Month starts on is a bottom sheet with the days as a full-width 7 × 4 grid and a "This month runs … to …" line (v1.9.1).
- Filter reports folds into four rows (Accounts, Categories, Tags, People), each saying what's picked. Categories shows only main categories; picking one shows its subcategories under "Only part of Food?", and picking one of those narrows it.
- People: each person who owes or is owed has a Copy button on their row, which copies the same "what's pending" message as their page. The row says "Copied" for a moment instead of a pop-up.
- Settings: Vibrations lines up with the rest of its card; each reminder's name, time and switch sit on one line, the time as a soft pill.
- Entries: each day is a bold band; tap it to fold that day's entries (it then says how many). A new month starts unfolded.
- Screen tests now check every card for text that isn't evenly placed (CARD CHECK).

**Why:** Darsh found these screens cluttered or off-centre.

**Affects:** `FilterSheet`, `PeopleScreen`, `SettingsScreen`, `TransactionsScreen`, `ScreenPictures`.

---

## D-92: v1.9 build choices
**Date:** 23 December 2026 · **Status:** Active

**Decision:** Choices made while building Partner mode:
- Inviting (19.1) and choosing what to share (19.2) are on one page, Settings › Partner, so they shipped as one pull request.
- A budget is shared by its category (or `all` for the overall budget), so a ticked budget stays shared from month to month.
- On your partner's page an account's entries are shown in place, a month at a time with arrows and a sideways swipe. Entries don't open a summary page (spec 10.2), because the row already shows everything shared (title, date, note, amount) and there's nothing to edit.
- A ticked change reaches your partner after your next sync, which runs soon after any change.
- Before `0005_partner.sql` is run, Settings › Partner says so in a line instead of failing.

**Why:** simplest way to meet the specs without new screens to maintain.

**Affects:** `feature/sync` (`PartnerRepository`, `PartnerSettingsScreen`, `PartnerPageScreen`), `app/partner/AppPartnerSource`.

---

## D-91: v1.9 specs approved; no two-phone test
**Date:** 23 December 2026 · **Status:** Active

**Decision:** Darsh approved the v1.9 Partner mode specs 19.1 to 19.4 ("just build the feature", 23 December 2026). He won't test it with a second phone for now ("if in future I'll test, I'll tell you"), so its phone checks stay open in PLAN.md. The partner sees a shared copy that your own phone writes after each sync (spec 19.2), so no other cloud table becomes readable by anyone else.

**Why:** Darsh's call; keeping the shared data to one row written by the owner's own app is the safest way to share.

**Affects:** `specs/v1.9/`, `supabase/migrations/0005_partner.sql`.

---

## D-90: In Partner mode the partner can only look
**Date:** 23 December 2026 · **Status:** Active

**Decision:** Darsh picked "See only" (23 December 2026). A partner sees the accounts and budgets you share in their own app, but can't add, change or delete anything of yours. Adding to a shared account, like a joint account, can come in a later release.

**Why:** it fits in one release, and nobody else can change your data.

**Affects:** specs 19.1 to 19.3, `supabase/migrations/0005_partner.sql` (read-only rules).

---

## D-89: The pending list is laid out as cards, with Copy
**Date:** 23 December 2026 · **Status:** Active

**Decision:** On the build 673 test app Darsh said the person page's Pending list read as plain paragraphs, and asked for it to look presentable with a copy and paste option. Each side ("Rahul owes you", "You owe Rahul") is now a card with its total in the heading. Each item is a row with a date chip, what it was, a small line with the share, any part paid and the event, and the amount still open on the right. The overall sits in a coloured strip at the bottom with a **Copy** button, which puts the whole list on the clipboard as text. A line says "Copied. Paste it anywhere." instead of a pop-up.

**Why:** Darsh's feedback (23 December 2026).

**Affects:** spec 18.6.

---

## D-88: How some v1.8 details were built
**Date:** 23 December 2026 · **Status:** Active

**Decision:** Small choices made while building v1.8, inside the approved specs:
- **Payday month (18.1):** income schedules, recurring dates, card cycles, net worth (month ends) and the AI chat's tables stay on calendar months. The month start day is read when the app, the widget or a reminder starts, so every screen agrees.
- **Overall budget (18.3):** the line compares each budget's own amount, before any carry-over (spec 14.2).
- **Bank charges (18.4):** tapping the Reports line narrows the whole report to the Bank charge tag, the same as picking it in the filter, so the categories and top spends show only the charges. There is no separate tag page.
- **Year in review (18.5):** it opens as its own page (Close returns to where you were). "Longest run" counts days in a row with an entry dated that day; the Home streak (17.9) counts the day an entry was saved, which reports can't see. A year with fewer than 10 entries shows only the totals and Kept pages.
- **Pending list (18.6):** the spec said money left over after one side is paid off "pays off the other side". In money terms an overpayment is owed back, so it shows as a "Paid ahead" item on the other side. This keeps the rule that the open amounts add up to the balance. When the balance is zero the section is hidden, even if bills both ways are still open on their own.

**Why:** keep each feature light, correct with money, and in line with the rest of the app.

**Affects:** specs 18.1 to 18.6.

---

## D-87: v1.8 adds the pending list on a person's page
**Date:** 23 December 2026 · **Status:** Active

**Decision:** A person's page shows, item by item, what they still owe you and what you still owe them, with the overall balance (spec 18.6). Payments from them pay off their oldest bills first, payments from you pay off yours, and money left over pays off the other side. It goes into v1.8 because Darsh asked for it while v1.8 was being built.

**Why:** Darsh, 23 December 2026: "even if i owe someone, give me the exact list of what they owe me and what i owe them ... give that list when I click on that person."

**Affects:** spec 18.6.

---

## D-86: v1.8 specs approved, without GST
**Date:** 23 December 2026 · **Status:** Active

**Decision:** Darsh approved the v1.8 "Plan the year" specs: 18.1 month starts on payday, 18.2 yearly costs saved monthly, 18.3 one monthly budget over all, 18.4 bank charges, 18.5 your year in review, 18.6 docs and release. He dropped GST on purchases (idea N11), so v1.8 needs no database change.

**Why:** Darsh, 23 December 2026: "All except the gst one".

**Affects:** specs 18.1 to 18.6, the Backlog.

---

## D-85: Entries' month header hides while scrolling
**Date:** 22 December 2026 · **Status:** Active

**Decision:** On the v1.7 test build, Darsh found the month header on Entries didn't look good: rows showed through between the title and the month. The header's backdrop now covers the space up to the title, and the header slides up out of sight while you scroll down the list, then comes back as soon as you swipe the other way.

**Why:** Darsh asked for it on 22 December 2026 ("when swiped to go up, that show up").

**Affects:** spec 17.10.

---

## D-84: How some v1.7 details were built
**Date:** 22 December 2026 · **Status:** Active

**Decision:** Small choices made while building v1.7, inside the approved specs:
- **Home card sheets (17.1):** each card's main number is: Accounts, the total of the accounts shown; Coming up, the next bill's amount; Budgets, "₹x of ₹y" for the month (the all-spending budget when there is one, otherwise the budgets added up); People, what you're owed; Goals, what's saved. Empty cards keep a one-line button instead of a sheet.
- **Rolling numbers (17.2)** take half a second and are on Safe to spend, Spent and earned, the Accounts total, the Entries "Available" tile and the account page balance.
- **Arrows (17.3):** Safe to spend below zero already said "Over this month by" and "Over by", so it's unchanged. A balance below zero in the Accounts sheet reads "₹1,200 owed".
- **Kinder wording (17.4):** only the budget alerts and the AI review's "Where to cut back" heading changed; the rest already said what happened. The AI's instructions now say never to scold.
- **Loading (17.5):** Entries, Reports, Plan and the other lists already had grey rows (spec 9.6); Home's cards now do too.
- **Reports tabs (17.7):** the Spent and Income card stays above the tabs, since it belongs to the period, not to one tab.
- **Empty pages (17.8):** Recurring and Tags have a line only, because entries are made recurring from an entry and tags are typed at the top of their page.
- **Back from a page opened on a tab (17.1, spec 12.5):** goes back to that tab. Before, an account page with nothing under it went back to the Accounts list, even when it was opened from Home. Only a page opened from a notification, the widget or quick add still goes to its natural parent.
- **Streak (17.9):** entries in Trash still count for the day they were saved. The line can be turned off on the Latest card in the Home editor ("Days in a row").

**Why:** keep each feature light and in line with the rest of the app.

**Affects:** specs 17.1 to 17.10.

---

## D-83: v1.7 specs approved
**Date:** 22 December 2026 · **Status:** Active

**Decision:** Darsh approved specs 17.1 to 17.11 as written ("Ok", 22 December 2026).

**Why:** approval before building (How we work, step 1).

**Affects:** `specs/v1.7/`.

---

## D-82: Statement upload on hold; next release is v1.7 Calmer screens
**Date:** 22 December 2026 · **Status:** Active

**Decision:** Darsh put v1.6 (uploading a bank statement) on hold ("keep the v1.6 on hold", 22 December 2026). None of it was merged, so the app stays as v1.5. The statement work is kept, unmerged, on its own branches (draft pull requests 159, 160, 161 and 164) to pick up later as v1.6. The next release starts from v1.5:
- **v1.6 Statement upload:** on hold.
- **v1.7 Calmer screens:** the ideas planned for v1.6 in D-75 (U1, U3, U4, U5, U7, U8, U9, U10, N6), plus a see-through top on Entries (Darsh, 17 December 2026).
- **v1.8 Plan the year** and **v1.9 Partner mode**, as planned in D-75.

The fix for the empty Latest card on a fresh install (issue 162) ships on its own as v1.5.1.

**Why:** Darsh wants to come back to statement upload later and carry on with the rest of the plan now.

**Affects:** PLAN.md (release overview, v1.7, Backlog), `specs/v1.7/`. Replaces the release numbers in D-75 from v1.6 on.

---

## D-77: How some v1.5 details were built
**Date:** 14 December 2026 · **Status:** Active

**Decision:** Small choices made while building v1.5, inside the approved specs:
- **One-line add** sits in the quick add card as a "Type it" box above the amount. Each change to the line starts again from the card as it was before the first letter, so deleting a word undoes what it filled in. Names of up to three words are matched ("credit card").
- **The template shortcut** adds the entry and opens Entries, where it glows. A template that can't be added as it is (an archived account or category) opens Add entry filled from it instead.
- **The Quick Settings tile** is explained under Settings > Home screen. The "Add the tile for me" button shows only on Android 13 and later.
- **Saved twice?** The line can be tapped to open the earlier entry only from the main Add entry page and only when there's one match. In the quick add card it's a plain line, because the card can open over other apps.
- **Swipe an entry** has no "Move to Trash?" question. The 5-second Undo row replaces it, and leaving the page before then moves the entry to Trash at once. Rows that can't be added again (refunds, loans, balance fixes) only swipe left.

**Why:** keep each feature light and in line with the rest of the app.

**Affects:** specs 15.2 to 15.6.

---

## D-76: v1.5 specs approved
**Date:** 14 December 2026 · **Status:** Active

**Decision:** Darsh approved specs 15.2 to 15.7 as written ("Okay works", 14 December 2026). One-line add (15.2) matches only the words you type against your own category, subcategory and account names, and never guesses from past entries.

**Why:** approval before building (How we work, step 1).

**Affects:** `specs/v1.5/`.

---

## D-75: Releases v1.5 to v1.8
**Date:** 14 December 2026 · **Status:** Active

**Decision:** Darsh picked every idea in the "v1.5 ideas" research doc (features N1 to N12, nicer-to-use U1 to U10) and OK'd this split:
- **v1.5 Faster to add:** 15.1 Safe to spend for chosen accounts (D-73), N3 type one line to add, N4 more icon shortcuts, N5 Quick Settings tile, N9 saved twice, U2 swipe an entry. U6 (fewer taps on Add entry) is already in the app, so it gets no spec. N4 only adds Transfer and a template, since Add expense, Add income and Search are already there (spec 9.1).
- **v1.6 Calmer screens:** U1 sheets for every Home card, U3 numbers that count up, U4 arrows with colours, U5 kinder wording, U7 steady loading, U8 wallpaper colours, U9 Reports in tabs, U10 empty pages, N6 logging streak.
- **v1.7 Plan the year:** N1 month starts on payday, N2 yearly costs saved monthly, N8 one overall budget, N10 bank charges, N11 GST, N7 year in review.
- **v1.8 Partner mode:** N12. It needs a second sign-in and shared data in the cloud.

Uploading a bank statement in Settings, to tick rows to add as entries, was asked by Darsh and then left for **Later** (14 December 2026).

**Why:** too many ideas for one release. Each release stays small and is a safe point to go back to. The adding-speed ideas come first because they help every day.

**Affects:** PLAN.md (release overview, v1.5, Backlog, Later), README (Later).

---

## D-74: "Available" on the Entries tile
**Date:** 13 December 2026 · **Status:** Active

**Decision:** Darsh on test build 541: "Safe to spend" was cut off to "Safe to spe..." in the Entries tile, a third of the row wide. The tile now says **Available** (or "Over by"), and when only some accounts count (spec 15.1), their names go on a small line under the amount instead of in the label. Home keeps "Safe to spend", where there is room.

**Why:** a cut-off label is hard to read; one short word fits on every phone and font size.

**Affects:** spec 10.4 item 1 (the Entries tile), spec 15.1.

---

## D-73: Safe to spend for the accounts you choose
**Date:** 13 December 2026 · **Status:** Active

**Decision:** Spec 15.1 approved by Darsh ("Ok", 13 December 2026), adding to D-72. In the Safe to spend sheet you tick **All accounts** (the default, as before) or only the accounts you want. With some ticked, the figure on Home and the Entries tile is the sum of only those accounts' own amounts, and the label names them ("Safe to spend · HDFC, Cash"). The choice is the same on both pages and kept on this phone only. Card dues, goal plans and bills not tied to one account count only in All accounts. No database change.

**Why:** Darsh keeps some money aside in accounts he doesn't spend from, and wants Safe to spend to show only the accounts he spends from.

**Affects:** spec 6.3, spec 15.1, README section 8, DATABASE.md (phone-only setting).

---

## D-72: Safe to spend in a bottom sheet
**Date:** 13 December 2026 · **Status:** Active

**Decision:** Replaces D-70 and D-71, after Darsh found the lists on Home and Entries cluttered (test build 529). Home and Entries go back to one clean Safe to spend figure, with no switch and no lists on the page. Tapping the Home card or the Entries tile (this month) opens the same **bottom sheet** that slides up from the bottom of the screen. At its top, two choices: **By account** (shown first: one row per cash, bank and UPI account with its own amount on the right, not added up, and a small line for what isn't tied to one account) and **How it's worked out** (the old sum with the total). A long list of accounts scrolls inside the sheet. Swipe it down or tap outside to close. Nothing is saved, so the "remember Each account" setting from D-71 is gone.

**Why:** the main pages stay calm and show one number; the detail is one tap away and goes away again. This is the Material 3 bottom sheet pattern, and open-source money apps keep summary cards simple and put the detail behind a tap in the same way.

**Affects:** spec 6.3, spec 10.4 item 1 (the Entries tile), README section 8.

---

## D-71: Safe to spend by account on Home and Entries
**Date:** 13 December 2026 · **Status:** *Replaced by D-72*

**Decision:** Adds to D-70, asked by Darsh on test build 528. The Safe to spend card on Home has **Total** and **Each account** at its top. Each account replaces the big number with one line per cash, bank and UPI account (its balance less the bills due from it this month), and the lines are **not added up**. What isn't tied to one account (card dues, goal plans, bills paid by card or with no account) is named on a small line of its own. On Entries, tapping the Safe to spend tile switches the same way and lists each account under the totals. The choice is remembered on this phone and is the same on Home, Entries and the "how it's worked out" sum.

**Why:** Darsh wants to see what each account can spend, not one total.

**Affects:** spec 6.3, spec 10.4 item 1 (the Entries tile), README section 8.

---

## D-70: Safe to spend for each account
**Date:** 13 December 2026 · **Status:** *Replaced by D-72*

**Decision:** Tapping Safe to spend opens its sum with two choices at the top: **Total** (as before) and **Each account**. Each account shows one line per cash, bank and UPI account that counts in net worth: its balance less the bills still to come from it this month. One more line, "Cards, goals and other bills", holds what no single account carries (owed on cards, goal plans, and bills with no account or paid by card), so the lines still add up to the total. Asked by Darsh on test build 527.

**Why:** he wants to see what each account can spend, not only the total.

**Affects:** spec 6.3 (the breakdown), README section 8.

---

## D-69: How some v1.4 details were built
**Date:** 12 December 2026 · **Status:** Active

**Decision:** Small choices made while building v1.4, inside the approved specs:
- **Pace and carry** show on Plan, the budget's page, the category page and the Home Budgets card. On Home the pace line hides when the card hides amounts. Editing a budget shows its own amount, not the amount with the carry.
- **Carry-over switch** is saved on the budget's row for the month you change it, like a new amount, so turning it off leaves past months alone. Changing only the amount keeps the switch as it was.
- **Paid** shows only on the soonest date of each bill (paying always settles the next one due), and on Home as well as Plan. Paying early is dated today; an overdue bill keeps its due date. A SIP is recorded straight away (no form), glows in Entries and vibrates once. A "Remind me" recurring entry opens its form and, once saved, the rule moves past that date so no reminder comes for it.
- **Paid by mistake:** moving the entry to Trash takes the money back, but the subscription or SIP stays moved on. A subscription's next renewal can be set back on its page; a SIP can't yet.
- **Chase reminders** use a new notification channel "People", so they can be muted on their own. A date picked in the past counts as today. A reminder that has shown stays saved, but the person's page offers the chips again.
- **Share summary** sits under an event's totals and opens its own page with the message, Open WhatsApp (WhatsApp's share list, or the phone's share sheet without WhatsApp) and Copy. Bills are listed oldest first.

**Why:** each follows the spec's intent with the least new screen, and keeps the money rules where they already are.

**Affects:** specs 14.1 to 14.5.

---

## D-68: What v1.4 builds
**Date:** 12 December 2026 · **Status:** Active

**Decision:** Darsh approved the v1.4 specs in `specs/v1.4/`: 14.1 budget pace, 14.2 budget carry-over (a new column `budgets.carry_over`, phone database version 5, cloud migration 0004; the carry builds up over months and never takes a month below ₹0), 14.3 a Paid button on Coming up, 14.4 remind me to chase someone (synced setting `chase_reminders`, reminder kind `PERSON_CHASE`), 14.5 share a whole event on WhatsApp, and 14.6 docs and release.

**Why:** part 3 of the release plan (D-59).

**Affects:** specs/v1.4, DATABASE.md, the cloud schema, PLAN.md.

---

## D-67: Account page buttons two to a row
**Date:** 12 December 2026 · **Status:** Active

**Decision:** On an account's page, Add entry and Transfer share the first row and Fix balance gets its own row below. Asked by Darsh on test build 495: with three buttons in one row, "Transfer" broke onto two lines.

**Why:** every button label should fit on one line, even with large text.

**Affects:** spec 13.1.

---

## D-66: How some v1.3 details were built
**Date:** 12 December 2026 · **Status:** Active

**Decision:** Small choices made while building v1.3, inside the approved specs:
- **Credit cards** keep their card page (bill, due date); the account page's parts (balance line, months, entries, Fix balance) sit under it. Tapping a card on Home or Accounts opens the card page.
- **Reports** keeps its own category drill-down; an "Its page" button opens the new category page. On Home, each Where it went row opens its category page and "See all" opens the list; the card itself is no longer a button.
- **Set a budget** on a category page opens Plan with a new budget for that category.
- **Changing an expense's category** for many entries also moves its refunds to the new category, as saving one entry does.
- **Weekly recap:** the comparison with last week starts once your first entry is on or before last week's Monday. No-spend days count only finished days, so Sunday itself is never counted. A tap opens Reports on this week.
- **Catch up missed days** sits at the top of Home. Its switch is "Missed days" on the Spent and earned card in the Home editor. A day counts by the date on its entries. "Nothing to add" on a daily reminder marks that day as checked.
- **Choosing many:** after a change, the entries stay chosen and the "Changed 5..." line stays on the bar, so you can make another change; Close or Back ends it. Move to Trash ends it.

**Why:** each keeps what already worked and avoids a second way of doing the same thing.

**Affects:** specs 13.1, 13.3, 13.6, 13.7, 13.8.

---

## D-65: What v1.3 builds
**Date:** 12 December 2026 · **Status:** Active

**Decision:** Darsh approved the v1.3 specs in `specs/v1.3/`: 13.1 a page for each account, 13.2 fix a wrong balance (a new `ADJUSTMENT` entry type with `direction` IN or OUT, no migration), 13.3 one page per category, 13.4 compared with last month so far, 13.5 a category running ahead of its usual, 13.6 a weekly recap on Sunday evening, 13.7 catch up missed days, 13.8 change many entries at once, and 13.9 docs and release.

**Why:** part 2 of the release plan (D-59).

**Affects:** specs/v1.3, DATABASE.md (the new type), PLAN.md.

---

## D-64: The + buttons vibrate
**Date:** 12 December 2026 · **Status:** Active

**Decision:** The round + buttons (Add entry on Home and Entries, Add person on People) give a small tap vibration, following the Vibrations switch. Asked by Darsh on test build 456.

**Why:** every main button should feel the same (spec 12.1).

**Affects:** spec 12.1.

---

## D-63: A tidier Templates page and template picker
**Date:** 12 December 2026 · **Status:** Active

**Decision:** Asked by Darsh after trying the v1.2 test build:
- The Templates page has roomier rows. Each shows an icon, the name, the amount (or "Amount typed each time"), how often it was used, and "On widget" when it is a widget button.
- The top of the Templates page has an "Add to widget" row that opens Settings › Widget › Buttons.
- On Add entry, the row of template chips is replaced by one "Use a template" button at the top, with the number of templates and an arrow. It opens a list: tap a name to fill the form, or tap the + beside it to add it straight away. The + replaces press and hold on a chip.

**Why:** a row of chips gets crowded as templates grow, and the Templates page felt cramped.

**Affects:** specs 2.8 and 12.4.

---

## D-62: Changes from Darsh's check of the v1.2 test build
**Date:** 12 December 2026 · **Status:** Active

**Decision:** After trying test build 453, Darsh asked for three changes:
- Changing tab gives a small tick vibration (spec 12.1). It follows the Vibrations switch.
- The "Your money" buttons on Plan sit three to a row, so all six are in view. Templates was the sixth and sat off the right edge, so it looked missing (spec 12.6).
- The press-and-hold menu on an entry has rounder corners, and its Move to Trash row is a soft red (spec 12.7).

**Why:** Darsh's feedback on the phone.

**Affects:** specs 12.1, 12.6 and 12.7.

---

## D-61: How some v1.2 details were built
**Date:** 12 December 2026 · **Status:** Active (waiting for Darsh's check on the v1.2 test APK)

**Decision:** Small choices made while building v1.2, within the approved specs:
- The + − = keys for sums sit just under the amount box instead of on top of the keyboard, so they work the same on every screen (spec 12.8).
- Save and add another shows on a plain new entry, Add again and a widget template that needed details; not on refunds, card bills, subscription payments, event bills or edits (spec 12.8).
- On Entries the list scrolls to a saved entry before it glows; other lists only glow (spec 12.10).
- Adding money to a goal has no vibration (spec 12.1).
- Default account, Categories and Tags stay in Settings under "Entries" (spec 12.6).

**Why:** simpler and steadier to build; each can change if Darsh prefers otherwise on the test APK.

**Affects:** specs 12.1, 12.6, 12.8 and 12.10.

---

## D-60: What v1.2 builds
**Date:** 12 December 2026 · **Status:** Active

**Decision:** Darsh approved the v1.2 specs 12.1 to 12.11 as written (PR 121): vibrations with a switch in Settings > Look (on by default), no-spend days on the Reports calendar, a livelier daily reminder (today's spent and received, last entry time, amounts hidden on the lock screen), templates on the widget (made from scratch too, up to 4 on the large widget and 2 on the medium, a repeat tap within 3 seconds ignored), Back that follows the trail of pages, money shortcuts on Plan in place of Settings and search on every tab, Add again with a press-and-hold menu, sums in the amount box with Save and add another, swiping between months on Entries, a glow on the saved entry, and the docs and release. No database change; two new phone-only settings, `haptics` and `widget_templates`.

**Why:** part 1 of the release plan in D-59.

**Affects:** specs/v1.2/, the features named above, DATABASE.md settings list.

---

## D-59: Release plan for v1.2, v1.3 and v1.4
**Date:** 12 December 2026 · **Status:** Active

**Decision:** The ease-of-use ideas Darsh picked are built over three releases. **v1.2 Quicker every day:** small vibrations and no-spend days (Darsh: a must for the next version), a livelier daily reminder and templates on the widget (his own ideas), Back goes to where you were, money shortcuts on Plan and search on every tab, Add again with a press-and-hold menu, sums in the amount box, Save and add another, swiping between months, and a glow on the saved entry. **v1.3 Know where you stand:** account pages, fixing a wrong balance, category pages, compared with last month, spending running ahead, a weekly recap, catching up missed days, changing many entries at once. **v1.4 Plan and people:** budget pace, budget carry-over (a database change), Paid from Coming up, chase reminders, sharing a whole event. Not picked: hiding amounts in the app, importing a bank statement.

**Why:** Darsh asked for a walk through the whole app plus web and Reddit research, then picked everything except two ideas, and asked for a plan of which release gets what. v1.2 holds what he'll notice every day and changes no data, v1.3 adds new pages, and v1.4 holds the one database change.

**Affects:** PLAN.md (v1.2 to v1.4 sections, Backlog), specs/v1.2/.

---

## D-58: Savings rings added as a third app icon
**Date:** 11 December 2026 · **Status:** Active

**Decision:** A third app icon, "Savings rings", is added as a choice in Settings > Look > App icon: three soft pastel rings (lavender, mint, peach) filling up like progress bars, on a pale lavender background. The trend line stays the default and the glow ring stays a choice. Like the others it is an activity alias with PNG art per density, a one-colour vector for themed icons and a TEST label in test builds. Each icon now carries its own background colours for the Settings preview.

**Why:** Darsh asked for more icon ideas beyond glowing ones (round 2 of 12 designs, drawn after looking at current finance app icons) and picked J, Savings rings. He first asked for it as the default, then chose to keep the trend line as the default.

**Affects:** the app's manifest (new alias), res launcher files in main and debug, LauncherIcon and the Settings Look card.

---

## D-57: Public home page and privacy policy for Google sign-in
**Date:** 11 December 2026 · **Status:** Active

**Decision:** The app gets three public web pages (home, privacy policy, terms) in a separate public repository, `darsh9510/darsh9510.github.io`, published by GitHub Pages at `https://darsh9510.github.io/`. They are kept outside the app repository so it can be made private later without breaking them (free GitHub Pages needs a public repository). Their links go on the Google Auth Platform Branding page so the sign-in app can be published from Testing to In production. No logo is uploaded, and the only Google scopes stay email and profile, so Google does not ask for verification. Contact and data deletion requests go through that repository's GitHub Issues, so no email address is published.

**Why:** Darsh wants anyone to be able to sign in with Google without being added as a test user. Google needs a home page and privacy policy before it allows publishing.

**Affects:** the `darsh9510.github.io` repository, Google Auth Platform settings.

---

## D-56: Home is customized in a live editor on Home itself
**Date:** 11 December 2026 · **Status:** Active

**Decision:** Replaces the Customize Home list page of the first 11.2 build. Holding a card on Home (or tapping Customize Home) opens an editor on Home: every card as it really looks, held and dragged to move, a Shown/Hidden switch, and chips under each card's name that choose its fields (for example Per day, Cash and cards tiles, Bars, Amounts, which accounts). Changes show on the real card at once and are saved at once. The layout stays one synced `settings` row; fields saved before they existed default to on.

**Why:** Darsh tried the list page on the test APK and asked for holding the card itself and moving it, with fields picked on each card "like a live editor".

**Affects:** spec 11.2, `HomeContent`, `HomeLayout`, Settings > Home screen.

---

## D-55: What v1.1 builds
**Date:** 11 December 2026 · **Status:** Active

**Decision:** Darsh approved the v1.1 specs (`specs/v1.1`):
- **11.1** Budget alert points you type in yourself: any whole percent from 1 to 500, up to 10 per budget, next to the five ready chips. 80% and 100% stay the default. No database change.
- **11.2** Home your way: show or hide each card, drag them into your own order, and set options per card (period, how many rows, which accounts and so on). Three new cards, hidden at first: Budgets, People and Goals. Saved as one `settings` row (`home.layout`, synced). No database change.
- **11.3** The docs update deferred from v1.0 (spec 10.5), then the v1.1 release.
Financial-year tax stays in the Backlog; SMS reading was dropped (D-54).

**Why:** Darsh picked these from the Backlog after v1.0.

**Affects:** `specs/v1.1`, `PLAN.md`.

---

## D-54: Bank SMS reading is dropped
**Date:** 11 December 2026 · **Status:** Active

**Decision:** Automatic reading of bank SMS (README "Later", planned as spec 11.3) is not built. A test APK that only added the `RECEIVE_SMS` and `READ_SMS` permissions (PR 114, closed) was blocked from installing on Darsh's phone by Play Protect, which in India blocks sideloaded apps that ask for SMS permissions. Sharing messages to the app by hand was offered instead, and Darsh declined it: he wants it automatic or not at all. SMS reading moves to Out of scope.

**Why:** Every install and update would need Play Protect turned off, and the manual version doesn't save enough effort.

**Affects:** `README.md` (Later and Out of scope), `PLAN.md`, `specs/v1.1`.

---

## D-53: Tapping Spent or Income on Entries filters the list
**Date:** 11 December 2026 · **Status:** Active

**Decision:** Darsh added spec 10.4 item 5 to v1.0. On the Entries tab, tapping **Spent** shows only the entries that make up Spent (expenses, and refunds that lower them), and tapping **Income** shows only those that make up Income (income and standalone cashback). The tile shows as selected; tapping it again, or the "Show all" button, brings the whole list back. The third tile (Safe to spend, Over by, Left over) is not a filter. Two ideas went to the Backlog instead of v1.0: alert points typed in by you (any percent, not only the five ready choices), and Home sections you can hide and reorder.

**Why:** Darsh asked for the filter in this release and for the two ideas to be listed as later improvements.

**Affects:** `EntryList.filtered`, `TransactionsScreen`, spec 10.4, `PLAN.md` Backlog.

---

## D-52: Alert points are a text column on each budget row
**Date:** 11 December 2026 · **Status:** Active

**Decision:** Spec 10.6 stores a budget's alert points in a new column `budgets.alert_points`, as percents in text (`"80,100"`, `"50,75,90"`, or empty for no alerts). The choices are 50, 75, 80, 90 and 100%. Every row of a budget carries the same points, so a changed limit or a moved budget keeps them. Points turned on after they were already passed this month are marked as sent without a notification. This is database version 4 (an additive migration with a test), and the cloud gets the same column through `supabase/migrations/0003_budget_alert_points.sql`, which Darsh runs once in Supabase's SQL Editor.

**Why:** One small text column is the least change that does the job: `budget_alerts.level` already holds any number, and backup and sync copy columns as they find them.

**Affects:** `BudgetEntity`, `Migrations.MIGRATION_3_4`, `Budgets.alertsToSend`, `BudgetRepository`, the budget screen, `DATABASE.md`, `CLOUD-SETUP.md`.

---

## D-51: What v1.0 builds
**Date:** 11 December 2026 · **Status:** Active

**Decision:** Darsh approved the v1.0 specs (`specs/v1.0`):
- **10.1** An entry dated before its account's opening date shows a line under the date (no pop-up), with "Use <opening date>" or "Count it from <entry date>", which moves the opening date back. The account screen lists such entries.
- **10.2** An automatic test proves every total (Home, Entries, Reports, widget, budgets, accounts, net worth, People, safe to spend, card billed and unbilled, AI summary) agrees to the paisa.
- **10.3** An automatic test round-trips every table through a backup file and through the cloud. Settings > Your data gets "Your data at a glance" counts for checking a restore by eye.
- **10.4** Fixes from daily use. First items from Darsh: Safe to spend on the Entries tab ("Left over" for past months), a read-only entry summary page with Edit before the form, a self-explaining Reports pie chart (labels on slices, Other under 5%, tap a slice), and "Where it went" on Home opening a page with every category.
- **10.5** Docs brought up to date, earlier Done-when lists re-checked, version 1.0, Darsh signs off and creates the release.
- **10.6** Each budget picks its own alert points (50, 75, 80, 90, 100%, any mix, or none; 80 and 100 by default). New column `budgets.alert_points`, database version 4, cloud migration 0003.

**Why:** v1.0 is about trusting the numbers every day, so the checks come first and only small, asked-for changes are added.

**Affects:** `specs/v1.0`, `PLAN.md` v1.0 section.

---

## D-50: A budget's category can be changed
**Date:** 11 December 2026 · **Status:** Active

**Decision:** When you open a budget, the Category row opens the same list as for a new budget. Picking another category moves the budget: the new category gets the limit from this month, and the old budget is removed (as "Remove this budget" does). Categories that already have a budget are not offered.

**Why:** Darsh tapped the Category row on a budget and nothing happened. Moving it is what he expected, and keeps one budget per category.

**Affects:** `BudgetRepository.move`, `PlanViewModel`, the budget screen.

---

## D-49: Finishing touches are shared pieces, and taps are checked on every screen picture
**Date:** 11 December 2026 · **Status:** Active

**Decision:** Spec 9.6 is built from a few shared pieces in `core/designsystem`: `EmptyState` (icon, one line, the button to add the first one) and `LoadingRows` (grey pulsing rows while a list loads). Screens slide in from the right as you go deeper and slide back out when you go back (250 ms); tabs fade (180 ms); list rows fade in and fold away. TalkBack reads amounts as words ("250 rupees 50 paise"). Instead of adding Google's accessibility library, the screen picture tests check every tappable thing themselves: it must have a name TalkBack can read and be at least 48 dp each way, or the build fails.

**Why:** One piece per job keeps every screen the same. Our own check is a few lines, needs no new library, and runs on every screen in light, dark and the largest font.

**Affects:** `Look.kt`, `Components.kt` (`AmountText`), `Money.spoken`, AppShell, the list screens, `ScreenPictures`.

---

## D-48: How "Use test data" keeps your own data safe
**Date:** 11 December 2026 · **Status:** Active

**Decision:** Developer > **Use test data** (spec 9.5) makes a second database file, `expense-tracker-testdata.db`, fills it once with ten years of made-up data, and restarts the app on it. The choice is kept outside the database, and the app only honours it in a test build, so the daily app (which shares the phone's storage) always opens your own data. While it is on, the app has no cloud settings at all, so sync and the AI cannot run, Backup and Restore are greyed out, and a "Test data" label shows under the title. Turning it off restarts the app on your own database, which was never opened.

**Why:** Spec 9.5 asks for test data on the phone without any risk to real data. Both builds share one app id, so the safety has to come from the app checking which build it is.

**Affects:** `TestData`, `TenYears`, `DatabaseModule`, `CloudModule`, BackupScreen, AppShell, Settings > Developer.

---

## D-47: History of an entry deleted for good is marked, then removed 90 days later
**Date:** 11 December 2026 · **Status:** Active

**Decision:** When an entry is deleted for good (by hand or by the clean up, spec 9.4), its edit history is marked deleted with that day's date. The daily clean up removes marked history 90 days after that date, and tells the cloud to remove it too. History of entries deleted for good before this change starts its 90 days on the first clean up. A refund in Trash whose expense is also in Trash goes on the expense's date, together with it.

**Why:** Spec 9.4 needs to know when an entry was deleted for good. The record kept for sync is removed after each sync, so the date has to live on the history itself. The mark syncs, so every phone counts from the same day.

**Affects:** `HistoryDao`, `EntryRepository.deleteForever`, `CleanUpRepository`, `CleanUpJob`.

---

## D-46: A bigger widget with each account, and a see-through background
**Date:** 11 December 2026 · **Status:** Active

**Decision:**
- The widget comes in three sizes. Small (2 x 1): spent today and +. Medium (4 x 2): spent today large at the top with + beside it, then this month and safe to spend side by side. Large (4 x 3): the same, then a line and each account's balance in the Accounts screen's order, scrolling if there are many. A medium widget stretched tall enough shows the accounts too.
- A card shows "Owed ₹4,200" in red, like the Accounts screen. Hide amounts hides these too.
- Settings > Widget > Background: Solid, See-through (about half see-through) or Clear (no background, light text for the wallpaper).

**Why:** Darsh asked on 11 December 2026 for each account's amount on the widget, a better placement of the numbers, and a transparent widget.

**Affects:** `MoneyWidget`, `WidgetNumbers`, `WidgetData`, Settings > Widget, `widget_large_info.xml`.

---

## D-45: Events can be deleted, with or without their entries
**Date:** 11 December 2026 · **Status:** Active

**Decision:** Edit event has **Delete event**. It asks "Delete Goa trip?" and, when the event has entries (bills, loans, settle ups), offers a tick box **Also delete its N entries**, off at the start.
- Not ticked: the event goes and its entries stay, still counting in balances, just no longer marked with the event.
- Ticked: the entries go to Trash too, the same as deleting each one, so they can be brought back from Trash (without the event).

The event itself is marked deleted like every other row, so the deletion syncs.

**Why:** Darsh asked on 11 December 2026 for a way to delete an event, and for the question to offer deleting its entries too. Archive (spec 3.5) stays for events you want to keep but hide.

**Affects:** `EventDao`, `EventRepository.delete`, the `EntryTrash` link from feature:splits to feature:transactions, `EventEditScreen`.

---

## D-44: No pop-up bars anywhere in the app
**Date:** 11 December 2026 · **Status:** Active

**Decision:** The app shows no pop-up bars or short pop-up messages. Saving, editing or deleting an entry just closes the entry screen, so the "Saved / Undo" bar from spec 2.10 is gone. A deleted entry can still be brought back from Trash, and the edit history still shows old values. Quick add closes its card without the "Added ₹250 to Food" message. Deleting an AI chat or review now asks "Delete?" first, because those have no Trash. This replaces the Undo bar in specs 2.10, 8.4 and 8.5 and the saved message in spec 9.1.

**Why:** Darsh said on 11 December 2026 that these pop-ups make the app look worse and asked for all of them to be removed.

**Affects:** AppShell, QuickAddActivity, AiChatScreen, AiReviewScreen, README requirement "undo".

---

## D-43: Pick several people for a split at once
**Date:** 11 December 2026 · **Status:** Active

**Decision:** On a split, **Add person** opens a list with a tick box beside each person. You tick everyone who shared the bill, then press **Add 3 people** (the button counts them). Typing a name that isn't in the list offers **Add "name" as a new person**, which makes them and ticks them. Picking who paid the bill, and the person on Settle up, still take one person, because only one person can be picked there.

**Why:** Darsh asked for it on 11 December 2026: adding people one at a time was slow for group bills.

**Affects:** `PeoplePickerDialog` and `SplitForm.withPeople` in feature:splits.

---

## D-42: New categories and subcategories from inside an entry
**Date:** 11 December 2026 · **Status:** Active

**Decision:** Add entry and quick add can make a new category without leaving the entry. The category sheet ends with **New category**, which starts with any name typed in its search. You pick a name, icon and colour. On Add entry, the chosen category's subcategory chips end with **+ Subcategory**, which asks only for a name and takes the parent's icon and colour. This works for expense and income categories. The new one is picked straight away. The name rules are the same as on the Categories screen.

**Why:** Darsh asked for it on 11 December 2026, before testing quick add.

**Affects:** `CategoryRepository.create`, `CategorySheet`, `NewCategoryDialog`, EntryScreen, QuickAddScreen, and both view models.
## D-41: How a daily reminder decides to stay quiet
**Date:** 10 December 2026 · **Status:** Active

**Decision:**
- Spec 9.3's rule ("nothing added since the previous reminder's time") and its example (lunch logged at 2 PM still lets the 6:30 PM reminder come) disagree. We follow the example. An entry added in the hour after a reminder counts as the answer to that reminder, so it doesn't keep the next one quiet. An entry added later than that does.
- "Nothing to add" tapped after a reminder counts from the moment it was tapped. The first reminder of the day counts from midnight.
- Each reminder's "came round today" mark is kept as a device setting (`daily_reminder_N_last_day`), not in the `reminders` table. This needs no new rows and no sync.
- Reminders are booked with WorkManager, so they arrive within about 10 minutes of their time and need no "alarms" permission.

**Why:** this matches Darsh's example, and an hour is enough time to log what the reminder asked about.

**Affects:** `DailyReminders` (core/common), `DailyReminderEngine`, `DailyReminderWorker`, `NothingToAddReceiver` (app/reminders), `TransactionDao.lastAddedByHandAt`, Settings > Reminders.

---

## D-40: The widget is built with Jetpack Glance, redrawn by the app
**Date:** 10 December 2026 · **Status:** Active

**Decision:**
- The home screen widget (spec 9.2) uses Jetpack Glance 1.2.0, Google's library for widgets. It comes in two sizes that show up separately in the phone's widget list.
- The widget is redrawn by the app, not on a timer. While the app's process runs, a watcher redraws it 1.5 seconds after entries, refunds, accounts or the Hide amounts setting change. A daily job redraws it one minute after midnight, and the phone redraws it after a restart.
- The watcher starts 8 seconds after the app opens (D-38), so it never slows down Home.

**Why:** spec 9.2 says the widget should update within a few seconds of any change. The phone's own widget timer runs at most every 30 minutes.

**Affects:** `app/widget` (MoneyWidget, WidgetData, WidgetNumbers, WidgetRefresher, WidgetMidnight), AndroidManifest, `ExpenseTrackerApp`, Settings > Widget, setting `widget_hide_amounts`.

---

## D-39: Quick add is its own see-through screen
**Date:** 10 December 2026 · **Status:** Active

**Decision:**
- Quick add (spec 9.1) is a separate screen with a see-through background, so its card sits over the home screen and the full app does not open behind it. Only one can be open, and it never shows in recent apps.
- The long-press shortcuts (Add expense, Add income, Search) are fixed shortcuts on both app icons (D-36). The widget (9.2) and the daily reminder (9.3) will open the same screen.
- It saves through the same code as the entry screen, then asks for the budget alert check and a sync, the same as a save inside the app. "Added ₹250 to Food" shows as a short pop-up message at the bottom of the screen, because the card has closed by then.
- "More details" opens the app on the full entry screen, filled in with what was typed.

**Why:** spec 9.1 asks for a card over whatever you are doing, with no app start in between.

**Affects:** `QuickAddActivity` (app), `QuickAddScreen`, `QuickAddViewModel` and `QuickAdd` (feature/transactions), `res/xml/shortcuts.xml`, AndroidManifest, `MainActivity.openEntry`.

---

## D-38: A fast app start: a direct database key, and start-up jobs wait (issue 76)
**Date:** 10 December 2026 · **Status:** Active

**Decision:**
- The encrypted database is unlocked with its 32-byte random key used directly (SQLCipher's `x'…'` form), not as a password stretched with 256,000 rounds of hashing. The first start after this update copies the database to the direct key once. The old file is kept until the copy has the same tables, row counts and version, and is put back if anything fails, so the app then works as before and tries again next start. A file that won't open is never deleted. Backups are unchanged.
- The work that runs each time the app opens (recurring entries, reminders and the daily jobs, cloud sync, net worth history) now starts 8 seconds after the app opens instead of at once.
- A new CI job runs the database move on a real Android emulator with the real SQLCipher, and prints how long one connection takes to unlock with each kind of key.
- Test builds show "Start-up timings" at the bottom of Settings.

**Why:** Darsh still sees about 2 seconds before his data appears. Stretching protects passwords people type; this key is already random and kept in the phone's secure hardware, so the stretching only added delay, once for every database connection, and the app opens several at start. At the same time five background jobs used the database while Home was loading. An earlier try (PR 77, never merged) could only be tested on Darsh's phone; this one is checked on an emulator first.

**Affects:** `core/database` (`DatabaseKeyUpgrade`, `SqlCipherFiles`, `DatabaseModule`, new on-device test), `StartupWork` and `StartupTimes` in `core/common`, the recurring, reminder and sync schedulers, `ReportsViewModel`, Settings, `.github/workflows/build.yml`.

---

## D-37: Round 6 fixes: People filters, Events card, budget screen like Add entry
**Date:** 10 December 2026 · **Status:** Active

**Decision:**
- People: the Events link is a full-width card called "Events". Tapping "Owed to you" or "You owe" shows only those people, and tapping again shows everyone.
- Search's hint is just "Search entries" on one line.
- When Save can't work (for example a split with nobody picked), the reason shows in a pop-up instead of a small red line. The red "Pick at least one person" line under the split is gone.
- Adding or changing a budget is a full screen like Add entry. It has the big amount, a Category row with four quick chips and a sheet of all categories, and Save in the top bar. Content sits at the top, so it no longer jumps with the keyboard.
- PickRow, ChoiceGridSheet and GridChoice move to core/designsystem so both screens share them.

**Why:** Darsh's feedback on the pr-93 build.

**Affects:** PeopleScreen, People.Filter, SearchScreen, EntryScreen, SplitEditor, the budget screen in PlanScreen, Budgets.quickChoices, and the new Pickers.kt.

---

## D-36: App icon is a glowing trend line, with a glow ring as the other choice
**Date:** 10 December 2026 · **Status:** Active

**Decision:** The app icon is the "trend line": a smooth line fading from blue into a glowing white dot, on near-black. Settings > Look > App icon can switch to the "glow ring", a mint-to-blue ring with a glow. Each icon is an activity alias in the manifest, and exactly one is turned on. The art is rendered to PNG pictures for each density (the glow can't be a vector), and each icon has a one-colour vector for themed icons. Test builds add a TEST label.

**Why:** Darsh wanted an icon that gives off a nice feel through glow and a gradual change of colour, rather than a symbol with a meaning. He rejected round 1's flat symbols and picked C4 (default) and C6 from round 2. This replaces spec 9.7's "white Material Symbol on the main colour" idea.

**Affects:** The app's manifest (activity aliases), res/mipmap and res/drawable launcher files, the debug res folder, LauncherIcon in app/ui, and the Settings Look card.

---

## D-35: Add entry as summary rows
**Date:** 10 December 2026 · **Status:** Active

**Decision:** The Add entry screen uses design B, "summary rows". The type switch sits in the top bar and the amount is huge and centred. A Category card shows the chosen category plus four quick chips, and a details card has one row each for account, When and Note. Each row has its own coloured icon, and tapping a row opens a sheet with the choices. The Save button says what it saves. This changes the layout part of spec 9.8. Nothing about what an entry holds changes.

**Why:** Darsh found the first layout unintuitive because its parts weren't distinguishable at a glance. He picked B from three drawn options (cards, summary rows, sentence and number pad).

**Affects:** EntryScreen and the new EntryParts, EntryLayout (QUICK, whenText, saveLabel, matches), BigAmountField and RupeeCommas in core/designsystem, and the screen pictures 05b to 05d.

---

## D-34: Add bill inside an event, period wheels on Reports
**Date:** 10 December 2026 · **Status:** Active

**Decision:** An event's screen has an "Add bill" button that opens Add entry as a split bill already in that event; saving goes back to the event. Reports has no previous and next arrows: tap the period to pick another with wheels (month and year for a month, year for a year, the last two years of weeks for a week). Custom still opens the date range.

**Why:** Darsh found no way to add a bill from an event, and wanted Reports to pick periods like Entries does (D-33).

**Affects:** EntryPrefill (eventId), EventScreen, the app shell, Reports' period bar, Period.recentWeeks, MonthChoice moved to core/common.

---

## D-33: See-through top bar, new icons everywhere, month wheels on Entries
**Date:** 10 December 2026 · **Status:** Active

**Decision:** The top bar is see-through like the tab bar. Every icon in the app is now Material Symbols Rounded at weight 300, the same family as the tab bar, so no old icons are left. The time wheels grow and fade smoothly as rows pass the middle, instead of jumping between two sizes. Entries has no previous and next arrows: tap the month and year to pick another with the same smooth wheels. Future months can't be picked.

**Why:** Darsh's feedback on the pr-91 test build. Paging month by month was slow, and future months are empty.

**Affects:** core/designsystem (icons, WheelPicker, WheelFrame, LocalTopBarSpace), the app shell, Entries, each tab screen, spec 9.6b. Updates D-11's icon style (still Material Symbols, still never emoji).

---

## D-32: Ocean by default, commas while typing amounts
**Date:** 10 December 2026 · **Status:** Active

**Decision:** Darsh liked Ocean and Graphite. Both stay in Settings > Look > Colour, and Ocean is the default. Amounts get Indian thousands commas while they are typed (1,08,942.50), the same as everywhere they are shown. The commas are only drawn on screen, so a typed comma is ignored and never ends up in the amount. Which keys the keyboard shows is up to the phone's keyboard app: Android has no setting for "numbers and a point only" that still allows paise.

**Why:** Darsh's feedback on the pr-91 test build.

**Affects:** core/common Money.groupTyped, core/designsystem AmountField and IndianCommas, the split editor, the Accent default. Updates D-31's default colour.

---

## D-31: See-through tab bar and a choice of colours
**Date:** 10 December 2026 · **Status:** Active

**Decision:** The tab bar becomes see-through like Spotify's: the screen fades out behind it, with no line on top, and the chosen tab shows a filled icon and a bold name instead of a green pill. The main colour is no longer fixed to mint: Settings > Look > Colour offers Mint, Ocean, Violet, Gold and Graphite (a near-white accent). It colours buttons, chosen chips, the + button and the hero card. Money keeps its own colours in every choice: red for spending, green for income.

**Why:** Darsh liked Spotify's bar, didn't like the green highlight and asked for more colour options.

**Affects:** core/designsystem (Accent, Theme, LocalBottomBarSpace), the app shell, Settings, the tab screens, spec 9.6b. Replaces the tab bar part of D-30.

---

## D-30: Inter font, "Entries" tab and look A's tab bar
**Date:** 10 December 2026 · **Status:** Active

**Decision:** After seeing look C, Darsh asked for a font like Samsung's or Apple's own: minimal, but not the old default. The app now uses Inter (free, SIL Open Font License, about 860 KB), in its text cut for normal sizes and its display cut for headings and amounts. Manrope and Space Grotesk from D-29 are dropped. The Transactions tab is renamed Entries. The bottom tab bar follows look A, which he liked: a plain bar with a thin line on top, light line icons (Material Symbols Rounded, weight 300) and a soft pill behind the chosen tab. Everything else in D-29 stays.

**Why:** Darsh's feedback on the pr-91 test build.

**Affects:** core/designsystem (Type, AppIcons, NavLabel), the app shell's tab bar, spec 9.6b. Replaces the fonts part of D-29.

---

## D-29: The app's new look is "dark and premium"
**Date:** 10 December 2026 · **Status:** Active

**Decision:** Darsh picked look C from three drawn options. The app is dark by default: a near-black background, soft grey cards with 22dp corners, mint as the main colour and amber as a second accent, with a deep green "hero" card for Safe to spend at the top of Home. Two fonts come with the app: Space Grotesk for headings and amounts, Manrope for the rest (both free under the SIL Open Font License, about 300 KB together). A light version with the same colours stays in Settings > Look, which also offers "Same as the phone". The round clock for picking a time is replaced by scroll wheels (hour and minute, plus AM/PM only when the phone uses 12-hour time; every time in the app follows the phone's 12 or 24-hour setting).

**Why:** Darsh found the old look plain, "like a starter app", and the clock face hard to use.

**Affects:** core/designsystem (Color, Type, Theme, Look, WheelTimePicker), every screen's cards, Settings, spec 9.6b. Replaces spec 1.6's "follow the phone's light or dark setting" as the default.

---

## D-28: What v0.9 Polish builds
**Date:** 10 December 2026 · **Status:** Active

**Decision:**
- **Quick add** is a small card over the home screen, opened from app icon shortcuts, the widget's + and the reminders. It saves with just an amount and a category, on the default account.
- **Default account:** a starter Cash account (`acc_cash`, ordinary and renamable) is the default from the start, changeable in Settings (`default_account_id`). Accounts can be created from inside Add entry. This replaces "the account you used last".
- **Add entry is simpler:** type, amount, category, account, date, note and Save. Split, tags, time, event and templates move under More options. Refunds are added only from their expense.
- **Widget** built with Jetpack Glance (small and medium sizes, Hide amounts option).
- **Three daily reminders** (1:30, 6:30 and 9:30 PM by default, each changeable). Each one is skipped if you added an entry yourself since the one before. They use WorkManager, so timing is within about 10 minutes and no alarms permission is needed.
- **Clean up:** Trash entries are deleted for good after 90 days (30, 90, 180 or Never). History of entries deleted forever goes 90 days later. The app keeps no automatic local backups, so PLAN.md's "keep the last few local backups" is dropped.
- **Speed:** ten years of generated test data, with timed tests in CI. Test builds get a separate test database ("Use test data"). Debug and release share the app id, so test data must never touch the real database.
- **Screen pictures** of every screen, made by Roborazzi (a test-only library) and attached to pull requests. Darsh's list of what feels confusing drives the finishing touches.
- **App icon:** a new adaptive and themed icon, chosen by Darsh from three options, with a TEST band on test builds.

**Why:** Specs 9.1 to 9.8 were approved by Darsh on 10 December 2026, including his asks for three reminders, a default account, creating accounts from an entry and a simpler entry screen. No database change is planned. Speed fixes may add indexes in a migration.

**Affects:** PLAN.md v0.9, specs/v0.9, `feature/transactions`, `feature/accounts`, `app` (widget, shortcuts, icon), the reminder engine and CI.

---

## D-27: How the AI works (v0.8)
**Date:** 6 December 2026 · **Status:** Active

**Decision:**
- **One cloud function, `ai`,** holds the AI keys (Supabase secrets copied from GitHub secrets by the build). It answers only a signed-in user, checked with Supabase Auth on every call, and stores nothing. GitHub Actions tests and deploys it: `ai` from `main` for the daily app, `ai-test` from pull requests for test APKs. Groq first, Gemini as backup (D-26), each with 25 seconds.
- **The AI sees only a summary:** tables of totals that each feature adds (Reports, Plan, Subscriptions, SIPs, People), with the same money rules as Reports (D-20). Never notes, descriptions or single entries. Every person's name becomes "Person 1", "Person 2"… wherever it appears, and is put back in the answer. The summary is capped at 24,000 characters (smallest lines merged into "Other"). "What the AI sees" shows the exact text.
- **The AI needs cloud sign-in.** Without it, the app says so and works as before.
- **Reviews** can be for this month so far, last month, the last 3 months, this year so far or custom dates (up to 3 years). The automatic monthly review is written by the 9 AM job from the 1st, retried up to the 7th, once per month (a deleted one isn't remade), and can be turned off in Settings > AI.
- **Chat** uses the last 12 months and this month, and the last 6 messages. A question is saved only once answered. Which AI wrote an answer shows only while the app is open (no database change).
- **Deleting a review or chat** uses Undo, not Trash (Trash holds entries).
- The AI is open to everyone from v0.8.

**Why:** Specs 8.1 to 8.6, approved by Darsh on 6 December 2026. No database change, no new library (D-13).

**Affects:** `supabase/functions/ai`, `.github/workflows/build.yml`, `docs/AI-SETUP.md`, `core/common` (`AiSummary`, `CloudConfig.aiFunction`, AI reviews channel), `core/database` (`AiDao`, setting `ai_monthly_review`), `feature/ai`, AI sources in `feature/reports`, `feature/planning`, `feature/subscriptions`, `feature/investments`, `feature/splits`, `feature/sync` (`renewAccessToken`), `AppShell`, `SettingsScreen`.

---

## D-26: Groq answers first, Gemini is the backup (v0.8)
**Date:** 6 December 2026 · **Status:** Active

**Decision:** The AI cloud function (spec 8.1) asks Groq first (`openai/gpt-oss-120b`) and Gemini (`gemini-3.8-flash`) only when Groq fails, is over its free limit or is too slow. The order and model names are Supabase settings, so they can change without a new app. People's names are sent as "Person 1", "Person 2" (spec 8.2). This replaces the "Gemini Flash, with Groq as fallback" order in D-02.

**Why:** Darsh chose it on 6 December 2026. On Gemini's free plan Google may use what is sent to improve its products and people may read it; Groq keeps nothing by default. Both free plans are plenty for one person.

**Affects:** specs 8.1 and 8.2, PLAN.md v0.8, ARCHITECTURE.md (AI gateway and models).

---

## D-25: How cloud sync works (v0.7)
**Date:** 6 December 2026 · **Status:** Active

**Decision:**
- **Sign-in is optional.** Without it the app works offline as before. The first Google account that signs in owns this phone's data; a different account is refused, so two people's money never mixes. Signing out keeps your data on the phone.
- **Every change is pending until uploaded.** A sync sends deletions first, then pending rows in batches of 500, then downloads what changed in the cloud since the last time (pages of 1,000, looking back 60 seconds to be safe). It runs a few seconds after a change when online, every 6 hours, and when you tap **Sync now**.
- **Last edit wins** by each row's `updated_at`. An equal time is not a change. Starter categories count as never edited, so a category from the cloud always wins over a fresh install's copy.
- **Never uploaded:** this phone's own settings (sign-in, last synced time, developer switch) and the link from a person to your phone's contact.
- **First sign-in** marks every row as yours and uploads everything. **A fresh install** offers to restore everything before you start, downloading lists first, then entries, then the rules that make entries (recurring, subscriptions, SIPs), so nothing is made twice.
- **Not end-to-end encrypted.** The cloud copy is protected by Google sign-in and Row Level Security, not by a key only you hold.
- Cloud sync and the welcome screen are open to everyone from v0.7.

**Why:** Specs 7.1 to 7.8, approved by Darsh on 6 December 2026. Keeps the phone the main copy and the cloud a safe mirror, with no library (D-13, D-24).

**Affects:** `feature/sync`, `core/database` (`CloudTables`, `SettingsStore`, `DatabaseBackup`), `AppShell`, `SettingsScreen`, `PLAN.md` v0.7.

---

## D-24: The cloud tables mirror the phone's values
**Date:** 6 December 2026 · **Status:** Active

**Decision:** The cloud tables (spec 7.1) keep the phone's kinds of values: text ids and dates, milliseconds, 0/1 for true/false, money in `bigint` paise. Only `user_id` is a `uuid`. Each cloud table's key is `user_id` + `id`, and it gets `server_updated_at` (Supabase's clock), a `keep_newest` rule for last edit wins, Row Level Security and no foreign keys. The app talks to Supabase with Android's own web client and the publishable key, not a Supabase library. This replaces the type list in `DATABASE.md` section 12 written in v0.1 (uuid ids, timestamptz, date, jsonb).

**Why:** Starter rows have fixed ids like `cat_salary`, which aren't UUIDs. Copying values as they are removes conversion bugs (time zones, dates moving a day). Supabase's own clock keeps downloads correct even if the phone clock is wrong. The Supabase Kotlin library is being renamed and rebuilt (v4 alpha) and would add more than 1 MB (D-13). Supabase is replacing the old "anon" key with publishable keys in early 2027.

**Affects:** `DATABASE.md` section 12, `supabase/migrations/`, `docs/CLOUD-SETUP.md`, `core/database` (`CloudTables`, `CloudSchemaTest`), `core/common` (`CloudConfig`), app build (three new secrets), CI (prints the signing key's SHA-1).

---

## D-23: Google sign-in only, and no fingerprint lock
**Date:** 6 December 2026 · **Status:** Active

**Decision:** Login in v0.7 is Google sign-in only; email and password login is dropped. The fingerprint lock (spec 1.8, README section 11) is removed in v0.7 (spec 7.8). This replaces the "email or Google" part of D-03 and D-05.

**Why:** Darsh asked for both on 6 December 2026. Google sign-in needs no password to remember, and Darsh doesn't need the lock.

**Affects:** README.md (section 11), ARCHITECTURE.md (sections 7 and 9), PLAN.md (v0.7, requirement map), specs 7.2 and 7.8.

---

## D-22: Goals show how long they take
**Date:** 5 December 2026 · **Status:** Active

**Decision:** Each active goal with a monthly plan shows how long the rest takes at that plan, and around which month it is reached. The goal screen shows the same line while you type the plan. Added to spec 6.2 at Darsh's request after he tried the v0.6 test app. A fuller tax feature for the financial year (April to March) goes to the Backlog.

**Why:** Darsh asked for it on 5 December 2026. It uses data the app already has: no database change.

**Affects:** `feature/planning` (`Goals.timeToReachText`, goal card and goal screen), spec 6.2, PLAN.md Backlog.

---

## D-21: How planning and investments work (v0.6)
**Date:** 5 December 2026 · **Status:** Active

**Decision:**
- **First internet use.** Once a day (and when you tap Refresh) the app downloads AMFI's public NAV file, `portal.amfiindia.com/spages/NAVAll.txt`, with Android's own web client (no library, D-13). Nothing about you is sent. Only your funds' NAVs are saved (`nav_history`, phone only); the full list is kept in memory only while you search for a fund. The app gets the INTERNET permission for this.
- **Database version 3.** New optional column `funds.account_id`: the investment account a fund sits in. Net worth values that account at units × the newest NAV; investment accounts without funds (PPF, FD) keep their balance. Migration 2 → 3 only adds the column, with a migration test.
- **SIP instalments** are transfers from the paying account to the fund's investment account, plus the units bought per fund. Units are worked out from that day's NAV, or filled in once it arrives (AMFI publishes in the evening), and can be corrected from your statement. Changing a SIP's amount or split adds a version from a date you pick.
- **Budgets** are per top-level category (subcategories roll up) or for all spending, with the same money rules as Home and Reports (D-20). Alerts are checked by the 9 AM job and right after spending changes, and each level fires once per category per month (`budget_alerts`), even if the limit changes.
- **Goals** are notes of intent: adding or taking back money never moves money between accounts.
- **Upcoming bills** come from each feature through a shared `UpcomingSource` list (cards, subscriptions, SIPs, recurring rules), so each keeps its own date rules.
- **Safe to spend** = cash, bank and UPI money that counts in net worth − everything owed on cards − subscriptions, SIPs and recurring expenses still due this month − goal plans not yet set aside this month. Salary still to come is not added.
- **80C** adds up entries with an 80C tag (once each, your share, lowered by their refunds) and ELSS purchases, April to March, against ₹1.5 lakh.

**Why:** Darsh approved specs 6.1 to 6.8 on 5 December 2026. One small additive database change; the app stays well under 15 MB.

**Affects:** `feature/planning`, `feature/investments`, `feature/reports` (net worth), `feature/accounts`, `feature/subscriptions`, `feature/transactions` (upcoming sources, Home slot), `core/common` (`Upcoming`, reminder channels), `core/database` (`PlanningDao`, `InvestmentDao`, `ReportDao`, migration 2 → 3), app manifest (INTERNET), DATABASE.md.

---

## D-20: How reports work out their numbers (v0.5)
**Date:** 5 December 2026 · **Status:** Active

**Decision:**
- Reports read entries straight from the database and work every figure out on the phone each time, with the same rules as Home: only your share counts, a refund linked to an expense counts on the expense's date and in its category, standalone cashback is income, and transfers and debts are neither spending nor income.
- Charts use Vico 3.4.0 (D-02), only in the reports module. The PDF is drawn with Android's own PDF maker, so no PDF library is added (D-13).
- Net worth is worked out from entries and ledger lines at each month end. Finished months are saved to `net_worth_snapshots` by the 9 AM job (D-17) and when Reports opens; a saved month is rewritten if an older entry changes, so history stays correct.
- Exports are written to the app's private cache and shared through a FileProvider; each export clears the earlier files.

**Why:** One set of money rules for every screen, no database change, and the app stays well under 15 MB.

**Affects:** `feature/reports`, `core/database` (`ReportDao`), app manifest (FileProvider).

---

## D-19: No allowance feature (spec 4.8 dropped)
**Date:** 5 December 2026 · **Status:** Active

**Decision:**
- Darsh dropped spec 4.8 after trying the v0.4 test app. Income in the app is the salary only (spec 4.7). He tracks the allowance with a category he makes himself.
- Removed: the allowance line and "Log allowance" on Income, its line on Home, its monthly reminder and the `allowance_reminder_day` setting (replaces that bullet of D-18), and the "Income" notification channel, which only the allowance used.
- New installs no longer get the "Allowance from dad" starter category. On a phone that already has it, it is an ordinary category: it can be renamed, or deleted if nothing uses it. Only Salary stays protected.
- README requirement 5 no longer lists the allowance.

**Why:** Darsh asked to keep it simple: one more category does the job.

**Affects:** `feature/transactions` (`Income`, `IncomeRepository`, `StarterCategories`, Income and Home screens), `core/common` (`ReminderChannel`), `core/database` (`SettingsStore`), README.md, PLAN.md, DATABASE.md, specs/v0.4/4.8.

---

## D-18: Renewals and salary changes use existing columns
**Date:** 5 December 2026 · **Status:** Active

**Decision:**
- A subscription's renewal dates are counted from its first payment, so one on the 31st renews on 28 February and then on 31 March again (spec 4.4). If its renewal date is edited off that schedule, the new date starts a new schedule. Nothing extra is stored.
- Renewals the app adds by itself are written at the 9 AM job (D-17), which now also runs "daily tasks" before reminders. One entry per renewal date, never two: it checks for an entry of that subscription on that date, Trash included.
- A salary change (spec 4.7) ends the old recurring rule the day before the new amount starts and creates a new rule, so salary already added keeps its amount. A change can only start from a payday that hasn't passed.
- The allowance reminder day is a setting (`allowance_reminder_day`), synced like other preferences.

**Why:** The v0.4 spec promised no database change, and the tables made in v0.1 already hold everything needed.

**Affects:** `feature/subscriptions`, `feature/transactions` (`IncomeRepository`), `core/database` (`ReminderEngine`, `SettingsStore`).

---

## D-17: One reminder system, at 9 AM, without exact alarms
**Date:** 5 December 2026 · **Status:** Active

**Decision:** Every reminder from v0.4 on (card dues, subscriptions, allowance, and later SIPs and budgets) goes through one system (spec 4.1). Each feature lists the reminders it wants, and a WorkManager job booked for 9 AM each day, and also run when the app opens, shows the ones that are due. The `reminders` table remembers when each one last showed, so a reminder shows once, even if the job runs twice or the phone was off for days. Each kind has its own notification channel.

**Why:** WorkManager keeps its bookings through a phone restart. Exact alarms would need an extra permission that Android asks users to approve by hand, and a reminder a few minutes after 9 AM is good enough for bills.

**Affects:** `core/common` (`Reminders`), `core/database` (`ReminderEngine`, `ReminderDao`), `app` (`ReminderWorker`), every feature with reminders.

---

## D-16: How backups work
**Date:** 5 December 2026 · **Status:** Active

**Decision:** A backup (spec 2.14) is a copy of every table's rows, not a copy of the database file. It is compressed and locked with AES-256-GCM, using a key made from the backup password with PBKDF2 (310,000 rounds). Restoring deletes every row and puts the backup's rows back in one step, so a failure changes nothing. Before a restore, the current data is saved to a private file locked with this phone's database key, and Settings › Backup offers "Undo the last restore". When a release changes the database, the release workflow adds "Back up first" to the top of its notes.

**Why:** The database file is locked with a key that only this phone has, so a file copy couldn't be opened on a new phone. Copying rows also lets a backup from an older version restore on a newer one with no extra code, because database changes only ever add tables and optional columns (D-06).

**Affects:** `core/common` (`BackupCrypto`), `core/database` (`DatabaseBackup`), Settings › Backup, `.github/workflows/build.yml`.

---

## D-15: Recurring entries: several week days, a daily background job, and reminders
**Date:** 5 December 2026 · **Status:** Active

**Decision:**
- A weekly rule can repeat on several days (spec 2.7 says "pick days"). `recurring_rules.day_of_week` keeps them as one number, each day adding its own value (Monday 1, Tuesday 2, Wednesday 4 ... Sunday 64). DATABASE.md had said one day from 1 to 7. No rules existed yet, so no data changes.
- WorkManager (Android's background job library, already in the stack in D-02) runs the recurring job once a day and once each time the app opens.
- The app asks for notification permission, only when "Remind me" is picked on a rule. If an automatic entry can't be added (for example its account was archived), it becomes a reminder instead of being lost.

**Why:** One column keeps the approved table layout with no migration. The daily job is how entries appear when the app isn't opened.

**Affects:** DATABASE.md (`recurring_rules`), `feature/transactions` (recurring rules, job, notification), the app manifest (notification permission).

---

## D-14: Search uses a phone-only full text index on notes
**Date:** 5 December 2026 · **Status:** Active

**Decision:** Database version 2 adds `transactions_fts`, a full text index of entry notes (spec 2.12). It is the only table without the shared columns: it is a copy of the notes that Room rebuilds from `transactions`, so it is never synced and has nothing of its own to keep. Category, subcategory, account and tag names are matched directly instead of being indexed, and a number typed in the search box also matches that exact amount.

**Why:** The index keeps word search fast with 10 years of entries. Names are short lists, so indexing them would add work for no speed gain. DATABASE.md had said the index would cover category names too; this replaces that line.

**Affects:** DATABASE.md section 11, `core/database` (migration 1 to 2, `TransactionFts`), `DatabaseTablesTest` (skips the index when checking shared columns).

---

## D-13: Keep the app small
**Date:** 4 December 2026 · **Status:** Active

**Decision:** Both builds are shrunk by R8, which removes every library class the app never uses. The APK contains only the 64-bit ARM code the Samsung S25 uses. CI fails any build whose daily APK is over **15 MB**, so the size can't creep back up unnoticed.

**Why:** Build 23 was 36 MB (45 MB for the test build) for an empty shell. 27 MB of that was unused library code (mostly Compose), and 6 MB was copies of the encryption library for processors the S25 doesn't have. Darsh flagged the size.

**Affects:** `app/build.gradle.kts`, `app/proguard-rules.pro`, `.github/workflows/build.yml`, ARCHITECTURE.md section 8.

---

## D-12: Copy-ready WhatsApp statement per person
**Date:** 4 December 2026 · **Status:** Active

**Decision:** The WhatsApp reminder (v0.3, feature 3.9) also gives a per person, copy-ready statement: every unsettled entry with its date, description, category and that person's share, then the total owed, with a Copy button as well as "Open WhatsApp".

**Why:** Darsh's idea, so friends can see exactly what they owe and why. It reuses the ledger and transactions, so it needs no database change and adds only a few hours to 3.9.

**Affects:** PLAN.md v0.3 (feature 3.9, Done when, Backlog).

---

## D-11: Icons come from Material Symbols, never emoji
**Date:** 4 December 2026 · **Status:** Active

**Decision:** Every icon in the app comes from Google's Material Symbols (Outlined) pack, stored as vector drawables in `core/designsystem` and used through `AppIcon`. Emoji are never used as icons. A test fails the build if an emoji appears in the app's code or resources.

**Why:** Darsh asked for proper icons after testing v0.1. Emoji look different on every phone and don't match the app's colours.

**Affects:** CLAUDE.md, `core/designsystem`, every screen.

---

## D-10: Merge gate without GitHub branch protection
**Date:** 4 December 2026 · **Status:** Active

**Decision:** The repository stays private on the free GitHub plan, which doesn't enforce branch protection on private repositories. GitHub Actions still runs every test on every pull request and shows a red X when one fails. Claude never merges a pull request whose checks are not green. This replaces "GitHub blocks the merge" in PLAN.md and ARCHITECTURE.md section 10.

**Why:** Darsh is the only user and Claude does all the merging, so this gives the same protection without paying for GitHub Pro or making the code public. Chosen by Darsh on 4 December 2026.

**Affects:** PLAN.md v0.1 (feature 1.13 and the Done when item about a failing test), CLAUDE.md.

---

## D-09: Build setup details
**Date:** 4 December 2026 · **Status:** Active

**Decision:** The app id is `com.darsh.expensetracker`. It runs on Android 12 and newer (minSdk 31), targets Android 16 (API 36) and compiles against API 37.2, which the current Compose libraries need. There are two builds, both signed with the same key: the **test build** (`-test.apk`, shows the developer switch) and the **daily build**. Either installs over the other and keeps the data. Every push to `main` publishes a pre-release named `build-N`, and every `v*` tag publishes a full release. One workflow does all of it, so the build number only goes up. The signing key was made on 4 December 2026. Darsh keeps the private copy in `signing_key_PRIVATE` in his project folder, and GitHub holds it as four repository secrets.

**Why:** Darsh's Samsung S25 runs a recent Android, so supporting very old versions adds work for nothing. Matching keys are what let updates install over the app.

**Affects:** `.github/workflows/build.yml`, `app/build.gradle.kts`, PLAN.md v0.1 (features 1.1 and 1.2).

---

## D-08: Database schema approved
**Date:** 4 December 2026 · **Status:** Active

**Decision:** The schema in `DATABASE.md` is approved: 33 tables covering every README feature, phone and cloud. It adds a fifth internal transaction type, `DEBT`, for loans and settle ups (not spending or income, created only by the Loan and Settle up screens). Every transaction has a "my share" amount, so only your share of a split counts as spending. SIP changes are kept as dated versions, which is the SIP history. NAV history stays on the phone only.

**Why:** Darsh reviewed the draft and approved it on 4 December 2026, as planned in D-06.

**Affects:** DATABASE.md, every release from v0.2 onwards.

---

## D-07: Build with specs, tests and small changes
**Date:** 4 December 2026 · **Status:** Active

**Decision:** Every feature gets an approved spec, tests written from the spec, its own branch and change, and a test APK. GitHub Actions blocks merging when a test fails. Bugs go to GitHub Issues and are fixed in patch versions (such as v0.2.1), each starting with a test that reproduces the bug. New ideas go to the Backlog in PLAN.md. A `CLAUDE.md` rule file, this decision log and `DATABASE.md` are kept current every release. Unfinished screens are hidden behind a developer switch.

**Why:** Darsh found that changing the schema after a feature is built is messy, and asked how to keep fixes and new features clean when building with AI. These are the current common practices (see the report *Building with AI: practices and plan changes*).

**Affects:** PLAN.md ("How we work", v0.1, every release's Done when, Backlog), ARCHITECTURE.md (sections 5, 9, 10, 11).

---

## D-06: Design the full database in v0.1
**Date:** 4 December 2026 · **Status:** Active

**Decision:** The complete schema for every feature, on the phone and in the cloud, is designed in v0.1, reviewed by Darsh and written to `DATABASE.md`. All phone tables are created in v0.1. Later releases only add tables or columns, using safe expand and contract steps if anything ever has to be renamed or removed.

**Why:** The requirements are final, so the whole data model can be designed now. Reshaping data after features are built is messy and risky.

**Replaces:** the earlier plan of creating tables release by release.

**Affects:** PLAN.md (v0.1, v0.3, v0.7), ARCHITECTURE.md (section 5).

---

## D-05: Login is built in v0.7, with cloud sync
**Date:** 4 December 2026 · **Status:** Active

**Decision:** Email or Google login arrives in v0.7, together with Supabase sync.

**Why:** The app works fully offline until sync exists, so login has nothing to do before v0.7.

**Affects:** PLAN.md (v0.7), ARCHITECTURE.md (section 9).

---

## D-04: Ten release stages
**Date:** 4 December 2026 · **Status:** Active

**Decision:** v0.1 foundation, v0.2 core money, v0.3 splits, v0.4 bills and income, v0.5 reports, v0.6 planning and investments, v0.7 cloud sync and login, v0.8 AI, v0.9 polish, v1.0. Each is tagged, released as a signed APK and serves as a rollback point.

**Why:** Each stage is usable on its own and builds on the one before it.

**Affects:** PLAN.md.

---

## D-03: Security and sync defaults
**Date:** 4 December 2026 · **Status:** Active

**Decision:** An encrypted local database, sync conflicts resolved by last edit wins, Supabase Row Level Security, login with email or Google, and the AI sees summaries only.

**Why:** Accepted by Darsh when locking the architecture. These are simple and safe for a single user and ready for more users later.

**Affects:** ARCHITECTURE.md (sections 5 to 7).

---

## D-02: Architecture and stack
**Date:** 4 December 2026 · **Status:** Active

**Decision:** A local first Android app in Kotlin with Jetpack Compose, Room (encrypted), Hilt, WorkManager and Vico. Clean Architecture + MVVM with feature modules. Money is stored as paise. Every row has a UUID, timestamps, a deleted flag and a user id. One ledger table handles splits, loans and settle-ups. Supabase provides sync and login, and one Edge Function holds the AI key and calls Gemini Flash, with Groq as fallback. Builds come from GitHub Actions as signed APKs. No Android Studio.

**Why:** Works offline, costs nothing at this scale, keeps the AI key off the phone, and can grow to more users without a rebuild.

**Affects:** ARCHITECTURE.md.

---

## D-01: Functional requirements final
**Date:** 3 December 2026 · **Status:** Active

**Decision:** The requirements in README.md are final. SMS reading is for later. Out of scope: receipt photos, debt simplification, automatic category suggestions, XIRR and LLM market analysis.

**Why:** Agreed by Darsh after the requirements discussion.

**Affects:** README.md.
