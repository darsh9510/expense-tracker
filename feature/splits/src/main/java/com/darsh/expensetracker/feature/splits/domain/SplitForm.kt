package com.darsh.expensetracker.feature.splits.domain

import com.darsh.expensetracker.core.common.Money

/**
 * The split part of the entry screen as typed (spec 3.3). [people] are the others, in the order picked;
 * you come first when [includeMe]. [inputs] holds each box's text, keyed by person id or [ME].
 */
data class SplitForm(
    val method: SplitMethod = SplitMethod.EQUAL,
    val includeMe: Boolean = true,
    val people: List<String> = emptyList(),
    val inputs: Map<String, String> = emptyMap(),
    val paidBy: String? = null,
    val eventId: String? = null,
    /**
     * Someone else paid and you only know your share (spec 3.4): the amount box is your share,
     * saved as your part of an unknown total.
     */
    val onlyMyShare: Boolean = false,
) {
    /** Everyone in order, as input keys: [ME] first when you're in, then the others. */
    val keys: List<String> get() = (if (includeMe) listOf(ME) else emptyList()) + people

    /** The split as saved. [totalPaise] is the amount typed, needed only for "just my share". */
    fun toPlan(totalPaise: Long = 0): SplitPlan =
        if (onlyMyShare && paidBy != null) {
            SplitPlan(SplitMethod.EXACT, listOf(SplitPart(null, totalPaise), SplitPart(paidBy, 0)), paidBy, eventId)
        } else {
            SplitPlan(
                method = method,
                parts = keys.map { key -> SplitPart(if (key == ME) null else key, if (method == SplitMethod.EQUAL) 1 else valueOf(inputs[key])) },
                paidBy = paidBy,
                eventId = eventId,
            )
        }

    fun withPerson(id: String): SplitForm = if (id in people) this else copy(people = people + id)

    /** Several people picked at once (D-43), in the order they were ticked, skipping anyone already in. */
    fun withPeople(ids: List<String>): SplitForm = ids.fold(this) { form, id -> form.withPerson(id) }

    fun withoutPerson(id: String): SplitForm = copy(people = people - id, inputs = inputs - id)

    /** You can leave yourself out only when you paid for the others (spec 3.3). */
    fun withMe(included: Boolean): SplitForm = copy(includeMe = included || paidBy != null, inputs = if (included) inputs else inputs - ME)

    /** Someone else paid: you're always in, since only your part is tracked (spec 3.4). */
    fun withPaidBy(personId: String?): SplitForm =
        copy(paidBy = personId, includeMe = includeMe || personId != null, onlyMyShare = onlyMyShare && personId != null)
            .let { f -> personId?.let(f::withPerson) ?: f }

    /** A new method starts with sensible boxes: Shares 1 each, the rest empty. */
    fun withMethod(m: SplitMethod): SplitForm =
        if (m == method) this else copy(method = m, inputs = if (m == SplitMethod.SHARES) keys.associateWith { "1" } else emptyMap())

    fun withInput(key: String, text: String): SplitForm = copy(inputs = inputs + (key to text))

    companion object {
        /** The input key for you. */
        const val ME = "me"

        /** Typed text in hundredths ("2" → 200, "33.33" → 3333). Text that isn't a number counts as 0. */
        fun valueOf(text: String?): Long = text?.let { Money.parse(it) } ?: 0

        /** A saved split back in its boxes, exactly as typed (spec 3.3). */
        fun from(plan: SplitPlan): SplitForm =
            if (plan.paidBy != null && plan.method == SplitMethod.EXACT && plan.parts.all { it.personId == null || it.value == 0L } && plan.parts.size == 2) {
                SplitForm(people = listOf(plan.paidBy), paidBy = plan.paidBy, eventId = plan.eventId, onlyMyShare = true)
            } else {
                fullForm(plan)
            }

        private fun fullForm(plan: SplitPlan): SplitForm = SplitForm(
            method = plan.method,
            includeMe = plan.includesMe,
            people = plan.people,
            inputs = if (plan.method == SplitMethod.EQUAL) emptyMap()
            else plan.parts.associate { (it.personId ?: ME) to textOf(it.value) },
            paidBy = plan.paidBy,
            eventId = plan.eventId,
        )

        /** 200 → "2", 3333 → "33.33", 49950 → "499.5". */
        fun textOf(hundredths: Long): String {
            val whole = hundredths / 100
            val rest = hundredths % 100
            return when {
                rest == 0L -> whole.toString()
                rest % 10 == 0L -> "$whole.${rest / 10}"
                else -> "$whole.${rest.toString().padStart(2, '0')}"
            }
        }
    }
}
