package com.darsh.expensetracker.feature.transactions.domain

import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.common.SendBack
import com.darsh.expensetracker.feature.splits.domain.SplitForm

/** The kinds of entry the entry screen makes: expense and income (spec 2.4), transfer (spec 2.5). */
enum class EntryType(val label: String, val categoryKind: CategoryKind?) {
    EXPENSE("Expense", CategoryKind.EXPENSE),
    INCOME("Income", CategoryKind.INCOME),
    /** Money between two of your own accounts. No category, never spending or income. */
    TRANSFER("Transfer", null),
    /** Money back: a refund of an expense, or cashback on its own (spec 2.6). */
    REFUND("Refund", null);

    companion object {
        fun from(value: String): EntryType = entries.firstOrNull { it.name == value } ?: EXPENSE
    }
}

/**
 * Everything typed on the entry screen. Plain text and ids, so it can be checked without a phone.
 * [date] is "yyyy-MM-dd" and [time] is "HH:mm" or null.
 */
data class EntryForm(
    val type: EntryType = EntryType.EXPENSE,
    val amountText: String = "",
    val categoryId: String? = null,
    val subcategoryId: String? = null,
    val accountId: String? = null,
    /** Only for transfers: the account the money goes to. [accountId] is where it comes from. */
    val toAccountId: String? = null,
    /**
     * For refunds: the expense being refunded, or null for cashback on its own.
     * For transfers: the transfer this one sends back, or null (spec 21.2).
     */
    val refundOfId: String? = null,
    val date: String,
    val time: String? = null,
    val note: String = "",
    val tags: List<String> = emptyList(),
    /** Only for expenses: the split with other people, or null when it's all yours (spec 3.3). */
    val split: SplitForm? = null,
) {
    sealed interface Result {
        data class Valid(val amountPaise: Long, val note: String?, val tags: List<String>) : Result
        data class Invalid(val message: String) : Result
    }

    /**
     * The rules: amount above ₹0, then a category and an account (spec 2.4),
     * or for a transfer two different accounts (spec 2.5).
     */
    fun validate(): Result {
        val paise = com.darsh.expensetracker.core.common.AmountSum.paise(amountText)
        return when {
            amountText.isBlank() -> Result.Invalid("Enter an amount.")
            paise == null -> Result.Invalid("That amount doesn't look right.")
            paise <= 0 -> Result.Invalid("The amount must be more than ₹0.")
            type == EntryType.TRANSFER && accountId == null -> Result.Invalid("Pick the account the money comes from.")
            type == EntryType.TRANSFER && toAccountId == null -> Result.Invalid("Pick the account the money goes to.")
            type == EntryType.TRANSFER && toAccountId == accountId -> Result.Invalid("From and To must be different accounts.")
            type == EntryType.TRANSFER -> Result.Valid(paise, note.trim().ifEmpty { null }, listOfNotNull(SendBack.TAG.takeIf { sendBackLater }))
            type == EntryType.REFUND && accountId == null -> Result.Invalid("Pick the account the money came back to.")
            type == EntryType.REFUND -> Result.Valid(paise, note.trim().ifEmpty { null }, cleanTags(tags))
            categoryId == null -> Result.Invalid("Pick a category.")
            accountId == null && split?.paidBy == null -> Result.Invalid("Pick an account.")
            else -> Result.Valid(paise, note.trim().ifEmpty { null }, cleanTags(tags))
        }
    }

    /**
     * Switching type clears the category, which belongs to one kind only.
     * Leaving Transfer clears the To account and the Send back mark; a transfer has no category or other tags.
     */
    fun withType(newType: EntryType): EntryForm =
        if (newType == type) this
        else copy(
            type = newType, categoryId = null, subcategoryId = null,
            toAccountId = if (newType == EntryType.TRANSFER) toAccountId else null,
            refundOfId = null,
            tags = if (newType == EntryType.TRANSFER) emptyList() else if (type == EntryType.TRANSFER) tags.filterNot(SendBack::isTag) else tags,
            split = if (newType == EntryType.EXPENSE) split else null,
        )

    /**
     * The accounts whose balance this entry changes, to check against their opening dates (spec 10.1):
     * both for a transfer, none when someone else paid, otherwise the one account.
     */
    fun balanceAccountIds(): List<String> = when {
        type == EntryType.TRANSFER -> listOfNotNull(accountId, toAccountId)
        type == EntryType.EXPENSE && split?.paidBy != null -> emptyList()
        else -> listOfNotNull(accountId)
    }

    /** Picking a top-level category clears a subcategory of a different one. */
    fun withCategory(id: String): EntryForm = copy(categoryId = id, subcategoryId = if (id == categoryId) subcategoryId else null)

    /** Adds a tag typed by hand. The same name twice (case ignored) is kept once. */
    fun withTag(name: String): EntryForm {
        val cleaned = TagRules.clean(name)
        if (cleaned.isEmpty() || tags.any { TagRules.sameName(it, cleaned) }) return this
        return copy(tags = tags + cleaned)
    }

    fun withoutTag(name: String): EntryForm = copy(tags = tags.filterNot { TagRules.sameName(it, name) })

    /** "Send this back later" is on: the transfer stays in To send back until the money has gone back (spec 21.2). */
    val sendBackLater: Boolean get() = type == EntryType.TRANSFER && tags.any(SendBack::isTag)

    fun withSendBack(on: Boolean): EntryForm = copy(tags = tags.filterNot(SendBack::isTag) + listOfNotNull(SendBack.TAG.takeIf { on }))

    companion object {
        /** The category standalone cashback goes under (spec 2.6). */
        const val CASHBACK_CATEGORY_ID = "cat_cashback"

        /** A refund can't take more back than the expense: [already] is what earlier refunds returned. */
        fun refundError(amountPaise: Long, expensePaise: Long, already: Long): String? {
            val left = expensePaise - already
            return if (amountPaise > left) "Only ${com.darsh.expensetracker.core.common.Money.formatList(left)} of this expense is left to refund." else null
        }

        fun cleanTags(tags: List<String>): List<String> =
            tags.map(TagRules::clean).filter { it.isNotEmpty() }.distinctBy { it.lowercase() }

        /** A date after today is a planned entry and shows "Planned" (spec 21.1). Dates are "yyyy-MM-dd", so text order is date order. */
        fun isUpcoming(date: String, today: String): Boolean = date > today

        /** Amount text for editing a saved entry: "250" or "250.5" style, no grouping commas. */
        fun amountText(paise: Long): String {
            val rupees = paise / 100
            val rest = paise % 100
            return when {
                rest == 0L -> rupees.toString()
                rest % 10 == 0L -> "$rupees.${rest / 10}"
                else -> "$rupees.${rest.toString().padStart(2, '0')}"
            }
        }
    }
}
