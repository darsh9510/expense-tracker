package com.darsh.expensetracker.core.database.testdata

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteStatement
import com.darsh.expensetracker.core.common.AppInfo
import java.time.LocalDate
import java.time.YearMonth
import kotlin.random.Random

/**
 * Ten years of made-up data for the speed tests and the "Use test data" switch (spec 9.5): about 40,000 entries,
 * 30 categories with subcategories, 8 accounts (3 credit cards), 1,500 split bills with 15 people, 200 loans and
 * settle ups, 10 SIPs with daily NAVs, 12 subscriptions, budgets and goals. The same every run (fixed seed).
 * It writes straight into the tables and is only ever used on an empty test database, never your own.
 */
object TenYears {
    const val SEED = 20261211

    /** How many of each thing it makes, so tests can check. */
    data class Made(val entries: Int, val splits: Int, val debts: Int, val people: Int, val navs: Int)

    fun fill(db: SupportSQLiteDatabase, today: LocalDate, seed: Int = SEED, progress: (String) -> Unit = {}): Made {
        val w = Writer(db)
        val r = Random(seed)
        val start = today.minusYears(10).withDayOfMonth(1)
        var entries = 0
        var splits = 0
        var debts = 0
        db.beginTransaction()
        try {
            progress("Accounts and categories")
            ACCOUNTS.forEachIndexed { i, (id, name, type) ->
                w.insert("accounts", "id" to id, "name" to name, "type" to type, "icon" to ICON[type], "color" to COLORS[i % COLORS.size],
                    "opening_balance_paise" to if (type == "CREDIT_CARD") 0L else 50_000_00L, "opening_date" to start.toString(),
                    "include_in_net_worth" to 1, "is_archived" to 0, "sort_order" to i)
                if (type == "CREDIT_CARD") {
                    w.insert("credit_cards", "id" to "cc_$id", "account_id" to id, "statement_day" to 5 + i, "due_day" to 25, "credit_limit_paise" to 2_00_000_00L,
                        "reminder_days_before" to 3)
                }
            }
            var order = 0
            CATEGORIES.forEach { c ->
                w.insert("categories", "id" to c.id, "name" to c.name, "kind" to c.kind, "parent_id" to null, "icon" to c.icon,
                    "color" to COLORS[order % COLORS.size], "is_archived" to 0, "sort_order" to order++)
                c.subs.forEachIndexed { i, s ->
                    w.insert("categories", "id" to "${c.id}_$i", "name" to s, "kind" to c.kind, "parent_id" to c.id, "icon" to c.icon,
                        "color" to COLORS[order % COLORS.size], "is_archived" to 0, "sort_order" to i)
                }
            }
            PEOPLE.forEachIndexed { i, name ->
                w.insert("people", "id" to "p_$i", "name" to name, "phone" to null, "contact_key" to null, "note" to null, "is_archived" to 0)
            }
            listOf("Goa trip", "Manali trip", "Flat party", "Office offsite", "Wedding in Pune").forEachIndexed { i, name ->
                val d = start.plusYears(i * 2L).plusMonths(3)
                w.insert("events", "id" to "ev_$i", "name" to name, "start_date" to d.toString(), "end_date" to d.plusDays(4).toString(), "note" to null, "is_archived" to 0)
            }

            progress("Ten years of entries")
            val spend = CATEGORIES.filter { it.kind == "EXPENSE" && it.id != "cat_rent" }
            var day = start
            var n = 0
            while (!day.isAfter(today)) {
                val date = day.toString()
                // Salary on the 1st, rent on the 2nd, a card bill on the 20th.
                if (day.dayOfMonth == 1) entry(w, "t${n++}", "INCOME", 85_000_00L + (day.year - start.year) * 6_000_00L, date, "acc_hdfc", "cat_salary", "cat_salary_0", "Salary")
                if (day.dayOfMonth == 2) entry(w, "t${n++}", "EXPENSE", 22_000_00L, date, "acc_hdfc", "cat_rent", "cat_rent_0", "Rent")
                if (day.dayOfMonth == 20) {
                    w.insert("transactions", *base("t${n++}", "TRANSFER", 25_000_00L, date, "acc_hdfc", "Card bill"), "to_account_id" to "acc_card1")
                }
                // About ten everyday spends.
                repeat(7 + r.nextInt(6)) {
                    val c = spend[r.nextInt(spend.size)]
                    val sub = r.nextInt(c.subs.size)
                    val paise = (c.low + r.nextLong(c.high - c.low)) / 100 * 100
                    val account = SPEND_ACCOUNTS[r.nextInt(SPEND_ACCOUNTS.size)]
                    val note = c.notes[r.nextInt(c.notes.size)]
                    val id = "t${n++}"
                    // Roughly one in seven bills is shared with friends until there are 1,500.
                    if (splits < 1_500 && c.shareable && r.nextInt(7) == 0) {
                        val people = (0 until 1 + r.nextInt(4)).map { "p_${r.nextInt(PEOPLE.size)}" }.distinct()
                        val each = paise / (people.size + 1)
                        val mine = paise - each * people.size
                        entry(w, id, "EXPENSE", paise, date, account, c.id, "${c.id}_$sub", note, myShare = mine)
                        val split = "s$id"
                        val event = if (r.nextInt(10) == 0) "ev_${r.nextInt(5)}" else null
                        w.insert("splits", "id" to split, "transaction_id" to id, "method" to "EQUAL", "event_id" to event)
                        w.insert("split_shares", "id" to "${split}_me", "split_id" to split, "person_id" to null, "input_value" to 1L, "share_paise" to mine)
                        people.forEach { p ->
                            w.insert("split_shares", "id" to "${split}_$p", "split_id" to split, "person_id" to p, "input_value" to 1L, "share_paise" to each)
                            w.insert("ledger_entries", "id" to "l${split}_$p", "person_id" to p, "amount_paise" to each, "kind" to "SPLIT", "date" to date,
                                "transaction_id" to id, "split_id" to split, "event_id" to event, "note" to null)
                        }
                        splits++
                    } else {
                        entry(w, id, "EXPENSE", paise, date, account, c.id, "${c.id}_$sub", note)
                    }
                }
                // A loan or a settle up about every 18 days, 200 in all.
                if (debts < 200 && r.nextInt(18) == 0) {
                    val p = "p_${r.nextInt(PEOPLE.size)}"
                    val lend = r.nextBoolean()
                    val paise = (5 + r.nextInt(60)) * 100_00L
                    val id = "t${n++}"
                    w.insert("transactions", *base(id, "DEBT", paise, date, "acc_hdfc", if (lend) "Loan" else "Paid me back"),
                        "direction" to if (lend) "OUT" else "IN", "person_id" to p)
                    w.insert("ledger_entries", "id" to "l$id", "person_id" to p, "amount_paise" to if (lend) paise else -paise,
                        "kind" to if (lend) "LOAN" else "SETTLEMENT", "date" to date, "transaction_id" to id, "split_id" to null, "event_id" to null, "note" to null)
                    debts++
                }
                day = day.plusDays(1)
            }
            entries = n

            progress("Funds, NAVs and SIPs")
            var navs = 0
            (0 until 10).forEach { f ->
                w.insert("funds", "id" to "f_$f", "amfi_code" to "${100_000 + f}", "name" to FUNDS[f], "fund_house" to null, "is_elss" to if (f < 2) 1 else 0,
                    "account_id" to "acc_inv")
                var nav = (10 + r.nextInt(40)) * 10_000L
                var d = start
                while (!d.isAfter(today)) {
                    nav = maxOf(1_0000L, nav + nav * (r.nextInt(41) - 19) / 10_000)
                    w.insert("nav_history", "id" to "n_${f}_$d", "fund_id" to "f_$f", "nav_date" to d.toString(), "nav_x10000" to nav)
                    navs++
                    d = d.plusDays(1)
                }
                w.insert("sips", "id" to "sip_$f", "name" to FUNDS[f], "day_of_month" to 5 + f, "account_id" to "acc_hdfc", "investment_account_id" to "acc_inv",
                    "mode" to "REMIND", "start_date" to start.toString(), "end_date" to null, "next_date" to today.plusMonths(1).withDayOfMonth(5 + f).toString(),
                    "status" to "ACTIVE")
                w.insert("sip_versions", "id" to "sv_$f", "sip_id" to "sip_$f", "effective_from" to start.toString(), "total_amount_paise" to 2_000_00L, "note" to null)
                w.insert("sip_version_funds", "id" to "svf_$f", "sip_version_id" to "sv_$f", "fund_id" to "f_$f", "amount_paise" to 2_000_00L)
            }
            var month = YearMonth.from(start)
            while (!month.isAfter(YearMonth.from(today))) {
                (0 until 10).forEach { f ->
                    val date = month.atDay(5 + f).takeIf { !it.isAfter(today) } ?: return@forEach
                    val id = "t${n++}"
                    w.insert("transactions", *base(id, "TRANSFER", 2_000_00L, date.toString(), "acc_hdfc", FUNDS[f]), "to_account_id" to "acc_inv", "sip_id" to "sip_$f")
                    w.insert("fund_transactions", "id" to "ft$id", "fund_id" to "f_$f", "transaction_id" to id, "sip_id" to "sip_$f", "kind" to "BUY",
                        "date" to date.toString(), "amount_paise" to 2_000_00L, "units_x10000" to 2_000_00L * 100, "nav_x10000" to 20_0000L)
                }
                month = month.plusMonths(1)
            }
            entries = n

            progress("Subscriptions, budgets and goals")
            SUBSCRIPTIONS.forEachIndexed { i, (name, paise) ->
                w.insert("subscriptions", "id" to "sub_$i", "name" to name, "amount_paise" to paise, "billing_cycle" to "MONTHLY",
                    "next_due_date" to today.plusDays(3L + i * 2).toString(), "account_id" to "acc_card1", "category_id" to "cat_fun", "subcategory_id" to null,
                    "auto_create" to 0, "reminder_days_before" to 1, "is_active" to 1, "note" to null)
            }
            spend.take(8).forEachIndexed { i, c ->
                w.insert("budgets", "id" to "b_$i", "category_id" to c.id, "amount_paise" to (c.high * 20), "effective_from" to start.toString())
            }
            listOf("Emergency fund" to 3_00_000_00L, "New phone" to 80_000_00L, "Europe trip" to 4_00_000_00L).forEachIndexed { i, (name, target) ->
                w.insert("savings_goals", "id" to "g_$i", "name" to name, "target_paise" to target, "target_date" to today.plusYears(1).toString(),
                    "monthly_plan_paise" to target / 24, "icon" to "Savings", "color" to COLORS[i], "status" to "ACTIVE")
            }
            // Skip the first-start questions: the welcome, and the starter Cash account (spec 9.8).
            listOf("welcome_done" to "true", "starter_cash_done" to "true", "default_account_id" to "acc_hdfc").forEach { (key, value) ->
                w.insert("settings", "id" to "set_$key", "key" to key, "value" to value, "scope" to "DEVICE")
            }
            db.setTransactionSuccessful()
            return Made(entries, splits, debts, PEOPLE.size, navs)
        } finally {
            db.endTransaction()
        }
    }

