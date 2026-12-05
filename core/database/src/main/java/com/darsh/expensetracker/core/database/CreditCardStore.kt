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
import kotlinx.coroutines.flow.Flow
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
    fun observe(today: () -> LocalDate = { LocalDate.now() }): Flow<Map<String, CardView>> =
        combine(accounts.observeWithBalances(), cards.observeAll(), cards.observeEntries()) { a, c, e -> build(a, c, e, today()) }

    /** The same, read once (for the background reminder job). */
    suspend fun current(today: LocalDate): Map<String, CardView> =
        build(accounts.observeWithBalancesOnce(), cards.all(), cards.entries(), today)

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
                    r.type == "DEBT" && r.direction == "OUT" -> CardMove.Kind.CHARGE
                    r.type == "DEBT" -> CardMove.Kind.CREDIT
                    r.type == "INCOME" || r.type == "REFUND" -> CardMove.Kind.CREDIT
                    else -> null
                } ?: return@mapNotNull null
                CardMove(date, r.amountPaise, kind)
            }
        }

        private fun build(accounts: List<AccountWithBalance>, cards: List<CreditCardEntity>, rows: List<CardEntryRow>, today: LocalDate): Map<String, CardView> {
            val byAccount = rows.groupBy { it.accountId }
            return cards.mapNotNull { c ->
                val a = accounts.firstOrNull { it.id == c.accountId && it.type == "CREDIT_CARD" } ?: return@mapNotNull null
                val status = CardCycle.status(
                    moves(byAccount[a.id].orEmpty(), a), c.statementDay, c.dueDay, c.creditLimitPaise, today, LocalDate.parse(a.openingDate),
                )
                a.id to CardView(a, c, status)
            }.toMap()
        }
    }
}
