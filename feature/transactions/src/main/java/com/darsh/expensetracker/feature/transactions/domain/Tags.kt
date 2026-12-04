package com.darsh.expensetracker.feature.transactions.domain

/** A tag as the rules see it (spec 2.3). */
data class TagItem(
    val id: String,
    val name: String,
    val color: String?,
    val is80C: Boolean,
    val entryCount: Int = 0,
)

/** The rules for tags (spec 2.3). Plain Kotlin, so they can be tested without a phone. */
object TagRules {
    /** The tax section value stored for tags marked as 80C. */
    const val SECTION_80C = "80C"

    /** "  Goa   trip " becomes "Goa trip". Case is kept as typed, but compared without it. */
    fun clean(name: String): String = name.trim().replace(Regex("\\s+"), " ")

    fun sameName(a: String, b: String): Boolean = clean(a).equals(clean(b), ignoreCase = true)

    /** An error to show, or null if the name can be used. */
    fun nameError(name: String, others: List<TagItem>, exceptId: String? = null): String? {
        val cleaned = clean(name)
        if (cleaned.isEmpty()) return "Give the tag a name."
        if (cleaned.length > 30) return "Keep tags under 30 letters."
        return if (others.any { it.id != exceptId && sameName(it.name, cleaned) }) "There's already a tag called \"$cleaned\"." else null
    }

    /** The existing tag this typed text means, if any: "goa" finds "Goa". */
    fun existing(typed: String, tags: List<TagItem>): TagItem? = tags.firstOrNull { sameName(it.name, typed) }

    /** Suggestions while typing: names starting with the text first, then names containing it. */
    fun suggestions(typed: String, tags: List<TagItem>, limit: Int = 5): List<TagItem> {
        val q = clean(typed).lowercase()
        if (q.isEmpty()) return emptyList()
        val starts = tags.filter { it.name.lowercase().startsWith(q) }
        val contains = tags.filter { it !in starts && it.name.lowercase().contains(q) }
        return (starts.sortedBy { it.name.lowercase() } + contains.sortedBy { it.name.lowercase() }).take(limit)
    }
}
