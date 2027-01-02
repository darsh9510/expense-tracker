package com.darsh.expensetracker.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import com.darsh.expensetracker.core.database.entity.TransactionEntity

/** Reads and writes the `transactions` table. Grows with each v0.2 feature. */
/** The columns of an entry row in a list (EntryListRow), for the account page queries (spec 13.1). */
private const val ROW_COLUMNS = """
        SELECT t.id, t.type, t.amount_paise AS amountPaise, t.my_share_paise AS mySharePaise, t.date, t.time, t.note,
               t.refund_of_id AS refundOfId, t.recurring_rule_id AS recurringRuleId, t.category_id AS categoryId, c.name AS categoryName, s.name AS subcategoryName,
               c.icon AS categoryIcon, c.color AS categoryColor,
               a.name AS accountName, b.name AS toAccountName, t.direction, pp.name AS personName, pb.name AS paidByName,
               (SELECT l.kind FROM ledger_entries l WHERE l.transaction_id = t.id AND l.is_deleted = 0 LIMIT 1) AS debtKind
        FROM transactions t
        LEFT JOIN categories c ON c.id = t.category_id
        LEFT JOIN categories s ON s.id = t.subcategory_id
        LEFT JOIN accounts a ON a.id = t.account_id
        LEFT JOIN accounts b ON b.id = t.to_account_id
        LEFT JOIN people pp ON pp.id = t.person_id
        LEFT JOIN people pb ON pb.id = t.paid_by_person_id
"""
private const val ROW_ORDER = " ORDER BY t.date DESC, (t.time IS NULL) ASC, t.time DESC, t.created_at DESC"

/** One month's net change on an account (spec 13.1), "yyyy-MM" and paise. */
data class MonthChange(val month: String, val changePaise: Long)

@Dao
interface TransactionDao {

    /** The date of your first entry that isn't in Trash ("yyyy-MM-dd"), or null with none (specs 13.5 and 13.7). */
    @Query("SELECT MIN(date) FROM transactions WHERE is_deleted = 0")
    fun observeFirstDate(): Flow<String?>

    /** The date of the furthest entry that isn't in Trash, or null with none (spec 21.1). */
    @Query("SELECT MAX(date) FROM transactions WHERE is_deleted = 0")
    fun observeLastDate(): Flow<String?>

    /** Planned entries after [today], up to [toDate], soonest first (spec 21.1). A balance fix isn't something coming up. */
    @Query("SELECT * FROM transactions WHERE is_deleted = 0 AND type != 'ADJUSTMENT' AND date > :today AND date <= :toDate ORDER BY date, created_at")
    suspend fun planned(today: String, toDate: String): List<TransactionEntity>

    /** Entries whose account is [accountId], between two dates, newest first (spec 13.1). */
    @Query(ROW_COLUMNS + " WHERE t.is_deleted = 0 AND t.account_id = :accountId AND t.date BETWEEN :fromDate AND :toDate" + ROW_ORDER)
    fun observeFromAccountBetween(accountId: String, fromDate: String, toDate: String): Flow<List<EntryListRow>>

    /** Transfers into [accountId] from another account, between two dates, newest first (spec 13.1). */
    @Query(
        ROW_COLUMNS + " WHERE t.is_deleted = 0 AND t.to_account_id = :accountId AND t.type = 'TRANSFER'" +
            " AND (t.account_id IS NULL OR t.account_id != :accountId) AND t.date BETWEEN :fromDate AND :toDate" + ROW_ORDER,
    )
    fun observeIntoAccountBetween(accountId: String, fromDate: String, toDate: String): Flow<List<EntryListRow>>

