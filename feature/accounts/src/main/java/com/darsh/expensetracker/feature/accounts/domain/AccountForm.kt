package com.darsh.expensetracker.feature.accounts.domain

import com.darsh.expensetracker.core.common.CardCycle
import com.darsh.expensetracker.core.common.Money

/**
 * What the user typed on the add or edit account screen, and the rules for saving it (spec 2.1).
 * Pure Kotlin, so it is tested without a phone.
 */
data class AccountForm(
    val name: String = "",
    val type: AccountType = AccountType.BANK,
    val icon: String = "",
    val color: String = AccountColors.presets.first(),
    /** For a credit card this is the amount owed, typed as a positive number. */
    val openingBalanceText: String = "",
    val openingDate: String,
    /** Credit cards only (spec 4.2): both days empty means the app doesn't track the card's cycle. */
    val statementDayText: String = "",
    val dueDayText: String = "",
    val limitText: String = "",
) {
    /** A card's cycle as typed: statement day, due day and the optional limit. */
    data class Cycle(val statementDay: Int, val dueDay: Int, val limitPaise: Long?)

    sealed interface Result {
        data class Valid(val name: String, val openingBalancePaise: Long, val cycle: Cycle? = null) : Result
        data class Invalid(val message: String) : Result
    }

    fun validate(): Result {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return Result.Invalid("Give the account a name.")
        if (trimmed.length > 40) return Result.Invalid("Keep the name under 40 characters.")
        val paise = if (openingBalanceText.isBlank()) 0L else Money.parse(openingBalanceText)
            ?: return Result.Invalid("Enter the opening balance as an amount, like 1,250.50.")
        // A credit card's opening balance is money owed, so it is stored as a negative number.
        val signed = if (type == AccountType.CREDIT_CARD) -paise else paise
        if (type != AccountType.CREDIT_CARD) return Result.Valid(trimmed, signed)
        CardCycle.daysError(statementDayText, dueDayText)?.let { return Result.Invalid(it) }
        val limit = if (limitText.isBlank()) null else Money.parse(limitText)?.takeIf { it > 0 }
            ?: return Result.Invalid("Enter the credit limit as an amount, or leave it empty.")
        val cycle = if (statementDayText.isBlank()) null else Cycle(statementDayText.trim().toInt(), dueDayText.trim().toInt(), limit)
        return Result.Valid(trimmed, signed, cycle)
    }

    companion object {
        /** Fills the form from a saved account. */
        fun fromSaved(
            name: String, type: AccountType, icon: String, color: String, openingBalancePaise: Long, openingDate: String,
            cycle: Cycle? = null,
        ) =
            AccountForm(
                name = name,
                type = type,
                icon = icon,
                color = color,
                openingBalanceText = if (openingBalancePaise == 0L) "" else
                    Money.formatDetail(Math.abs(openingBalancePaise)).removePrefix("₹").replace(",", ""),
                openingDate = openingDate,
                statementDayText = cycle?.statementDay?.toString().orEmpty(),
                dueDayText = cycle?.dueDay?.toString().orEmpty(),
                limitText = cycle?.limitPaise?.let { Money.formatDetail(it).removePrefix("₹").replace(",", "") }.orEmpty(),
            )
    }
}

/** How a balance is shown: a card that owes money reads "Owed ₹12,400" in red (spec 2.1). */
object BalanceDisplay {
    data class Shown(val text: String, val isNegative: Boolean)

    fun show(type: AccountType, balancePaise: Long): Shown =
        if (type == AccountType.CREDIT_CARD && balancePaise < 0) {
            Shown("Owed " + Money.formatList(-balancePaise), isNegative = true)
        } else {
            Shown(Money.formatList(balancePaise), isNegative = balancePaise < 0)
        }
}

/** Moves one item up or down in an ordered list of ids (spec 2.1: reorder). */
object Reorder {
    fun move(ids: List<String>, id: String, up: Boolean): List<String> {
        val i = ids.indexOf(id)
        val j = if (up) i - 1 else i + 1
        if (i < 0 || j !in ids.indices) return ids
        return ids.toMutableList().also { it[i] = ids[j]; it[j] = id }
    }
}