    private fun base(id: String, type: String, paise: Long, date: String, account: String, note: String) = arrayOf<Pair<String, Any?>>(
        "id" to id, "type" to type, "amount_paise" to paise, "my_share_paise" to paise, "date" to date, "time" to null,
        "account_id" to account, "note" to note,
    )

    private fun entry(w: Writer, id: String, type: String, paise: Long, date: String, account: String, category: String, sub: String?, note: String, myShare: Long = paise) =
        w.insert("transactions", *base(id, type, paise, date, account, note), "my_share_paise" to myShare, "category_id" to category, "subcategory_id" to sub)

    /** Inserts rows with the shared columns filled in (docs/DATABASE.md section 1), marked as already synced. */
    private class Writer(private val db: SupportSQLiteDatabase) {
        private val columns = mutableMapOf<String, Set<String>>()
        private val statements = mutableMapOf<String, SupportSQLiteStatement>()

        fun insert(table: String, vararg values: Pair<String, Any?>) {
            val cols = columns.getOrPut(table) { db.query("PRAGMA table_info(`$table`)").use { c -> buildSet { while (c.moveToNext()) add(c.getString(1)) } } }
            val row = LinkedHashMap<String, Any?>()
            if ("user_id" in cols) row["user_id"] = AppInfo.LOCAL_USER_ID
            if ("created_at" in cols) row["created_at"] = 1L
            if ("updated_at" in cols) row["updated_at"] = 1L
            if ("is_deleted" in cols) row["is_deleted"] = 0
            if ("sync_status" in cols) row["sync_status"] = "SYNCED"
            values.forEach { (k, v) -> row[k] = v }
            val sql = "INSERT OR REPLACE INTO `$table` (${row.keys.joinToString { "`$it`" }}) VALUES (${row.keys.joinToString { "?" }})"
            val s = statements.getOrPut(sql) { db.compileStatement(sql) }
            s.clearBindings()
            row.values.forEachIndexed { i, v ->
                when (v) {
                    null -> s.bindNull(i + 1)
                    is String -> s.bindString(i + 1, v)
                    is Long -> s.bindLong(i + 1, v)
                    is Int -> s.bindLong(i + 1, v.toLong())
                    else -> s.bindString(i + 1, v.toString())
                }
            }
            s.executeInsert()
        }
    }