    /**
     * Each day's net change on [accountId] from its opening date on, by the same rules as its balance (spec 13.1).
     * [MonthChange.month] holds the day ("yyyy-MM-dd"); the repository puts days into months, which may start on
     * payday (spec 18.1). The two halves (money from it, transfers into it) come as separate rows: add them up.
     */
    @Query(
        """
        SELECT t.date AS month, SUM(CASE
                   WHEN t.type IN ('INCOME', 'REFUND') THEN t.amount_paise
                   WHEN t.type IN ('EXPENSE', 'TRANSFER') THEN -t.amount_paise
                   WHEN t.type IN ('DEBT', 'ADJUSTMENT') AND t.direction = 'IN' THEN t.amount_paise
                   WHEN t.type IN ('DEBT', 'ADJUSTMENT') AND t.direction = 'OUT' THEN -t.amount_paise
                   ELSE 0 END) AS changePaise
        FROM transactions t JOIN accounts a ON a.id = t.account_id
        WHERE t.account_id = :accountId AND t.is_deleted = 0 AND t.date >= a.opening_date AND t.date <= :today
        GROUP BY t.date
        UNION ALL
        SELECT t.date AS month, SUM(t.amount_paise) AS changePaise
        FROM transactions t JOIN accounts a ON a.id = t.to_account_id
        WHERE t.to_account_id = :accountId AND t.type = 'TRANSFER' AND t.is_deleted = 0 AND t.date >= a.opening_date AND t.date <= :today
          AND (t.account_id IS NULL OR t.account_id != :accountId)
        GROUP BY t.date
        """,
    )
    fun observeMonthChanges(accountId: String, today: String): Flow<List<MonthChange>>
    @Upsert
    suspend fun upsert(transaction: TransactionEntity)

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun get(id: String): TransactionEntity?

    /** Entries not in Trash with the same type, amount, account and day (spec 15.5, "Saved twice?"). */
    @Query(ROW_COLUMNS + " WHERE t.is_deleted = 0 AND t.type = :type AND t.amount_paise = :amountPaise AND t.account_id = :accountId AND t.date = :date" + ROW_ORDER)
    suspend fun sameAs(type: String, amountPaise: Long, accountId: String, date: String): List<EntryListRow>

    /**
     * Removes an entry for good. Only used to undo saving a brand-new entry straight away,
     * before it was ever shown anywhere else. Everything else goes to Trash instead.
     */
    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteForGood(id: String)

    @Query("DELETE FROM transaction_tags WHERE transaction_id = :transactionId")
    suspend fun deleteTagLinksForGood(transactionId: String)

    @Query("SELECT id FROM transaction_tags WHERE transaction_id = :transactionId")
    suspend fun tagLinkIds(transactionId: String): List<String>

    /**
     * When you last added an entry yourself (spec 9.3). Entries the app made by itself (recurring entries,
     * subscription renewals, salary, SIPs) don't count. Null when there are none.
     */
    @Query(
        """
        SELECT MAX(created_at) FROM transactions
        WHERE recurring_rule_id IS NULL AND subscription_id IS NULL AND income_source_id IS NULL AND sip_id IS NULL
        """,
    )
    suspend fun lastAddedByHandAt(): Long?

    /**
     * Days between two dates with an entry you added yourself (spec 13.7), by the entry's date.
     * Entries the app made by itself don't count, as above.
     */
    @Query(
        """
        SELECT DISTINCT date FROM transactions
        WHERE is_deleted = 0 AND date BETWEEN :fromDate AND :toDate
          AND recurring_rule_id IS NULL AND subscription_id IS NULL AND income_source_id IS NULL AND sip_id IS NULL
        """,
    )
    fun observeHandDays(fromDate: String, toDate: String): Flow<List<String>>

    /**
     * When each entry you added yourself since [fromMillis] was saved (spec 17.9), for the logging streak. Entries in
     * Trash still count: you saved them that day. Entries the app made by itself don't count.
     */
    @Query(
        """
        SELECT created_at FROM transactions
        WHERE created_at >= :fromMillis
          AND recurring_rule_id IS NULL AND subscription_id IS NULL AND income_source_id IS NULL AND sip_id IS NULL
        """,
    )
    fun observeSavedTimes(fromMillis: Long): Flow<List<Long>>

    /** How often each category was used since [from] (spec 9.8: most used first). Subcategory entries count for their parent. */
    @Query(
        """
        SELECT category_id AS categoryId, COUNT(*) AS uses FROM transactions
        WHERE is_deleted = 0 AND category_id IS NOT NULL AND date >= :from AND type = :type
        GROUP BY category_id
        """,
    )
    suspend fun categoryUse(from: String, type: String): List<CategoryUse>

