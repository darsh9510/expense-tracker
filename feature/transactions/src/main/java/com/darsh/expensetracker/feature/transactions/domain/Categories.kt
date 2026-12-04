package com.darsh.expensetracker.feature.transactions.domain

/** Whether a category is for money going out or coming in (spec 2.2). */
enum class CategoryKind(val label: String) {
    EXPENSE("Expense"),
    INCOME("Income");

    companion object {
        fun from(value: String): CategoryKind = entries.firstOrNull { it.name == value } ?: EXPENSE
    }
}

/** A category row as the rules see it. Plain Kotlin, so it can be tested without a phone. */
data class CategoryItem(
    val id: String,
    val name: String,
    val kind: CategoryKind,
    val parentId: String?,
    val icon: String,
    val color: String,
    val isArchived: Boolean,
    val sortOrder: Int,
    val entryCount: Int = 0,
) {
    val isSubcategory: Boolean get() = parentId != null
}

/** A top-level category with its subcategories, in display order. */
data class CategoryGroup(val category: CategoryItem, val subcategories: List<CategoryItem>)

/** One entry of the starting set. Ids are fixed so later releases can find them. */
data class StarterCategory(
    val id: String,
    val name: String,
    val kind: CategoryKind,
    val icon: String,
    val color: String,
    val subcategories: List<Pair<String, String>> = emptyList(), // (id, name)
)

/** The starting set created on first launch (spec 2.2). */
object StarterCategories {
    const val SALARY_ID = "cat_salary"
    const val ALLOWANCE_ID = "cat_allowance"

    /** Renamable but never deletable: v0.4 income tracking uses them. */
    val PROTECTED_IDS: Set<String> = setOf(SALARY_ID, ALLOWANCE_ID)

    private fun subs(parent: String, vararg names: String): List<Pair<String, String>> =
        names.map { "cat_${parent}_" + it.lowercase().replace(Regex("[^a-z]+"), "_").trim('_') to it }

    val all: List<StarterCategory> = listOf(
        StarterCategory("cat_food", "Food", CategoryKind.EXPENSE, "Food", "#EF6C00", subs("food", "Groceries", "Eating out", "Snacks")),
        StarterCategory("cat_transport", "Transport", CategoryKind.EXPENSE, "Transport", "#1565C0",
            subs("transport", "Fuel", "Metro and bus", "Cab and auto", "Parking")),
        StarterCategory("cat_shopping", "Shopping", CategoryKind.EXPENSE, "Shopping", "#AD1457",
            subs("shopping", "Clothes", "Electronics", "Home")),
        StarterCategory("cat_bills", "Bills", CategoryKind.EXPENSE, "Bills", "#455A64",
            subs("bills", "Mobile", "Internet", "Electricity", "Rent")),
        StarterCategory("cat_health", "Health", CategoryKind.EXPENSE, "Health", "#C62828", subs("health", "Medicines", "Doctor")),
        StarterCategory("cat_entertainment", "Entertainment", CategoryKind.EXPENSE, "Entertainment", "#6A1B9A",
            subs("entertainment", "Movies", "Subscriptions", "Outings")),
        StarterCategory("cat_education", "Education", CategoryKind.EXPENSE, "Education", "#283593"),
        StarterCategory("cat_personal_care", "Personal care", CategoryKind.EXPENSE, "PersonalCare", "#00838F"),
        StarterCategory("cat_gifts", "Gifts", CategoryKind.EXPENSE, "Gifts", "#F9A825"),
        StarterCategory("cat_travel", "Travel", CategoryKind.EXPENSE, "Travel", "#2E7D32"),
        StarterCategory("cat_other", "Other", CategoryKind.EXPENSE, "Category", "#6D4C41"),
        StarterCategory(SALARY_ID, "Salary", CategoryKind.INCOME, "Salary", "#2E7D32"),
        StarterCategory(ALLOWANCE_ID, "Allowance from dad", CategoryKind.INCOME, "Family", "#00838F"),
        StarterCategory("cat_interest", "Interest", CategoryKind.INCOME, "Interest", "#1565C0"),
        StarterCategory("cat_cashback", "Cashback and rewards", CategoryKind.INCOME, "Cashback", "#F9A825"),
        StarterCategory("cat_other_income", "Other income", CategoryKind.INCOME, "Income", "#37474F"),
    )
}

/** The rules for categories (spec 2.2). */
object CategoryRules {

    /**
     * Checks a name before saving. [siblings] are the other categories with the same kind and parent.
     * Returns an error to show, or null when the name is fine.
     */
    fun nameError(name: String, siblings: List<CategoryItem>, exceptId: String? = null): String? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return "Give it a name."
        if (trimmed.length > 40) return "Keep the name under 40 letters."
        val clash = siblings.any { it.id != exceptId && it.name.trim().equals(trimmed, ignoreCase = true) }
        return if (clash) "\"$trimmed\" already exists here." else null
    }

    /** Only two levels: a subcategory can't have subcategories of its own. */
    fun canHoldSubcategories(parent: CategoryItem): Boolean = !parent.isSubcategory

    /** Where a subcategory can move: any other top-level category of the same kind. */
    fun moveTargets(sub: CategoryItem, all: List<CategoryItem>): List<CategoryItem> =
        if (!sub.isSubcategory) emptyList()
        else all.filter { !it.isSubcategory && it.kind == sub.kind && it.id != sub.parentId && !it.isArchived }
            .sortedBy { it.sortOrder }

    /** Salary and Allowance can't be deleted, and nothing with entries or subcategories can be. */
    fun canDelete(item: CategoryItem, all: List<CategoryItem>): Boolean =
        item.id !in StarterCategories.PROTECTED_IDS &&
            item.entryCount == 0 &&
            all.none { it.parentId == item.id }

    /**
     * Groups categories into a tree for one kind. With [forPicker], archived categories are left out,
     * and so are the subcategories of an archived category.
     */
    fun tree(all: List<CategoryItem>, kind: CategoryKind, forPicker: Boolean): List<CategoryGroup> {
        val ofKind = all.filter { it.kind == kind && (!forPicker || !it.isArchived) }
        return ofKind.filter { !it.isSubcategory }
            .sortedWith(compareBy({ it.sortOrder }, { it.name }))
            .map { parent ->
                CategoryGroup(parent, ofKind.filter { it.parentId == parent.id }.sortedWith(compareBy({ it.sortOrder }, { it.name })))
            }
    }

    /** Moves [id] one place up or down among [ids]. Returns the same list if it can't move. */
    fun move(ids: List<String>, id: String, up: Boolean): List<String> {
        val i = ids.indexOf(id)
        val j = if (up) i - 1 else i + 1
        if (i < 0 || j !in ids.indices) return ids
        return ids.toMutableList().also { it[i] = ids[j]; it[j] = ids[i] }
    }
}