    private data class Cat(
        val id: String, val name: String, val kind: String, val icon: String, val subs: List<String>,
        val low: Long = 50_00, val high: Long = 500_00, val notes: List<String> = listOf(name), val shareable: Boolean = false,
    )

    private val CATEGORIES = listOf(
        Cat("cat_salary", "Salary", "INCOME", "Salary", listOf("Monthly pay", "Bonus")),
        Cat("cat_interest", "Interest", "INCOME", "Savings", listOf("Savings interest", "FD interest")),
        Cat("cat_rent", "Rent", "EXPENSE", "Home", listOf("Flat rent", "Maintenance")),
        Cat("cat_food", "Food", "EXPENSE", "Food", listOf("Groceries", "Eating out", "Snacks", "Coffee"), 40_00, 900_00,
            listOf("Lunch", "Dinner at Toit", "Groceries from DMart", "Coffee", "Swiggy order", "Zomato order", "Breakfast", "Snacks"), shareable = true),
        Cat("cat_transport", "Transport", "EXPENSE", "Car", listOf("Cab", "Auto", "Fuel", "Metro"), 30_00, 700_00,
            listOf("Uber to office", "Auto", "Fuel", "Metro card", "Ola"), shareable = true),
        Cat("cat_shopping", "Shopping", "EXPENSE", "Shopping", listOf("Clothes", "Electronics", "Home"), 200_00, 4_000_00,
            listOf("Amazon order", "Shoes", "T-shirt", "Headphones", "Kitchen things")),
        Cat("cat_fun", "Entertainment", "EXPENSE", "Movie", listOf("Movies", "Subscriptions", "Games"), 100_00, 1_200_00,
            listOf("Movie tickets", "Netflix", "Concert", "Bowling"), shareable = true),
        Cat("cat_bills", "Bills", "EXPENSE", "Bill", listOf("Electricity", "Mobile", "Internet", "Water"), 200_00, 2_500_00,
            listOf("Electricity bill", "Mobile recharge", "Broadband", "Water bill")),
        Cat("cat_health", "Health", "EXPENSE", "Health", listOf("Medicines", "Doctor", "Gym"), 100_00, 2_000_00, listOf("Medicines", "Doctor visit", "Gym fees")),
        Cat("cat_travel", "Travel", "EXPENSE", "Flight", listOf("Flights", "Hotels", "Trains"), 500_00, 8_000_00,
            listOf("Flight to Delhi", "Hotel", "Train tickets"), shareable = true),
        Cat("cat_personal", "Personal care", "EXPENSE", "Person", listOf("Haircut", "Grooming"), 100_00, 800_00, listOf("Haircut", "Salon")),
        Cat("cat_gifts", "Gifts", "EXPENSE", "Gift", listOf("Birthdays", "Festivals"), 300_00, 3_000_00, listOf("Birthday gift", "Diwali gifts")),
        Cat("cat_education", "Education", "EXPENSE", "School", listOf("Books", "Courses"), 200_00, 3_000_00, listOf("Books", "Online course")),
        Cat("cat_home", "Household", "EXPENSE", "Home", listOf("Cleaning", "Repairs", "Furniture"), 100_00, 2_500_00, listOf("Maid", "Plumber", "Cleaning things")),
        Cat("cat_pets", "Pets", "EXPENSE", "Pets", listOf("Food", "Vet"), 200_00, 1_500_00, listOf("Dog food", "Vet visit")),
    )

