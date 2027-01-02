package com.darsh.expensetracker.core.database

import com.darsh.expensetracker.core.common.CardCycle
import com.darsh.expensetracker.core.common.CardMove
import com.darsh.expensetracker.core.common.CardStatus
import com.darsh.expensetracker.core.database.dao.AccountDao
import com.darsh.expensetracker.core.database.dao.AccountWithBalance
import com.darsh.expensetracker.core.database.dao.CardEntryRow
import com.darsh.expensetracker.core.database.dao.CreditCardDao
import com.darsh.expensetracker.core.database.entity.CreditCardEntity
import com.darsh.expensetracker.core.database.entity.SyncStatus
import com.darsh.expensetracker.core.common.AppDay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.combine
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** A card account, its cycle settings and where it stands today (spec 4.2). */
data class CardView(val account: AccountWithBalance, val card: CreditCardEntity, val status: CardStatus)

/** The card cycle details. Used by Accounts, Home and the card reminder, so it lives here. */
@Singleton
class CreditCardStore @Inject constructor(private val cards: CreditCardDao, private val accounts: AccountDao) {

    suspend fun forAccount(accountId: String): CreditCardEntity? = cards.forAccount(accountId)

    /** Every card with a cycle, worked out for [today]. */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun observe(today: () -> LocalDate = { LocalDate.now() }): Flow<Map<String, CardView>> {
        // Balances and entries stop at the same day, or planned entries would look like older debt (spec 21.1).
        return AppDay.days(today).flatMapLatest { day ->
            val since = sinceFor(day)
            combine(accounts.observeWithBalancesOn(day.toString()), cards.observeAll(), cards.observeEntries(since.toString(), day.toString())) { a, c, e ->
                build(a, c, e, since, day)
            }
        }
    }

    /** The same, read once (for the background reminder job). */
    suspend fun current(today: LocalDate): Map<String, CardView> {
        val since = sinceFor(today)
        return build(accounts.cardsWithBalancesOnce(today.toString()), cards.all(), cards.entries(since.toString(), today.toString()), since, today)
    }

    /** Saves a card's cycle. Both days null removes it. */
    suspend fun save(accountId: String, statementDay: Int?, dueDay: Int?, limitPaise: Long?, now: Long = System.currentTimeMillis()) {
        val old = cards.forAccount(accountId)
        if (statementDay == null || dueDay == null) {
            old?.let { cards.upsert(it.copy(isDeleted = true, deletedAt = now, updatedAt = now, syncStatus = SyncStatus.PENDING)) }
            return
        }
        cards.upsert(
            old?.copy(statementDay = statementDay, dueDay = dueDay, creditLimitPaise = limitPaise, updatedAt = now, syncStatus = SyncStatus.PENDING)
                ?: CreditCardEntity(
                    id = UUID.randomUUID().toString(), createdAt = now, updatedAt = now, accountId = accountId,
                    statementDay = statementDay, dueDay = dueDay, creditLimitPaise = limitPaise, reminderDaysBefore = 3,
                ),
        )
    }

    /** Changes the due reminder (spec 4.3). [days] null turns it off. */
    suspend fun setReminder(accountId: String, days: Int?, now: Long = System.currentTimeMillis()) {
        val old = cards.forAccount(accountId) ?: return
        cards.upsert(old.copy(reminderDaysBefore = days ?: REMINDER_OFF, updatedAt = now, syncStatus = SyncStatus.PENDING))
    }

    companion object {
        /** `reminder_days_before` below 0 means the reminder is off. */
        const val REMINDER_OFF = -1

        fun moves(rows: List<CardEntryRow>, account: AccountWithBalance): List<CardMove> {
            val opening = if (account.openingBalancePaise < 0) {
                listOf(CardMove(LocalDate.parse(account.openingDate), -account.openingBalancePaise, CardMove.Kind.CHARGE))
            } else if (account.openingBalancePaise > 0) {
                listOf(CardMove(LocalDate.parse(account.openingDate), account.openingBalancePaise, CardMove.Kind.CREDIT))
            } else emptyList()
            return opening + rows.mapNotNull { r ->
                val date = LocalDate.parse(r.date)
                val kind = when {
                    r.incoming && r.type == "TRANSFER" -> CardMove.Kind.PAYMENT
                    r.incoming -> null
                    r.type == "EXPENSE" || r.type == "TRANSFER" -> CardMove.Kind.CHARGE
                    (r.type == "DEBT" || r.type == "ADJUSTMENT") && r.direction == "OUT" -> CardMove.Kind.CHARGE
                    r.type == "DEBT" || r.type == "ADJUSTMENT" -> CardMove.Kind.CREDIT
                    r.type == "INCOME" || r.type == "REFUND" -> CardMove.Kind.CREDIT
                    else -> null
                } ?: return@mapNotNull null
                CardMove(date, r.amountPaise, kind)
            }
        }

        /**
         * Only entries from this day are read one by one (spec 9.5: ten years of card spends). Older ones count as
         * one total, worked out from the card's balance, which follows the same rules. The last statement is at
         * most a month back, so six months leaves room for a screen left open for months.
         */
        fun sinceFor(today: LocalDate): LocalDate = today.minusMonths(6).withDayOfMonth(1)

        /** The older entries as one move on the day before [since]: only their total matters to the cycle. */
        fun olderMove(netPaise: Long, since: LocalDate): List<CardMove> = when {
            netPaise > 0 -> listOf(CardMove(since.minusDays(1), netPaise, CardMove.Kind.CHARGE))
            netPaise < 0 -> listOf(CardMove(since.minusDays(1), -netPaise, CardMove.Kind.CREDIT))
            else -> emptyList()
        }

        private fun build(
            accounts: List<AccountWithBalance>, cards: List<CreditCardEntity>, rows: List<CardEntryRow>,
            since: LocalDate, today: LocalDate,
        ): Map<String, CardView> {
            val byAccount = rows.groupBy { it.accountId }
            return cards.mapNotNull { c ->
                val a = accounts.firstOrNull { it.id == c.accountId && it.type == "CREDIT_CARD" } ?: return@mapNotNull null
                val recent = moves(byAccount[a.id].orEmpty(), a) // includes the opening balance
                // What you owe in all is the card's balance turned round; what the recent entries don't explain is older.
                val olderNet = -a.balancePaise - recent.sumOf { if (it.kind == CardMove.Kind.CHARGE) it.paise else -it.paise }
                val status = CardCycle.status(
                    olderMove(olderNet, since) + recent,
                    c.statementDay, c.dueDay, c.creditLimitPaise, today, LocalDate.parse(a.openingDate),
                )
                a.id to CardView(a, c, status)
            }.toMap()
        }
    }
}
