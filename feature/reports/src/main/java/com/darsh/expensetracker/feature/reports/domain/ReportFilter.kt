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

    enum class Kind { ACCOUNT, CATEGORY, TAG, PERSON }
}