    private val ACCOUNTS = listOf(
        Triple("acc_cash", "Cash", "CASH"), Triple("acc_hdfc", "HDFC Savings", "BANK"), Triple("acc_sbi", "SBI Savings", "BANK"),
        Triple("acc_gpay", "GPay", "UPI_WALLET"), Triple("acc_card1", "HDFC Regalia", "CREDIT_CARD"), Triple("acc_card2", "Amazon Pay ICICI", "CREDIT_CARD"),
        Triple("acc_card3", "SBI SimplyClick", "CREDIT_CARD"), Triple("acc_inv", "Mutual funds", "INVESTMENT"),
    )
    private val SPEND_ACCOUNTS = listOf("acc_cash", "acc_hdfc", "acc_gpay", "acc_gpay", "acc_card1", "acc_card2", "acc_card3")
    private val ICON = mapOf("CASH" to "Cash", "BANK" to "Bank", "UPI_WALLET" to "Wallet", "CREDIT_CARD" to "Card", "INVESTMENT" to "Investment")
    private val COLORS = listOf("#2E7D32", "#1565C0", "#00838F", "#6A1B9A", "#C62828", "#EF6C00", "#4E342E", "#37474F")
    private val PEOPLE = listOf("Rahul", "Priya", "Amit", "Sneha", "Vedant", "Yash", "Om", "Yatharth", "Neha", "Karan", "Isha", "Rohan", "Anjali", "Dev", "Meera")
    private val FUNDS = listOf(
        "Axis ELSS Tax Saver", "Mirae Asset Tax Saver", "Parag Parikh Flexi Cap", "UTI Nifty 50 Index", "HDFC Mid-Cap Opportunities",
        "SBI Small Cap", "ICICI Pru Bluechip", "Kotak Emerging Equity", "Nippon India Liquid", "Quant Active",
    )
    private val SUBSCRIPTIONS = listOf(
        "Netflix" to 649_00L, "Spotify" to 119_00L, "YouTube Premium" to 129_00L, "Amazon Prime" to 299_00L, "Hotstar" to 299_00L,
        "iCloud" to 75_00L, "Gym" to 1_500_00L, "Swiggy One" to 99_00L, "Notion" to 800_00L, "ChatGPT" to 1_999_00L, "Kindle" to 169_00L, "Times Prime" to 99_00L,
    )
}
