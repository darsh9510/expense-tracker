package com.darsh.expensetracker.feature.transactions.domain

import com.darsh.expensetracker.core.common.Money

/** Expense or income: the two kinds of entry the entry screen makes (spec 2.4). */
enum class EntryType(val label: String, val categoryKind: CategoryKind) {
    EXPENSE("Expense", CategoryKind.EXPENSE),
    INCOME("Income", CategoryKind.INCOME);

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
    val date: String,
    val time: String? = null,
    val note: String = "",
    val tags: List<String> = emptyList(),
) {
    sealed interface Result {
        data class Valid(val amountPaise: Long, val note: String?, val tags: List<String>) : Result
        data class Invalid(val message: String) : Result
    }

    /** The rules from spec 2.4: amount above ₹0, a category and an account. */
    fun validate(): Result {
        val paise = Money.parse(amountText.trim())
        return when {
            amountText.isBlank() -> Result.Invalid("Enter an amount.")
            paise == null -> Result.Invalid("That amount doesn't look right.")
            paise <= 0 -> Result.Invalid("The amount must be more than ₹0.")
            categoryId == null -> Result.Invalid("Pick a category.")
            accountId == null -> Result.Invalid("Pick an account.")
            else -> Result.Valid(paise, note.trim().ifEmpty { null }, cleanTags(tags))
        }
    }

    /** Switching between Expense and Income clears the category, which belongs to one kind only. */
    fun withType(newType: EntryType): EntryForm =
        if (newType == type) this else copy(type = newType, categoryId = null, subcategoryId = null)

    /** Picking a top-level category clears a subcategory of a different one. */
    fun withCategory(id: String): EntryForm = copy(categoryId = id, subcategoryId = if (id == categoryId) subcategoryId else null)

    /** Adds a tag typed by hand. The same name twice (case ignored) is kept once. */
    fun withTag(name: String): EntryForm {
        val cleaned = TagRules.clean(name)
        if (cleaned.isEmpty() || tags.any { TagRules.sameName(it, cleaned) }) return this
        return copy(tags = tags + cleaned)
    }

    fun withoutTag(name: String): EntryForm = copy(tags = tags.filterNot { TagRules.sameName(it, name) })

    companion object {
        fun cleanTags(tags: List<String>): List<String> =
            tags.map(TagRules::clean).filter { it.isNotEmpty() }.distinctBy { it.lowercase() }

        /** A date after today is a planned entry and shows "Upcoming". Dates are "yyyy-MM-dd", so text order is date order. */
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
