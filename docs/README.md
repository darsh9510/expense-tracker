# Personal Expense Tracker

An Android app for personal finance, built for a Samsung S25. Single user for now.

This file is the reference for the app's functional requirements. Requirements were final as of 3 December 2026; later changes agreed with Darsh are listed in `DECISIONS.md` and included below (up to v1.1, December 2026).

## Contents

1. [Transactions and accounts](#1-transactions-and-accounts)
2. [Search](#2-search)
3. [Credit cards](#3-credit-cards)
4. [Splits, people and loans](#4-splits-people-and-loans)
5. [Income](#5-income)
6. [SIPs and investments](#6-sips-and-investments)
7. [Subscriptions](#7-subscriptions)
8. [Planning](#8-planning)
9. [Reports and views](#9-reports-and-views)
10. [AI](#10-ai)
11. [App basics](#11-app-basics)
- [Later](#later)
- [Out of scope](#out-of-scope)
- [Technical decisions: TBD](#technical-decisions-tbd)

---

## 1. Transactions and accounts

- **Transaction types:** expense, income, transfer, and refund or cashback.
  - A refund reduces the original expense.
- **Fields:** amount, date, time, category with subcategory, account, note and tags.
- **Categories:** editable, with subcategories, an icon and a colour. Each category has its own page: this month against last month and its usual, six months of bars, its subcategories, its budget and its entries.
- **Accounts:** editable, with an icon and a colour. Each account has its own page: its balance, a balance line over the months, money in and out for each month, and its entries, with Add entry and Transfer from there.
- **Transfers only:** on Entries, tap Transfers under the month's totals to see only that month's transfers.
- **Planned entries:** an entry can be dated in the future. Its month can be opened, it shows in Coming up, and it changes balances only on its date.
- **To send back:** mark a transfer between your own accounts as one to send back later. Home then lists every marked transfer, from any month, with the amount left, until the money has gone back in full or in parts. Transfers saved earlier can be marked from one list on the Accounts page.
- **Fix a wrong balance:** type an account's real balance and the app adds one balance fix entry for the difference. It changes the balance only, never spending or income.
  - Types: cash, bank, credit card, UPI wallet and investment.
  - Each account has an opening balance and a live balance.
- **Recurring entries** and **quick templates**. Templates can be made from scratch or from an entry.
- **Add again:** a new entry filled in like an existing one, dated now. Press and hold any entry in a list for Add again, Edit, Select and Move to Trash.
- **Swipe an entry:** swipe a row left to move it to Trash (with Undo for 5 seconds), or right to add it again.
- **Change many at once:** Select several entries and change their category, account or tags, or move them to Trash, together.
- **Catch up missed days:** Home says "Nothing added on Tue and Wed" with a tap to add for that day.
- **Faster typing:** sums in the amount box (120 + 45 + 30), and Save and add another for catching up on several spends.
- **Type one line:** in quick add, type "120 chai cash" (or say it with the keyboard mic) and the amount, category, account and note fill in from your own names. Nothing is guessed.
- **Saved twice?** A new entry with the same amount, account and day as one already there gets a line saying so. It never stops Save.
- After saving, the entry glows softly where it lands, instead of a pop-up.
- **Edit history**. Deleted entries can be brought back from Trash. No pop-up messages (removed 11 December 2026).
- **Trash** with restore and permanent delete.

## 2. Search

- Search across all entries by text, amount range and date, from a search button on every tab.
- Filter by amount, date, type and accounts, from a filter button on Entries.

## 3. Credit cards

- Statement date and due date.
- Billed and unbilled amounts.
- Reminder before the due date.

## 4. Splits, people and loans

- **Split a bill** among chosen people:
  - equally,
  - by exact amounts,
  - by shares, or
  - by percent.
- Only the user's share counts as their expense. The rest is owed to the user.
- **Bills others paid:** record bills paid by someone else where the user owes them.
- **Events:** group splits under an event (for example, a Goa trip), showing the total and who owes what.
- **Loans:** lent and borrowed money outside of bills.
- **Per person balance:** net balance with each person. A person's page lists what's pending both ways, item by item: what they owe you and what you owe them, oldest first, with any part paid, and the overall.
- **Settle up:** supports partial payments.
- **WhatsApp reminder:** a message with a breakdown of what is owed.
- **Remind me to chase:** on someone who owes you, a reminder in 3, 7 or 14 days (or a day you pick). On the day, a notification with WhatsApp and Later.
- **Share an event:** one message for the group with the total, each bill, everyone's share and who owes whom, to paste in the group chat.
- **Partner mode:** link with one person (such as your partner) by a 6-letter code from Settings › Partner. You tick which accounts and budgets they can see; notes stay private unless you switch them on, and people and loans are never shared. They see your shared accounts, this month's spending and your shared budgets on a page opened from their People tab, but can't change anything. Their numbers never count in your own totals, reports, backup or AI. Either of you can stop sharing at any time.

## 5. Income

- **Salary:** fixed monthly amount, entered as a recurring entry.

## 6. SIPs and investments

- **SIP schedules:** fund, amount, date and account, with either an automatic entry or a reminder.
- **History:** changes to SIP amount and fund split over time.
- **Live NAV** from AMFI, used for current value and returns.
- **Tax helper:** tag 80C items and show the yearly total.

## 7. Subscriptions

- Fields: name, amount, billing cycle, next due date and account.
- Reminder before renewal.
- Total monthly cost of all subscriptions.

## 8. Planning

- **Category budgets** with alerts. Each budget picks its own alert points: 50, 75, 80, 90 or 100%, or any whole percent typed in (1 to 500%), or none. New budgets warn at 80% and 100%.
  - **Pace:** a tick on each budget bar shows where even spending would be today, with "₹1,200 under pace", "₹800 ahead of pace" or "On pace" under it.
  - **Carry over:** chosen per budget. What's left at the end of a month is added to the next, and an overspend is taken off ("₹5,000 + ₹1,200 carried = ₹6,200"). It builds up month after month and never goes below ₹0.
- **One monthly budget over all:** the overall budget shows how much the category budgets take up ("₹18,000 of ₹25,000 · ₹7,000 for everything else"), or by how much they add up to more.
- **Savings goals.**
- **Yearly costs:** yearly subscriptions (insurance, memberships) spread over 12 months: "Put aside ₹2,084 this month" on Plan, taken off Safe to spend.
- **Month starts on payday:** pick the day your month begins (1st to 28th) in Settings; Entries, Home, budgets, Safe to spend and Reports follow it.
- **Safe to spend:** the amount left to spend for the rest of the month. Tap it on Home or Entries for a sheet that slides up with each account's own amount (not added up) and how the total is worked out. Tick All accounts, or only the accounts you spend from, and Home and Entries show the total for just those.
- **Upcoming bills:** a timeline of the next 30 days. Each bill has a Paid button that records it the right way (Pay card, the subscription's entry, the SIP instalment or the recurring entry) and moves it to its next date.
- **How this month compares:** under Spent on Home, "₹1,800 less than this time last month".
- **Running ahead:** a line on Home when a category is well ahead of what you usually spend on it by this day.

## 9. Reports and views

- **Periods:** weekly, monthly, yearly and custom ranges, with comparison to the previous period.
- **Breakdowns:** by category, trends, top spends, income versus expense, and savings rate.
- **Calendar view** of daily spending, with no-spend days ringed and counted.
- **Net worth**, month over month.
- **Filters:** by account, category, tag and person.
- **Bank charges:** a Bank charge chip in Add entry's tags, and "Bank charges ₹1,240 · 6 entries" in Reports.
- **Your year in review:** pages you swipe through, from Reports' Year (and a line on Home in January): spent and earned, top categories, biggest and quietest month, no-spend days, what you kept and bank charges.
- **Export:** CSV and PDF.

## 10. AI

- **Spending report:** monthly or on demand, with three ideas to save.
- **AI chat:** answers questions about the user's own data.
- Both use a **free hosted LLM API**, not a self hosted model.
- **Privacy:** only summarised data is sent to the LLM, never raw descriptions.

## 11. App basics

- Offline first, with cloud sync after Google sign-in.
- Home screen widget and quick add. Up to 4 templates of your choice as one-tap buttons on the widget.
- Press and hold the app icon for Add expense, your first widget template, Add income, Transfer and Search.
- An Add expense tile in the Quick Settings panel, to add an entry from any app.
- Accounts, Subscriptions, Income, Investments, Recurring and Templates as shortcuts at the top of Plan.
- Back always returns to the page you came from. Swipe Entries sideways to change month.
- Small vibrations when saving, turning a wheel or moving a card, with a switch to turn them off.
- **Home your way:** show or hide each Home card, hold and drag cards into your own order, and pick what each card shows, in a live editor on Home.
- **Calm screens:** Accounts, Coming up, Budgets, People and Goals show one number and one line on Home; tap for a sheet with the full list. Big numbers roll to their new value after a save. Every red or green figure also has an arrow or a word ("over", "left", "owed"). The app's words say what happened and never scold.
- Pages keep their shape while loading, and every empty page has one line and one button.
- Reports shows one thing at a time, in Spending, Trend and Net worth tabs, with Export next to the filter.
- A quiet "12 days in a row" line under Latest when you've logged every day (an entry saved, or "Nothing to add"). No badges.
- Entries' top is see-through like Home: the list scrolls behind the month and the title.
- Backup and restore.
- Dark mode, a choice of colours, colours from your wallpaper (Android 12 and later), or your own colour from a colour picker.
- Indian rupee (₹) as the default currency.
- Daily reminder to log expenses, showing today's spent and received and the time of your last entry.
- A calm weekly recap on Sunday evening: what you spent, against last week, your top category and your no-spend days. It can be turned off or moved to another time.

---

## Later

- Upload a bank statement in Settings and tick the rows to add as entries (Darsh, 14 December 2026). Built as v1.6 and put on hold by Darsh on 22 December 2026 (D-82). (Automatic reading of bank SMS messages was dropped on 11 December 2026: Play Protect blocks installing the app when it asks for SMS permission. See D-54.)

## Out of scope

- Automatic reading of bank SMS messages (dropped 11 December 2026, D-54).
- Receipt photos.
- Debt simplification.
- Automatic category suggestions.
- XIRR.
- LLM market analysis.

---

## Technical decisions: TBD

To be decided in the technical discussion:

- [ ] Tech stack
- [ ] Cloud sync service and sync frequency
- [ ] LLM API
- [ ] Build order (which features come first)