    /** Entries in Trash, most recently deleted first (spec 2.11). */
    @Query(
        """
        SELECT t.id, t.type, t.amount_paise AS amountPaise, t.my_share_paise AS mySharePaise, t.date, t.time, t.note,
               t.refund_of_id AS refundOfId, t.recurring_rule_id AS recurringRuleId, t.category_id AS categoryId, c.name AS categoryName, s.name AS subcategoryName,
               c.icon AS categoryIcon, c.color AS categoryColor, a.name AS accountName, b.name AS toAccountName, t.direction, pp.name AS personName, pb.name AS paidByName,
               (SELECT l.kind FROM ledger_entries l WHERE l.transaction_id = t.id AND l.is_deleted = 0 LIMIT 1) AS debtKind,
               t.deleted_at AS deletedAt
        FROM transactions t
        LEFT JOIN categories c ON c.id = t.category_id
        LEFT JOIN categories s ON s.id = t.subcategory_id
        LEFT JOIN accounts a ON a.id = t.account_id
        LEFT JOIN accounts b ON b.id = t.to_account_id
        LEFT JOIN people pp ON pp.id = t.person_id
        LEFT JOIN people pb ON pb.id = t.paid_by_person_id
        WHERE t.is_deleted = 1
        ORDER BY t.deleted_at DESC, t.date DESC
        """,
    )
    fun observeTrash(): Flow<List<TrashListRow>>

    @Query("SELECT id FROM transactions WHERE is_deleted = 1")
    suspend fun trashIds(): List<String>

    /** Every entry in Trash with when it went there, for the clean up (spec 9.4). Only refunds follow another entry. */
    @Query("SELECT id, deleted_at AS deletedAt, CASE WHEN type = 'REFUND' THEN refund_of_id END AS refundOfId FROM transactions WHERE is_deleted = 1")
    suspend fun trashClocks(): List<TrashClock>

    /** Refunds of an expense that went to Trash in the same step as it ([deletedAt]). */
    @Query("SELECT * FROM transactions WHERE refund_of_id = :expenseId AND is_deleted = 1 AND deleted_at = :deletedAt")
    suspend fun refundsTrashedWith(expenseId: String, deletedAt: Long): List<TransactionEntity>

    /** Every refund of an expense, live or in Trash. */
    @Query("SELECT * FROM transactions WHERE refund_of_id = :expenseId AND type = 'REFUND'")
    suspend fun allRefundsOf(expenseId: String): List<TransactionEntity>

    /**
     * Entries between two dates (inclusive, "yyyy-MM-dd") that aren't in Trash, newest first.
     * Within a day, timed entries come first (latest on top) and entries without a time sort to the end (spec 2.4).
     */
    @Query(
        """
        SELECT t.id, t.type, t.amount_paise AS amountPaise, t.my_share_paise AS mySharePaise, t.date, t.time, t.note,
               t.refund_of_id AS refundOfId, t.recurring_rule_id AS recurringRuleId, t.category_id AS categoryId, c.name AS categoryName, s.name AS subcategoryName,
               c.icon AS categoryIcon, c.color AS categoryColor,
               a.name AS accountName, b.name AS toAccountName, t.direction, pp.name AS personName, pb.name AS paidByName,
               (SELECT l.kind FROM ledger_entries l WHERE l.transaction_id = t.id AND l.is_deleted = 0 LIMIT 1) AS debtKind
        FROM transactions t
        LEFT JOIN categories c ON c.id = t.category_id
        LEFT JOIN categories s ON s.id = t.subcategory_id
        LEFT JOIN accounts a ON a.id = t.account_id
        LEFT JOIN accounts b ON b.id = t.to_account_id
        LEFT JOIN people pp ON pp.id = t.person_id
        LEFT JOIN people pb ON pb.id = t.paid_by_person_id
        WHERE t.is_deleted = 0 AND t.date BETWEEN :fromDate AND :toDate
        ORDER BY t.date DESC, (t.time IS NULL) ASC, t.time DESC, t.created_at DESC
        """,
    )
    fun observeBetween(fromDate: String, toDate: String): Flow<List<EntryListRow>>

