package com.darsh.expensetracker.feature.transactions.data

import com.darsh.expensetracker.feature.splits.data.SplitCodec
import com.darsh.expensetracker.feature.transactions.domain.EntryDraft
import com.darsh.expensetracker.feature.transactions.domain.EntryType
import org.json.JSONArray
import org.json.JSONObject

/** Turns an [EntryDraft] into the JSON kept in `templates.entry` and `recurring_rules.entry`, and back. */
object DraftCodec {

    fun encode(d: EntryDraft): String = JSONObject().apply {
        put("type", d.type.name)
        put("amount_paise", d.amountPaise ?: JSONObject.NULL)
        put("category_id", d.categoryId ?: JSONObject.NULL)
        put("subcategory_id", d.subcategoryId ?: JSONObject.NULL)
        put("account_id", d.accountId ?: JSONObject.NULL)
        put("to_account_id", d.toAccountId ?: JSONObject.NULL)
        put("note", d.note ?: JSONObject.NULL)
        put("tags", JSONArray(d.tags))
        d.split?.let { put("split", SplitCodec.toJson(it)) }
    }.toString()

    fun decode(json: String): EntryDraft {
        val o = JSONObject(json)
        fun str(key: String): String? = if (o.isNull(key)) null else o.optString(key)
        return EntryDraft(
            type = EntryType.from(o.optString("type")),
            amountPaise = if (o.isNull("amount_paise")) null else o.getLong("amount_paise"),
            categoryId = str("category_id"),
            subcategoryId = str("subcategory_id"),
            accountId = str("account_id"),
            toAccountId = str("to_account_id"),
            note = str("note"),
            tags = o.optJSONArray("tags")?.let { arr -> List(arr.length()) { arr.getString(it) } }.orEmpty(),
            split = o.optJSONObject("split")?.let(SplitCodec::fromJson),
        )
    }
}
