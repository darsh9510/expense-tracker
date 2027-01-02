# Expense Tracker: Database

**Status:** Approved by Darsh on 4 December 2026 (D-08). Now at **database version 5** (v1.4, December 2026): version 2 added the notes search index (D-14), version 3 `funds.account_id` (D-21), version 4 `budgets.alert_points` (D-52), version 5 `budgets.carry_over` (D-68). v1.1, v1.2 and v1.3 add no database change (v1.3 adds the `ADJUSTMENT` entry type, which needs no new column). Cloud changes are in `supabase/migrations/` (0001 to 0004).
**Companion files:** `README.md` (what the app does), `ARCHITECTURE.md` (how it is built), `PLAN.md` (build order), `DECISIONS.md` (decision log).

This file describes every table the app will ever need, for every feature in the README. All phone tables are created in v0.1, even though most stay empty until their feature arrives. The matching cloud tables in Supabase are designed here too and created in v0.7.

It is written for someone new to databases. A **table** is like a spreadsheet tab: each **row** is one thing (one account, one expense), and each **column** is one detail about it (its name, its amount).

---

## Contents

1. [Rules every table follows](#1-rules-every-table-follows)
2. [Diagram](#2-diagram)
3. [Money and accounts](#3-money-and-accounts)
4. [Transactions](#4-transactions)
5. [People, splits and loans](#5-people-splits-and-loans)
6. [Bills and income](#6-bills-and-income)
7. [Investments](#7-investments)
8. [Planning](#8-planning)
9. [Reports and AI](#9-reports-and-ai)
10. [App settings, reminders and sync](#10-app-settings-reminders-and-sync)
11. [Indexes](#11-indexes)
12. [The cloud copy (Supabase)](#12-the-cloud-copy-supabase)
13. [Worked examples](#13-worked-examples)
14. [Which release uses which table](#14-which-release-uses-which-table)
15. [Changing the database later](#15-changing-the-database-later)

---

## 1. Rules every table follows

### Shared columns

Every table (except the small phone-only sync tables in section 10) starts with these columns. They are not repeated in the tables below.

| Column | Type | Meaning |
|---|---|---|
| `id` | text (UUID) | A unique id such as `3f2a…`, created on the phone. It never clashes with another phone's ids, so rows can be made offline and synced later. |
| `user_id` | text | Whose row this is. Before login exists (v0.1 to v0.6) it is `local`. At first sign in (v0.7) every row is switched to the real account id. |
| `created_at` | integer | When the row was made, in milliseconds since 1970 (UTC). |
| `updated_at` | integer | When the row last changed. Sync uses it: on a conflict, the newer `updated_at` wins. |
| `is_deleted` | true/false | The trash flag. Deleting sets it to true, restoring sets it back. Nothing is erased until "permanent delete". |
| `deleted_at` | integer, optional | When it went to the trash. Used to empty the trash after 90 days. |
| `sync_status` | text | **Phone only.** `PENDING` (changed here, not uploaded yet) or `SYNCED`. |

### How values are stored

- **Money** is always a whole number of **paise** in columns ending `_paise`. ₹12.50 is `1250`. Never decimals.
- **Dates** that are calendar days (the day you spent money, a due date) are text like `2026-12-04`, in Indian time. This avoids an 11:30 pm expense jumping to the next day.
- **Times of day** are text like `21:45`.
- **Moments** (when something was created or a reminder fired) are milliseconds, as above.
- **Choices** (such as an account type) are stored as short capital words, such as `CREDIT_CARD`. Each table lists the allowed values.
- **Links** between tables are columns ending `_id`. For example `account_id` holds the `id` of a row in `accounts`.
- **Percentages** are stored in basis points: 100% is `10000`, 12.5% is `1250`. Whole numbers again.
- **Fund units and NAV** have four decimal places, so they are stored multiplied by 10,000. A NAV of ₹45.6789 is `456789`.
- **"Optional"** means the column can be empty (in database terms, `NULL`).

### Things that are calculated, never stored

These are always worked out from the tables, so they can never go wrong by drifting out of step:

- An account's **live balance** (opening balance plus every transaction on it).
- A **per person balance** (the sum of that person's ledger lines).
- A credit card's **billed and unbilled** amounts.
- **Safe to spend**, budget progress and report totals.

---

## 2. Diagram

Each box is a table, and each line is a link. "One to many" means, for example, one account has many transactions. The diagram shows on GitHub and in VS Code. In other viewers it shows as text.

```mermaid
erDiagram
    accounts ||--o{ transactions : "money moves in"
    accounts ||--o| credit_cards : "card details"
    categories ||--o{ categories : "subcategories"
    categories ||--o{ transactions : "classifies"
    transactions ||--o{ transactions : "refund of"
    transactions ||--o{ transaction_tags : ""
    tags ||--o{ transaction_tags : ""
    transactions ||--o{ transaction_history : "edit history"
    recurring_rules ||--o{ transactions : "creates"

    people ||--o{ ledger_entries : "owes or is owed"
    transactions ||--o| splits : "split details"
    splits ||--o{ split_shares : "who pays what"
    splits ||--o{ ledger_entries : "creates"
    events ||--o{ splits : "groups"
    transactions ||--o{ ledger_entries : "loans and settle ups"

    subscriptions ||--o{ transactions : "renewals"
    income_sources ||--o{ transactions : "salary, allowance"

    sips ||--o{ sip_versions : "history"
    sip_versions ||--o{ sip_version_funds : "fund split"
    funds ||--o{ sip_version_funds : ""
    funds ||--o{ nav_history : "daily NAV"
    funds ||--o{ fund_transactions : "units bought or sold"
    transactions ||--o{ fund_transactions : "paid by"

    categories ||--o{ budgets : "limit"
    budgets ||--o{ budget_alerts : "80% and 100%"
    savings_goals ||--o{ goal_contributions : "money set aside"
```

The full list, grouped by area:

| Area | Tables |
|---|---|
| Money and accounts | `accounts`, `credit_cards`, `categories`, `tags` |
| Transactions | `transactions`, `transaction_tags`, `transaction_history`, `recurring_rules`, `templates` |
| People, splits and loans | `people`, `events`, `splits`, `split_shares`, `ledger_entries` |
| Bills and income | `subscriptions`, `income_sources` |
| Investments | `funds`, `nav_history`, `sips`, `sip_versions`, `sip_version_funds`, `fund_transactions` |
| Planning | `budgets`, `budget_alerts`, `savings_goals`, `goal_contributions` |
| Reports and AI | `net_worth_snapshots`, `ai_reports`, `ai_chat_messages` |
| Settings and sync | `settings`, `reminders`, `sync_state`, `sync_tombstones` |

That is **33 tables** in total.

---

## 3. Money and accounts

### `accounts`
Where money lives: your wallet, a bank account, a credit card, a UPI wallet or an investment account.

A starter Cash account (fixed id `acc_cash`) is made once on each phone if you have no Cash account (spec 9.8). It is an ordinary account. The setting `default_account_id` names the account new entries start with.

| Column | Type | Meaning |
|---|---|---|
| `name` | text | For example "HDFC Savings". |
| `type` | text | `CASH`, `BANK`, `CREDIT_CARD`, `UPI_WALLET` or `INVESTMENT`. |
| `icon` | text | Name of the icon to show. |
| `color` | text | Colour such as `#4CAF50`. |
| `opening_balance_paise` | integer | Balance when you started tracking it. Negative for a card with money already owed. |
| `opening_date` | date | The day that opening balance applies to. |
| `include_in_net_worth` | true/false | Normally true. |
| `is_archived` | true/false | Hidden from pickers but kept, with its history, for reports. |
| `sort_order` | integer | Position in lists. |

### `credit_cards`
Extra details for accounts of type `CREDIT_CARD`. One row per card.

| Column | Type | Meaning |
|---|---|---|
| `account_id` | link to `accounts` | The card's account. Unique. |
| `statement_day` | integer | Day of the month the statement is made (1 to 31). |
| `due_day` | integer | Day of the month payment is due. |
| `credit_limit_paise` | integer, optional | The card limit. |
| `reminder_days_before` | integer | How many days before the due date to remind you. Default 3. |

The billed amount is the card's spending between the last two statement dates, minus payments since. The unbilled amount is spending since the last statement. Both are calculated.

### `categories`
Spending and income categories. A subcategory is simply a category with a parent, so "Food" can have "Groceries" and "Eating out" inside it. Only two levels are allowed.

| Column | Type | Meaning |
|---|---|---|
| `name` | text | For example "Groceries". |
| `kind` | text | `EXPENSE` or `INCOME`. |
| `parent_id` | link to `categories`, optional | Empty for a main category, set for a subcategory. |
| `icon` | text | Icon name. |
| `color` | text | Colour. |
| `is_archived` | true/false | Hidden from pickers, kept for history. |
| `sort_order` | integer | Position in lists. |

The app ships with a starting set (made in v0.2), Since v0.4 it no longer includes "Allowance from dad" (D-19); an existing one is an ordinary category.

### `tags`
Free labels such as `office` or `goa`.

| Column | Type | Meaning |
|---|---|---|
| `name` | text | Unique per user. |
| `color` | text, optional | Colour. |
| `tax_section` | text, optional | `80C` for tags that count towards the 80C tax limit (for example a PPF deposit or insurance premium). The 80C helper adds these up. |

---

## 4. Transactions

### `transactions`
The heart of the app. Every movement of money is one row.

| Column | Type | Meaning |
|---|---|---|
| `type` | text | `EXPENSE`, `INCOME`, `TRANSFER`, `REFUND`, `DEBT` or `ADJUSTMENT` (see below). |
| `amount_paise` | integer | The full amount, always positive. |
| `my_share_paise` | integer | The part that counts as **your** spending or income. Same as `amount_paise` unless the bill is split. Reports use this column. |
| `date` | date | The day it happened. |
| `time` | time, optional | The time it happened. |
| `account_id` | link to `accounts`, optional | The account the money left (or, for income, arrived in). Empty when someone else paid. |
| `to_account_id` | link to `accounts`, optional | Transfers only: the account the money went to. |
| `category_id` | link to `categories`, optional | Main category. Empty for transfers and debts. |
| `subcategory_id` | link to `categories`, optional | Subcategory, if chosen. |
| `note` | text, optional | Your description. Never sent to the AI. |
| `direction` | text, optional | Debts: `OUT` (you paid a person) or `IN` (a person paid you). Balance fixes: `OUT` lowers the account, `IN` raises it. |
| `person_id` | link to `people`, optional | Debts only: who the money went to or came from. |
| `paid_by_person_id` | link to `people`, optional | Set when **someone else** paid the bill (README section 4). Empty means you paid. |
| `refund_of_id` | link to `transactions`, optional | Refunds: the original expense this reduces, empty for standalone cashback. Transfers: the transfer this one sends back (spec 21.2). Refund totals read `REFUND` entries only. |
| `recurring_rule_id` | link to `recurring_rules`, optional | Set when a recurring rule created it. |
| `subscription_id` | link to `subscriptions`, optional | Set for a subscription renewal. |
| `income_source_id` | link to `income_sources`, optional | Set for salary or allowance. |
| `sip_id` | link to `sips`, optional | Set for a SIP instalment. |

**The six types in plain English:**

- `EXPENSE`: money spent. Lowers the account and counts as spending (your share only).
- `INCOME`: money received. Raises the account and counts as income.
- `TRANSFER`: money moved between two of your own accounts, such as paying a card bill or a SIP going from bank to an investment account. Not spending, not income.
- `REFUND`: money back. Raises the account. If linked to an expense, it reduces that expense in reports. If not linked, it is cashback.
- `DEBT`: money that moves between you and a person: lending, borrowing and settle ups. It changes your account balance but is not spending or income. This is a fifth type the README didn't name, because a loan is neither an expense nor income. You will never pick it directly: it is created by the Loan and Settle up screens.
- `ADJUSTMENT`: a **balance fix** (spec 13.2, added in v1.3). When the app's balance for an account doesn't match the real one, you type the real balance and the app adds one of these for the difference, with `direction` `IN` or `OUT`. It changes the account balance and net worth, but is never spending or income. No migration was needed: `type` is plain text in both the phone and cloud tables.

### `transaction_tags`
Which tags are on which transaction. One row per pair.

| Column | Type | Meaning |
|---|---|---|
| `transaction_id` | link to `transactions` | The entry. |
| `tag_id` | link to `tags` | The tag. |

### `transaction_history`
Edit history and undo. Every time an entry is created, edited, deleted or restored, a copy of it is saved here.

| Column | Type | Meaning |
|---|---|---|
| `transaction_id` | link to `transactions` | Which entry changed. |
| `version` | integer | 1 for the first version, then 2, 3 and so on. |
| `action` | text | `CREATE`, `EDIT`, `DELETE` or `RESTORE`. |
| `snapshot` | text (JSON) | The full entry, including its tags and split, as it was **after** this change. Undo puts back the previous version. |

Old history is cleaned up after 90 days (v0.9).

### `recurring_rules`
Rules such as "₹50,000 salary into HDFC on the 1st of every month".

| Column | Type | Meaning |
|---|---|---|
| `name` | text | For example "Salary". |
| `entry` | text (JSON) | The entry to create: type, amount, accounts, category, note and tags. |
| `frequency` | text | `DAILY`, `WEEKLY`, `MONTHLY` or `YEARLY`. |
| `interval` | integer | Every 1, 2, 3… of the frequency. |
| `day_of_month` | integer, optional | For monthly rules. 31 means "last day" in shorter months. |
| `day_of_week` | integer, optional | For weekly rules: the days picked, added up as Monday 1, Tuesday 2, Wednesday 4, Thursday 8, Friday 16, Saturday 32, Sunday 64 (so Monday and Thursday is 9). See D-15. |
| `start_date` | date | First date. |
| `end_date` | date, optional | Last date, or empty for no end. |
| `next_date` | date | The next date an entry is due. |
| `mode` | text | `AUTO` (create the entry by itself) or `REMIND` (notify and let you confirm). |
| `is_paused` | true/false | Paused rules create nothing. |

### `templates`
Quick templates such as "Metro ₹40".

| Column | Type | Meaning |
|---|---|---|
| `name` | text | Button label. |
| `entry` | text (JSON) | The prefilled entry (amount may be left blank). |
| `use_count` | integer | How often it was used, to show favourites first. |
| `sort_order` | integer | Position. |

---

## 5. People, splits and loans

### `people`
Friends and family you split with or lend to.

| Column | Type | Meaning |
|---|---|---|
| `name` | text | Name. |
| `phone` | text, optional | For the WhatsApp reminder, in the form `+919876543210`. |
| `contact_key` | text, optional | Link to the phone contact it was picked from. Phone only, not synced. |
| `note` | text, optional | Anything useful. |
| `is_archived` | true/false | Hidden from pickers. |

You are not in this table. Wherever a person is optional, empty means "you".

### `events`
Groups of splits, such as "Goa trip".

| Column | Type | Meaning |
|---|---|---|
| `name` | text | Event name. |
| `start_date` | date, optional | Start. |
| `end_date` | date, optional | End. |
| `note` | text, optional | Note. |
| `is_archived` | true/false | Finished events can be archived. |

### `splits`
How one bill was split. One row per split bill, linked to its transaction.

| Column | Type | Meaning |
|---|---|---|
| `transaction_id` | link to `transactions` | The bill. Unique. |
| `method` | text | `EQUAL`, `EXACT`, `SHARES` or `PERCENT`. |
| `event_id` | link to `events`, optional | The event it belongs to. |

### `split_shares`
One row per person in a split, including you.

| Column | Type | Meaning |
|---|---|---|
| `split_id` | link to `splits` | The split. |
| `person_id` | link to `people`, optional | Empty means you. |
| `input_value` | integer | What you typed: paise for `EXACT`, number of shares for `SHARES`, basis points for `PERCENT`, ignored for `EQUAL`. Kept so the split can be edited later exactly as entered. |
| `share_paise` | integer | The calculated share. All shares always add up exactly to the bill. When it doesn't divide evenly (₹100 three ways), the spare paise go to the first people in the list, so it is ₹33.34, ₹33.33, ₹33.33. |

### `ledger_entries`
The single "who owes whom" table from the architecture. **Every** split, loan and settle up writes lines here, and a person's balance is simply the sum of their lines.

| Column | Type | Meaning |
|---|---|---|
| `person_id` | link to `people` | The other person. |
| `amount_paise` | integer | **Positive: they owe you. Negative: you owe them.** |
| `kind` | text | `SPLIT`, `LOAN` or `SETTLEMENT`. |
| `date` | date | When it happened. |
| `transaction_id` | link to `transactions`, optional | The bill, loan or settle up payment it came from. |
| `split_id` | link to `splits`, optional | For split lines. |
| `event_id` | link to `events`, optional | Copied from the split, so event totals are quick. |
| `note` | text, optional | Shown in the person's history and the WhatsApp message. |

Only debts between **you** and each person are recorded. Debts between two friends are not tracked (debt simplification is out of scope).

---

## 6. Bills and income

### `subscriptions`

| Column | Type | Meaning |
|---|---|---|
| `name` | text | For example "Netflix". |
| `amount_paise` | integer | Price per cycle. |
| `billing_cycle` | text | `WEEKLY`, `MONTHLY`, `QUARTERLY` or `YEARLY`. |
| `next_due_date` | date | Next renewal. |
| `account_id` | link to `accounts` | The account it is charged to. |
| `category_id` | link to `categories`, optional | Category for the expense. |
| `subcategory_id` | link to `categories`, optional | Subcategory. |
| `auto_create` | true/false | Create the expense on the due date by itself. |
| `reminder_days_before` | integer | Default 2. |
| `is_active` | true/false | Cancelled subscriptions stay for history. |
| `note` | text, optional | Note. |

The monthly total is calculated: weekly × 52 ÷ 12, quarterly ÷ 3, yearly ÷ 12.

### `income_sources`
Named income streams, so each gets its own line in reports.

| Column | Type | Meaning |
|---|---|---|
| `name` | text | Such as "Salary". |
| `kind` | text | `FIXED` (same each time, such as salary) or `VARIABLE` (entered by hand, such as allowance). |
| `expected_amount_paise` | integer, optional | For fixed income. |
| `account_id` | link to `accounts`, optional | Where it usually arrives. |
| `category_id` | link to `categories` | Income category for it. |
| `recurring_rule_id` | link to `recurring_rules`, optional | The salary rule. |

---

## 7. Investments

### `funds`
Mutual funds you hold. Only your funds are kept, not the whole AMFI list.

| Column | Type | Meaning |
|---|---|---|
| `amfi_code` | text | The AMFI scheme code, used to look up the NAV. |
| `name` | text | Fund name. |
| `fund_house` | text, optional | For example "Parag Parikh". |
| `is_elss` | true/false | Tax saving fund. Purchases count towards 80C. |
| `account_id` | link to `accounts`, optional | The investment account the fund sits in (for example "Groww"). Net worth values that account at today's NAV. Added in database version 3 (v0.6, D-21). |

### `nav_history`
One NAV per fund per day, downloaded from AMFI.

| Column | Type | Meaning |
|---|---|---|
| `fund_id` | link to `funds` | The fund. |
| `nav_date` | date | The day. One row per fund per day. |
| `nav_x10000` | integer | NAV × 10,000. |

This is public data, so it is **phone only** and not synced. It can always be downloaded again.

### `sips`
A SIP schedule.

| Column | Type | Meaning |
|---|---|---|
| `name` | text | For example "Monthly index SIP". |
| `day_of_month` | integer | Debit day. |
| `account_id` | link to `accounts` | The account it is paid from. |
| `investment_account_id` | link to `accounts`, optional | The `INVESTMENT` account it goes to. |
| `mode` | text | `AUTO` (create the entry) or `REMIND`. |
| `start_date` | date | First instalment. |
| `end_date` | date, optional | Last instalment. |
| `next_date` | date | Next instalment. |
| `status` | text | `ACTIVE`, `PAUSED` or `STOPPED`. |

The amount and the funds are not here, because they change over time. They live in the next two tables.

### `sip_versions`
The SIP's history. Every change of amount or fund split adds a new version. The current SIP is the latest version.

| Column | Type | Meaning |
|---|---|---|
| `sip_id` | link to `sips` | The SIP. |
| `effective_from` | date | When this version starts. |
| `total_amount_paise` | integer | Total monthly amount from that date. |
| `note` | text, optional | For example "Step up after appraisal". |

### `sip_version_funds`
How one version's amount is split across funds.

| Column | Type | Meaning |
|---|---|---|
| `sip_version_id` | link to `sip_versions` | The version. |
| `fund_id` | link to `funds` | The fund. |
| `amount_paise` | integer | Amount going to this fund. All of a version's rows add up to its total. |

### `fund_transactions`
Units you actually bought (or sold). Current value is units × latest NAV.

| Column | Type | Meaning |
|---|---|---|
| `fund_id` | link to `funds` | The fund. |
| `transaction_id` | link to `transactions`, optional | The payment it came from (usually a SIP transfer). |
| `sip_id` | link to `sips`, optional | The SIP, if any. |
| `kind` | text | `BUY` or `SELL`. |
| `date` | date | Date of the NAV used. |
| `amount_paise` | integer | Money invested or taken out. |
| `units_x10000` | integer | Units × 10,000. Entered from your statement, or worked out from the NAV. |
| `nav_x10000` | integer | NAV used. |

---

## 8. Planning

### `budgets`

| Column | Type | Meaning |
|---|---|---|
| `category_id` | link to `categories`, optional | The category. Empty means an overall monthly budget. |
| `amount_paise` | integer | Monthly limit. |
| `effective_from` | month (`2026-12`) | First month this limit applies. A new limit adds a new row, so past months keep their old limit. |
| `alert_points` | text | When it warns you, as percents such as `80,100` (the default) or `50,75,90`. Empty means no alerts. Added in database version 4 (v1.0, D-52). From v1.1 any whole percent from 1 to 500 is allowed, up to 10 per budget (spec 11.1). |
| `carry_over` | integer | `1` when what's left this month carries into next month, and an overspend is taken off; `0` (the default) when not. Saved per row, so turning it off changes this month on and leaves past months alone. The carry itself is never stored: it is worked out from past months. Added in database version 5 (v1.4, D-68). |

### `budget_alerts`
Remembers which alerts were already sent, so each fires only once a month.

| Column | Type | Meaning |
|---|---|---|
| `budget_id` | link to `budgets` | The budget. |
| `month` | month (`2026-12`) | The month. |
| `level` | integer | The alert point that was reached: `50`, `75`, `80`, `90` or `100`. |
| `sent_at` | integer | When it was sent. |

### `savings_goals`

| Column | Type | Meaning |
|---|---|---|
| `name` | text | For example "New laptop". |
| `target_paise` | integer | Target amount. |
| `target_date` | date, optional | When you want it by. |
| `monthly_plan_paise` | integer, optional | How much you plan to set aside each month. Safe to spend subtracts it. |
| `icon` | text | Icon. |
| `color` | text | Colour. |
| `status` | text | `ACTIVE`, `DONE` or `CANCELLED`. |

### `goal_contributions`
Money set aside for (or taken back from) a goal. Progress is the sum.

| Column | Type | Meaning |
|---|---|---|
| `goal_id` | link to `savings_goals` | The goal. |
| `amount_paise` | integer | Positive to add, negative to take back. |
| `date` | date | When. |
| `note` | text, optional | Note. |

"Safe to spend" and "upcoming bills" have no tables of their own. They are calculated from accounts, cards, subscriptions, SIPs, recurring rules and goals.

---

## 9. Reports and AI

### `net_worth_snapshots`
One row per month end, so net worth month over month stays fast and fixed even after old NAVs or trash are cleaned up.

| Column | Type | Meaning |
|---|---|---|
| `month` | month (`2026-12`) | The month. Unique. |
| `cash_and_bank_paise` | integer | Cash, bank and UPI accounts. |
| `investments_paise` | integer | Investment value. |
| `card_dues_paise` | integer | Money owed on cards. |
| `owed_to_you_paise` | integer | People owe you. |
| `you_owe_paise` | integer | You owe people. |
| `net_worth_paise` | integer | The total. |

### `ai_reports`
Saved AI spending reports.

| Column | Type | Meaning |
|---|---|---|
| `kind` | text | `MONTHLY` or `ON_DEMAND`. |
| `period_start` | date | Start of the period. |
| `period_end` | date | End of the period. |
| `content` | text | The report (Markdown). |
| `model` | text | Which AI wrote it (Gemini or Groq). |

### `ai_chat_messages`

| Column | Type | Meaning |
|---|---|---|
| `conversation_id` | text | Groups the messages of one chat. |
| `role` | text | `USER` or `AI`. |
| `content` | text | The message. |

---

## 10. App settings, reminders and sync

### `settings`
Simple name and value pairs, such as `daily_reminder_1_time = 13:30`. The full list, with defaults, is `SettingsStore.Key` in `core:database`. One example: `home_layout` (synced) holds your Home cards, their order and their fields as one line of text (spec 11.2, D-56).

Added in v1.2, all on this phone only (`DEVICE`), with no new table or column, so the database stays at version 4:

| Setting | Default | Meaning |
|---|---|---|
| `haptics` | `true` | Small vibrations on save, wheels, dragging and chips (spec 12.1). |
| `widget_templates` | empty | The templates shown as widget buttons, in order, at most 4 (spec 12.4). |
| `widget_last_added` | empty | The widget's "Added Chai ₹20 at 4:15 PM" line and the entry it opens (spec 12.4). |

Added in v1.4, the same on every phone (`SYNCED`):

| Setting | Default | Meaning |
|---|---|---|
| `chase_reminders` | empty | The day to remind you to chase each person who owes you, as `personId=2026-12-19;…`, one per person (spec 14.4). Dropped when they settle up, are archived or removed. |

Added in v1.3, also on this phone only (`DEVICE`):

| Setting | Default | Meaning |
|---|---|---|
| `running_ahead_closed` | empty | The day and category whose "running ahead" line you closed, so it stays away until tomorrow (spec 13.5). |
| `weekly_recap_on` | `true` | The Sunday evening recap (spec 13.6). |
| `weekly_recap_time` | `19:00` | When it comes on Sunday. |
| `weekly_recap_last_day` | empty | The Sunday it last showed, so it shows once. |
| `catch_up_checked` | empty | Recent days marked "All done" or answered "Nothing to add" on a daily reminder, so they aren't shown as missed (spec 13.7). Only the last 7 days are kept. |

Added in v1.5, on this phone only (`DEVICE`): `safe_to_spend_accounts` (default empty = All accounts), the ids of the accounts Safe to spend counts on Home and Entries, comma separated (spec 15.1, D-73).

Added in v1.7, with no new table or column (still version 5):

| Setting | Scope | Default | Meaning |
|---|---|---|---|
| `streak_nothing_days` | `SYNCED` | empty | The days you tapped "Nothing to add" on a daily reminder, as `2026-12-20,2026-12-21`, for the logging streak (spec 17.9). The last 400 days are kept. |
| `theme_accent` | `DEVICE` | `ocean` | One more value, `wallpaper`: colours from the phone's wallpaper on Android 12 and later (spec 17.6). Older phones fall back to Ocean. |
| `home_layout` | `SYNCED` | | One more field, `showStreak` (default on): the streak line under Latest (spec 17.9). |

Added in v1.8, with no new table or column (still version 5):

| Setting | Scope | Default | Meaning |
|---|---|---|---|
| `month_start_day` | `SYNCED` | `1` | The day each month begins, 1 to 28 (spec 18.1). A month starting on the 2nd to the 15th is named after the month it starts in; the 16th to the 28th, after the month it ends in. |
| `year_review_hidden` | `DEVICE` | empty | The year whose "in review is ready" line was closed on Home (spec 18.5). |

Bank charges (spec 18.4) use an ordinary tag called "Bank charge" in `tags` and `transaction_tags`.

Transfers to send back (spec 21.2, v1.11) use an ordinary tag called "Send back" in the same way, and it is the only tag the transfer form keeps. A transfer that sends money back points to the first one through `refund_of_id`. `home_layout` gets one more card, `sendback`, shown by default. No new table or column (still version 5).

Added in v1.9, with no new table or column (still version 5):

| Setting | Scope | Default | Meaning |
|---|---|---|---|
| `partner_shares` | `SYNCED` | empty | What your partner can see (spec 19.2), as `a=<account ids>;b=<budget keys>;notes=0`. A budget key is its category id, or `all` for the overall budget. |
| `partner_my_name` | `SYNCED` | empty | The name your partner sees. Empty means the part of your email before the @. |
| `partner_link` | `DEVICE` | empty | Who you're linked with: their cloud id, name and when, as `id|name|millis`. A copy of the cloud's `partners` row. |
| `partner_invite` | `DEVICE` | empty | Your open invite code and when it stops working. |

Added in v1.10 (still version 5): `theme_own_colour` (`SYNCED`, default `200,70`): your own colour theme as "hue,strength" (spec 20.1). `theme_accent` gets one more value, `custom`, to use it.

Your partner's shared copy is kept in the app's private file `partner_view.json`, never in a table (spec 19.3).

| Column | Type | Meaning |
|---|---|---|
| `key` | text | The setting's name. Unique. |
| `value` | text | Its value. |
| `scope` | text | `SYNCED` (the same on every phone) or `DEVICE` (this phone only, such as the theme, the cloud sign-in and the developer switch). Device settings never leave the phone. |

### `reminders`
Every scheduled notification: card dues, subscriptions, SIPs, recurring entries that need confirming, and the daily log reminder.

| Column | Type | Meaning |
|---|---|---|
| `kind` | text | `CARD_DUE`, `SUBSCRIPTION`, `SIP`, `RECURRING`, `DAILY_LOG`, `BUDGET` or `PERSON_CHASE` (v1.4: "chase Rahul" on its day, spec 14.4). |
| `ref_id` | text, optional | The card, subscription, SIP or rule it is about. |
| `next_fire_at` | integer | When it will next notify. |
| `last_fired_at` | integer, optional | When it last notified. |
| `is_enabled` | true/false | Turned on or off. |

### `sync_state` (phone only)
Remembers how far sync has got for each table. No shared columns.

| Column | Type | Meaning |
|---|---|---|
| `table_name` | text | The table. Unique. |
| `last_pulled_at` | integer | Newest cloud change already downloaded. |
| `last_pushed_at` | integer | Last successful upload. |

### `sync_tombstones` (phone only)
"Permanent delete" really removes a row from the phone. This table remembers the removal until the cloud has been told, so the row doesn't come back on the next sync.

| Column | Type | Meaning |
|---|---|---|
| `table_name` | text | The table. |
| `row_id` | text | The removed row's id. |
| `purged_at` | integer | When it was removed. |

---

## 11. Indexes

An index lets the database jump straight to matching rows, like a book's index.

| Table | Indexed on | Why |
|---|---|---|
| `transactions` | `date` | Every list and report filters by date. |
| `transactions` | `account_id`, `date` | Account balances and card cycles. |
| `transactions` | `to_account_id` | Transfers into an account. |
| `transactions` | `category_id`, `date` | Category reports and budgets. |
| `transactions` | `subcategory_id` | Subcategory reports. |
| `transactions` | `refund_of_id` | Finding refunds for an expense. |
| `transactions` | `type`, `date` | Income vs expense reports. |
| `transactions` | `person_id`, `paid_by_person_id` | Person filters. |
| `transaction_tags` | `transaction_id` + `tag_id` (unique), `tag_id` | Tag filters and 80C. |
| `transaction_history` | `transaction_id`, `version` | Showing an entry's history. |
| `ledger_entries` | `person_id`, `date` | Per person balance. |
| `ledger_entries` | `event_id` | Event totals. |
| `split_shares` | `split_id` | Loading a split. |
| `nav_history` | `fund_id` + `nav_date` (unique) | Latest NAV lookup. |
| `fund_transactions` | `fund_id` | Holdings per fund. |
| `sip_versions` | `sip_id`, `effective_from` | Current version of a SIP. |
| `budget_alerts` | `budget_id` + `month` + `level` (unique) | Fire each alert once. |
| Every synced table | `sync_status` | Finding changes to upload. |

Text search (README section 2, spec 2.12) uses a full text index on transaction notes, built with SQLite's FTS feature in v0.2 (database version 2, decision D-14). The index is the table `transactions_fts`. Room keeps it in step with `transactions` automatically, and it lives only on the phone: it has no shared columns and is never synced. Category, subcategory, account and tag names are short lists, so search matches them directly instead of indexing them.

---

## 12. The cloud copy (Supabase)

Supabase runs **Postgres**, a bigger cousin of the phone's SQLite. The cloud has the same tables with the same columns and the same kinds of values as the phone (D-24), so sync copies rows without converting them:

| On the phone | In the cloud |
|---|---|
| `id` as text | text (starter rows such as `cat_salary` have fixed ids, so ids aren't all UUIDs) |
| `user_id` as text | `uuid`, the Supabase login (`auth.users`), filled in automatically |
| Moments as milliseconds | `bigint` milliseconds, the same |
| Dates and times of day as text | text, the same |
| Whole numbers, money and true/false (0 or 1) | `bigint` |
| JSON as text | text, the same |
| `sync_status` column | Not present |
| Not present | `server_updated_at`: when Supabase last saved the row, in milliseconds by its own clock |
| `nav_history`, `sync_state`, `sync_tombstones`, `transactions_fts` | Not present (phone only) |
| `settings` rows with scope `DEVICE` | Never uploaded |
| `people.contact_key` | Not present (phone only) |

The key of every cloud table is `user_id` + `id`, so two accounts can both have a `cat_salary` row.

**Row Level Security** is switched on for every cloud table, with one rule: a signed in user can read and write a row only when its `user_id` is their own. Another account can't see, change or even count your rows.

**Newest edit wins.** A rule on every cloud table (`keep_newest`) ignores an upload whose `updated_at` is older than the cloud row's, and stamps `server_updated_at` on every save.

**No foreign keys** in the cloud, so rows can arrive in any order. The phone checks links as before.

Every cloud table also gets an index on `user_id` + `server_updated_at`, which is what sync uses to ask "what changed since last time?". Using Supabase's clock means a wrong phone clock can't make sync miss a change.

**Cloud-only tables (v1.9, Partner mode).** Two tables exist only in the cloud and never sync (`CloudTables.CLOUD_ONLY_TABLES`):

| Table | What it holds | Who can see it |
|---|---|---|
| `partners` | One row per link: `owner_id`, `owner_name`, the invite `code` and `code_expires_at` (24 hours), `partner_id`, `partner_name`, `linked_at`, `ended_at` | Only the two people in it, read-only. Changed only by the functions `create_partner_code`, `link_partner` and `end_partner` |
| `partner_snapshots` | `owner_id`, `body` (the shared copy as JSON), `updated_at` | Written by its owner; read by the person linked to them |

The cloud tables are written in `supabase/migrations/0001_cloud_tables.sql` (v0.7) and run once in Supabase's SQL editor (`docs/CLOUD-SETUP.md`). Each later phone database change adds a numbered cloud migration too: the test `CloudSchemaTest` fails the build if a phone table or column is missing from the cloud files.

---

## 13. Worked examples

**1. A ₹1,200 dinner you paid by card, split equally with Rahul and Priya.**
- `transactions`: `EXPENSE`, amount 120000, my share 40000, account = card.
- `splits`: method `EQUAL`.
- `split_shares`: you 40000, Rahul 40000, Priya 40000.
- `ledger_entries`: Rahul +40000, Priya +40000 (they owe you).
- Result: the card goes down ₹1,200, your food spending goes up ₹400 only.

**2. Rahul paid ₹900 for a cab, your share is ₹300.**
- `transactions`: `EXPENSE`, amount 90000, my share 30000, no account, paid by Rahul.
- `ledger_entries`: Rahul −30000 (you owe him).
- Rahul's balance is now +40000 − 30000 = +₹100 in your favour.

**3. Rahul pays you back ₹100 on UPI.**
- `transactions`: `DEBT`, direction `IN`, ₹100 into the UPI account, person Rahul.
- `ledger_entries`: Rahul −10000, kind `SETTLEMENT`. His balance is now ₹0.

**4. You lend Priya ₹2,000 in cash.**
- `transactions`: `DEBT`, direction `OUT`, from cash, person Priya.
- `ledger_entries`: Priya +200000, kind `LOAN`.

**5. A ₹499 refund on a ₹1,999 Amazon order.**
- `transactions`: `REFUND`, amount 49900, linked by `refund_of_id` to the original expense. Shopping spending shows ₹1,500.

**6. A ₹5,000 SIP split ₹3,000 and ₹2,000 across two funds.**
- `sips` with one `sip_versions` row (₹5,000) and two `sip_version_funds` rows.
- Each month: a `TRANSFER` from bank to the investment account, plus two `fund_transactions` rows with the units bought.
- Raising it to ₹6,000 in April adds a new version. The old one stays as history.

---

## 14. Which release uses which table

All tables are **created** in v0.1. This is when each one starts being **used**.

| Release | Tables put to use |
|---|---|
| v0.1 | `settings` |
| v0.2 | `accounts`, `categories`, `tags`, `transactions`, `transaction_tags`, `transaction_history`, `recurring_rules`, `templates`, `sync_tombstones` (for permanent delete) |
| v0.3 | `people`, `events`, `splits`, `split_shares`, `ledger_entries` |
| v0.4 | `credit_cards`, `subscriptions`, `income_sources`, `reminders` |
| v0.5 | `net_worth_snapshots` |
| v0.6 | `funds`, `nav_history`, `sips`, `sip_versions`, `sip_version_funds`, `fund_transactions`, `budgets`, `budget_alerts`, `savings_goals`, `goal_contributions` |
| v0.7 | `sync_state`, and the cloud tables are created |
| v0.8 | `ai_reports`, `ai_chat_messages` |
| v1.0 | `budgets.alert_points` (database version 4) |
| v1.4 | `budgets.carry_over` (database version 5) |

---

## 15. Changing the database later

- The database starts at **version 1** in v0.1.
- Any later change is a numbered **migration** that only adds (a new table or a new optional column).
- Room saves each version's layout as a file in Git, and an automatic test upgrades every old version to the newest one and checks the data survives.
- The setting that wipes data when a migration is missing is never used.
- Renames and removals follow the safe "expand and contract" steps in `ARCHITECTURE.md` section 5.
- Every change updates this file and gets an entry in `DECISIONS.md`.