    /**
     * Search (spec 2.12). Entries not in Trash that match every filter given; a null filter is ignored.
     * When [hasText] is 1, an entry must also match the typed text in at least one way: its note through the
     * full text index ([ftsQuery], e.g. `dmart* groc*`) or as part of a word ([like], e.g. `%mart%`),
     * its category, subcategory, account or tag names ([like]), or its exact amount ([textAmount]).
     * [ftsQuery] must always be a valid full text query, even when [hasText] is 0.
     * Unless [anyAccount] is 1, one of [accountIds] must be the entry's account, on either side of a transfer (spec 21.4).
     */
    @Query(
        """
        SELECT t.id, t.type, t.amount_paise AS amountPaise, t.my_share_paise AS mySharePaise, t.date, t.time, t.note,
               t.refund_of_id AS refundOfId, t.recurring_rule_id AS recurringRuleId, t.category_id AS categoryId, c.name AS categoryName, s.name AS subcategoryName,
               c.icon AS categoryIcon, c.color AS categoryColor,
               a.name AS accountName, b.name AS toAccountName, t.direction, pp.name AS personName, pb.name AS paidByName,
               (SELECT l.kind FROM ledger_entries l WHERE l.transaction_id = t.id AND l.is_deleted = 0 LIMIT 1) AS debtKind
        FROM transactions t
        LEFT JOIN categories c ON c.id = t.category_id
        LEFT JOIN categories s ON s.id = t.subcategory_id
        LEFT JOIN accounts a ON a.id = t.account_id
        LEFT JOIN accounts b ON b.id = t.to_account_id
        LEFT JOIN people pp ON pp.id = t.person_id
        LEFT JOIN people pb ON pb.id = t.paid_by_person_id
        WHERE t.is_deleted = 0
          AND (:hasText = 0
               OR t.rowid IN (SELECT docid FROM transactions_fts WHERE transactions_fts MATCH :ftsQuery)
               OR t.note LIKE :like ESCAPE '\'
               OR c.name LIKE :like ESCAPE '\'
               OR s.name LIKE :like ESCAPE '\'
               OR a.name LIKE :like ESCAPE '\'
               OR b.name LIKE :like ESCAPE '\'
               OR EXISTS (SELECT 1 FROM transaction_tags tt JOIN tags g ON g.id = tt.tag_id
                          WHERE tt.transaction_id = t.id AND tt.is_deleted = 0 AND g.is_deleted = 0
                            AND g.name LIKE :like ESCAPE '\')
               OR t.amount_paise = :textAmount)
          AND (:minPaise IS NULL OR t.amount_paise >= :minPaise)
          AND (:maxPaise IS NULL OR t.amount_paise <= :maxPaise)
          AND (:fromDate IS NULL OR t.date >= :fromDate)
          AND (:toDate IS NULL OR t.date <= :toDate)
          AND (:type IS NULL OR t.type = :type)
          AND (:anyAccount = 1 OR t.account_id IN (:accountIds) OR t.to_account_id IN (:accountIds))
        ORDER BY t.date DESC, (t.time IS NULL) ASC, t.time DESC, t.created_at DESC
        LIMIT :limit
        """,
    )
    fun search(
        hasText: Int,
        ftsQuery: String,
        like: String,
        textAmount: Long?,
        minPaise: Long?,
        maxPaise: Long?,
        fromDate: String?,
        toDate: String?,
        type: String?,
        anyAccount: Int,
        accountIds: List<String>,
        limit: Int,
    ): Flow<List<EntryListRow>>

    /** The latest [limit] entries up to [toDate] (so planned future entries don't crowd Home). */
    @Query(
        """
        SELECT t.id, t.type, t.amount_paise AS amountPaise, t.my_share_paise AS mySharePaise, t.date, t.time, t.note,
               t.refund_of_id AS refundOfId, t.recurring_rule_id AS recurringRuleId, t.category_id AS categoryId, c.name AS categoryName, s.name AS subcategoryName,
               c.icon AS categoryIcon, c.color AS categoryColor,
               a.name AS accountName, b.name AS toAccountName, t.direction, pp.name AS personName, pb.name AS paidByName,
               (SELECT l.kind FROM ledger_entries l WHERE l.transaction_id = t.id AND l.is_deleted = 0 LIMIT 1) AS debtKind
        FROM transactions t
        LEFT JOIN categories c ON c.id = t.category_id
        LEFT JOIN categories s ON s.id = t.subcategory_id
        LEFT JOIN accounts a ON a.id = t.account_id
        LEFT JOIN accounts b ON b.id = t.to_account_id
        LEFT JOIN people pp ON pp.id = t.person_id
        LEFT JOIN people pb ON pb.id = t.paid_by_person_id
        WHERE t.is_deleted = 0 AND t.date <= :toDate
        ORDER BY t.date DESC, (t.time IS NULL) ASC, t.time DESC, t.created_at DESC
        LIMIT :limit
        """,
    )
    fun observeRecent(toDate: String, limit: Int): Flow<List<EntryListRow>>

