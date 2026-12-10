package com.darsh.expensetracker.core.database.accounts

import com.darsh.expensetracker.core.database.entity.SyncStatus
import com.darsh.expensetracker.core.database.SettingsStore
import com.darsh.expensetracker.core.database.dao.AccountDao
import com.darsh.expensetracker.core.database.dao.AccountWithBalance
import com.darsh.expensetracker.core.database.entity.AccountEntity
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Spec 9.8: a Cash account from the start, the account new entries begin with, and adding an account from
 * inside an entry. Shared by Add entry, quick add and Settings, so it lives here rather than in one feature.
 */
@Singleton
class DefaultAccount @Inject constructor(
    private val dao: AccountDao,
    private val settings: SettingsStore,
) {
    /** The account types, as stored, with the icon and colour a new account of that type gets. */
    enum class Type(val stored: String, val label: String, val icon: String, val color: String) {
        CASH("CASH", "Cash", "Cash", "#2E7D32"),
        BANK("BANK", "Bank", "Bank", "#1565C0"),
        CREDIT_CARD("CREDIT_CARD", "Card", "CreditCard", "#C62828"),
        UPI_WALLET("UPI_WALLET", "UPI", "Wallet", "#00838F"),
        INVESTMENT("INVESTMENT", "Investment", "Investment", "#6A1B9A"),
    }

    /**
     * Run once on each phone: makes the starter Cash account if you have no Cash account, and makes your
     * Cash account the default if none is set. A Cash account you delete later is not made again.
     */
    suspend fun ensureStarter(now: Long = System.currentTimeMillis(), today: LocalDate = LocalDate.now()) {
        if (settings.getBoolean(SettingsStore.Key.StarterCashDone)) return
        val cash = dao.cashIds().firstOrNull() ?: STARTER_CASH_ID.also {
            dao.upsert(
                AccountEntity(
                    id = STARTER_CASH_ID, createdAt = now, updatedAt = now, syncStatus = SyncStatus.PENDING,
                    name = "Cash", type = Type.CASH.stored, icon = Type.CASH.icon, color = Type.CASH.color,
                    openingBalancePaise = 0, openingDate = today.toString(), includeInNetWorth = true,
                    isArchived = false, sortOrder = dao.nextSortOrder(),
                ),
            )
        }
        if (settings.getString(SettingsStore.Key.DefaultAccountId).isEmpty()) settings.set(SettingsStore.Key.DefaultAccountId, cash, now)
        settings.set(SettingsStore.Key.StarterCashDone, "true", now)
    }

    /** The account a new entry starts with, from the accounts you can pick ([usable]: not archived). */
    suspend fun pick(usable: List<AccountWithBalance>): String? = choose(settings.getString(SettingsStore.Key.DefaultAccountId), usable)

    suspend fun setDefault(id: String) = settings.set(SettingsStore.Key.DefaultAccountId, id)

    fun observeDefault() = settings.observeString(SettingsStore.Key.DefaultAccountId)

    /** Adds an account from inside an entry. Returns the new account's id, or the reason it can't be added. */
    suspend fun add(name: String, type: Type, openingPaise: Long, now: Long = System.currentTimeMillis(), today: LocalDate = LocalDate.now()): Added {
        val clean = name.trim()
        nameError(clean)?.let { return Added.Invalid(it) }
        if (dao.countWithName(clean, "") > 0) return Added.Invalid("You already have an account called $clean.")
        val id = UUID.randomUUID().toString()
        dao.upsert(
            AccountEntity(
                id = id, createdAt = now, updatedAt = now, syncStatus = SyncStatus.PENDING,
                name = clean, type = type.stored, icon = type.icon, color = type.color,
                openingBalancePaise = openingPaise, openingDate = today.toString(), includeInNetWorth = true,
                isArchived = false, sortOrder = dao.nextSortOrder(),
            ),
        )
        return Added.Ok(id)
    }

    sealed interface Added {
        data class Ok(val id: String) : Added
        data class Invalid(val message: String) : Added
    }

    companion object {
        const val STARTER_CASH_ID = "acc_cash"

        fun nameError(name: String): String? = when {
            name.isBlank() -> "Give the account a name."
            name.length > 40 -> "Keep the name under 40 letters."
            else -> null
        }

        /** The default if you can still pick it, else a Cash account, else the first account. */
        fun choose(defaultId: String, usable: List<AccountWithBalance>): String? =
            usable.firstOrNull { it.id == defaultId }?.id
                ?: usable.firstOrNull { it.type == Type.CASH.stored }?.id
                ?: usable.firstOrNull()?.id
    }
}
