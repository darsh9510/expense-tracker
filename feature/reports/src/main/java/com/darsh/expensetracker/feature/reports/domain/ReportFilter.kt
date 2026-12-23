package com.darsh.expensetracker.feature.reports.domain

/**
 * What the reports are narrowed to (spec 5.8). Within one list any picked item matches; across lists all must match.
 * [categories] holds category and subcategory ids: a category matches all of it, a subcategory only itself.
 */
data class ReportFilter(
    val accounts: Set<String> = emptySet(),
    val categories: Set<String> = emptySet(),
    val tags: Set<String> = emptySet(),
    val people: Set<String> = emptySet(),
) {
    val isEmpty: Boolean get() = accounts.isEmpty() && categories.isEmpty() && tags.isEmpty() && people.isEmpty()

    fun matches(e: ReportEntry): Boolean =
        (accounts.isEmpty() || e.accountId in accounts || e.toAccountId in accounts) &&
            (categories.isEmpty() || e.categoryId in categories || e.subcategoryId in categories) &&
            (tags.isEmpty() || e.tagIds.any { it in tags }) &&
            (people.isEmpty() || e.personIds.any { it in people })

    fun apply(entries: List<ReportEntry>): List<ReportEntry> = if (isEmpty) entries else entries.filter(::matches)

    /** Adds the id to its list, or takes it out if it's there. */
    fun toggle(kind: Kind, id: String): ReportFilter {
        fun Set<String>.flip() = if (id in this) this - id else this + id
        return when (kind) {
            Kind.ACCOUNT -> copy(accounts = accounts.flip())
            Kind.CATEGORY -> copy(categories = categories.flip())
            Kind.TAG -> copy(tags = tags.flip())
            Kind.PERSON -> copy(people = people.flip())
        }
    }

    /** How a main category shows in the filter sheet (issue 192): not picked, all of it, or only some subcategories. */
    enum class Pick { NONE, ALL, SOME }

    fun pickOf(top: String, subs: Collection<String>): Pick = when {
        top in categories -> Pick.ALL
        subs.any { it in categories } -> Pick.SOME
        else -> Pick.NONE
    }

    /** Tapping a main category: picks all of it, or clears it (and any of its subcategories) when it's picked at all. */
    fun tapTop(top: String, subs: Collection<String>): ReportFilter =
        if (pickOf(top, subs) == Pick.NONE) copy(categories = categories + top) else copy(categories = categories - top - subs.toSet())

    /**
     * Tapping a subcategory narrows its main category: "all of Food" becomes "just Groceries". Untapping the last one
     * leaves nothing of that category picked.
     */
    fun tapSub(top: String, sub: String): ReportFilter =
        if (sub in categories) copy(categories = categories - sub) else copy(categories = categories - top + sub)

    /** The short line under a section's name: "All", or the picked names. */
    companion object {
        fun summary(picked: List<String>, none: String): String = when {
            picked.isEmpty() -> none
            picked.size <= 2 -> picked.joinToString(", ")
            else -> picked.take(2).joinToString(", ") + " and ${picked.size - 2} more"
        }
    }

    enum class Kind { ACCOUNT, CATEGORY, TAG, PERSON }
}