    /**
     * Refunds of expenses dated between two days, whenever the refund itself arrived, with the
     * original expense's category. They lower the month the money was spent in (spec 2.6).
     */
    @Query(
        """
        SELECT r.id, r.type, r.amount_paise AS amountPaise, r.my_share_paise AS mySharePaise, r.date, r.time, r.note,
               r.refund_of_id AS refundOfId, r.recurring_rule_id AS recurringRuleId, o.category_id AS categoryId, c.name AS categoryName, s.name AS subcategoryName,
               c.icon AS categoryIcon, c.color AS categoryColor, a.name AS accountName, NULL AS toAccountName,
               NULL AS direction, NULL AS personName, NULL AS paidByName, NULL AS debtKind
        FROM transactions r
        JOIN transactions o ON o.id = r.refund_of_id
        LEFT JOIN categories c ON c.id = o.category_id
        LEFT JOIN categories s ON s.id = o.subcategory_id
        LEFT JOIN accounts a ON a.id = r.account_id
        WHERE r.is_deleted = 0 AND o.is_deleted = 0 AND r.type = 'REFUND' AND o.date BETWEEN :fromDate AND :toDate
        """,
    )
    fun observeRefundsOfExpensesBetween(fromDate: String, toDate: String): Flow<List<EntryListRow>>

    /** How much of an expense has been refunded so far, leaving out [exceptId] (the refund being edited). */
    @Query(
        """
        SELECT COALESCE(SUM(amount_paise), 0) FROM transactions
        WHERE refund_of_id = :expenseId AND type = 'REFUND' AND is_deleted = 0 AND id != :exceptId
        """,
    )
    suspend fun refundedSoFar(expenseId: String, exceptId: String): Long

    /** Live refunds of an expense, so they can go to Trash with it. */
    @Query("SELECT * FROM transactions WHERE refund_of_id = :expenseId AND type = 'REFUND' AND is_deleted = 0")
    suspend fun refundsOf(expenseId: String): List<TransactionEntity>

    /** Recent expenses up to [toDate], for picking the one a refund belongs to. */
    @Query(
        """
        SELECT * FROM transactions WHERE type = 'EXPENSE' AND is_deleted = 0 AND date <= :toDate
        ORDER BY date DESC, (time IS NULL) ASC, time DESC, created_at DESC LIMIT :limit
        """,
    )
    suspend fun recentExpenses(toDate: String, limit: Int): List<TransactionEntity>

    /**
     * Every transfer carrying the tag [tag], of any month, oldest first, with what has gone back of it up to
     * [today] (spec 21.2). A return in Trash, or dated later than today, doesn't count.
     */
    @Query(
        """
        SELECT t.id, t.date, t.amount_paise AS amountPaise, t.note, a.name AS accountName, b.name AS toAccountName,
               (SELECT COALESCE(SUM(r.amount_paise), 0) FROM transactions r
                 WHERE r.refund_of_id = t.id AND r.type = 'TRANSFER' AND r.is_deleted = 0 AND r.date <= :today) AS returnedPaise
        FROM transactions t
        LEFT JOIN accounts a ON a.id = t.account_id
        LEFT JOIN accounts b ON b.id = t.to_account_id
        WHERE t.is_deleted = 0 AND t.type = 'TRANSFER'
          AND t.id IN (SELECT tt.transaction_id FROM transaction_tags tt JOIN tags g ON g.id = tt.tag_id
                       WHERE tt.is_deleted = 0 AND g.is_deleted = 0 AND g.name = :tag COLLATE NOCASE)
        ORDER BY t.date, (t.time IS NULL) ASC, t.time, t.created_at
        """,
    )
    fun observeMarkedTransfers(tag: String, today: String): Flow<List<MarkedTransferRow>>

    /**
     * Every transfer that isn't itself a return, of any month, newest first, each saying whether it carries the tag
     * [tag] and what has gone back of it up to [today] (spec 21.2): the page where earlier transfers are marked.
     */
    @Query(
        """
        SELECT t.id, t.date, t.amount_paise AS amountPaise, t.note, a.name AS accountName, b.name AS toAccountName,
               (SELECT COALESCE(SUM(r.amount_paise), 0) FROM transactions r
                 WHERE r.refund_of_id = t.id AND r.type = 'TRANSFER' AND r.is_deleted = 0 AND r.date <= :today) AS returnedPaise,
               t.id IN (SELECT tt.transaction_id FROM transaction_tags tt JOIN tags g ON g.id = tt.tag_id
                        WHERE tt.is_deleted = 0 AND g.is_deleted = 0 AND g.name = :tag COLLATE NOCASE) AS marked
        FROM transactions t
        LEFT JOIN accounts a ON a.id = t.account_id
        LEFT JOIN accounts b ON b.id = t.to_account_id
        WHERE t.is_deleted = 0 AND t.type = 'TRANSFER' AND t.refund_of_id IS NULL
        ORDER BY t.date DESC, (t.time IS NULL) ASC, t.time DESC, t.created_at DESC
        """,
    )
    fun observeTransfersToMark(tag: String, today: String): Flow<List<TransferToMarkRow>>

    /** The transfers that sent [transferId] back and aren't in Trash, oldest first (spec 21.2). */
    @Query("SELECT * FROM transactions WHERE refund_of_id = :transferId AND type = 'TRANSFER' AND is_deleted = 0 ORDER BY date, created_at")
    suspend fun returnsOf(transferId: String): List<TransactionEntity>

    /** Every transfer that sent [transferId] back, live or in Trash. */
    @Query("SELECT * FROM transactions WHERE refund_of_id = :transferId AND type = 'TRANSFER'")
    suspend fun allReturnsOf(transferId: String): List<TransactionEntity>
}

/** A transfer marked to send back, with how much of it has gone back (spec 21.2). */
data class MarkedTransferRow(
    val id: String,
    val date: String,
    val amountPaise: Long,
    val note: String?,
    val accountName: String?,
    val toAccountName: String?,
    val returnedPaise: Long,
)

/** Any transfer, and whether it is marked to send back (spec 21.2). */
data class TransferToMarkRow(
    val id: String,
    val date: String,
    val amountPaise: Long,
    val note: String?,
    val accountName: String?,
    val toAccountName: String?,
    val returnedPaise: Long,
    val marked: Boolean,
)

/** One row of the entry list, with the names it shows (spec 2.13). */
data class EntryListRow(
    val id: String,
    val type: String,
    val amountPaise: Long,
    val mySharePaise: Long,
    val date: String,
    val time: String?,
    val note: String?,
    val refundOfId: String?,
    val categoryId: String?,
    val categoryName: String?,
    val subcategoryName: String?,
    val categoryIcon: String?,
    val categoryColor: String?,
    val accountName: String?,
    val toAccountName: String?,
    /** Set when a recurring rule made the entry (spec 2.7). */
    val recurringRuleId: String?,
    /** Loans and settle ups (v0.3): IN or OUT, the person, and LOAN or SETTLEMENT. */
    val direction: String? = null,
    val personName: String? = null,
    /** A bill someone else paid (spec 3.4). */
    val paidByName: String? = null,
    val debtKind: String? = null,
)

/** A row in Trash: the list row plus when it was deleted. */
data class TrashListRow(
    val id: String,
    val type: String,
    val amountPaise: Long,
    val mySharePaise: Long,
    val date: String,
    val time: String?,
    val note: String?,
    val refundOfId: String?,
    val categoryId: String?,
    val categoryName: String?,
    val subcategoryName: String?,
    val categoryIcon: String?,
    val categoryColor: String?,
    val accountName: String?,
    val toAccountName: String?,
    val recurringRuleId: String?,
    val direction: String? = null,
    val personName: String? = null,
    val paidByName: String? = null,
    val debtKind: String? = null,
    val deletedAt: Long?,
)

/** An entry in Trash, for the clean up (spec 9.4). */
data class TrashClock(val id: String, val deletedAt: Long?, val refundOfId: String?)

/** One category and how many entries used it (spec 9.8). */
data class CategoryUse(val categoryId: String, val uses: Int)
