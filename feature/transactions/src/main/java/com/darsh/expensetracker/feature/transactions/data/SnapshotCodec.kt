package com.darsh.expensetracker.feature.transactions.data

import com.darsh.expensetracker.core.database.entity.TransactionEntity
import com.darsh.expensetracker.feature.splits.data.SplitCodec
import com.darsh.expensetracker.feature.splits.domain.SplitPlan
import com.darsh.expensetracker.feature.transactions.domain.EntrySnapshot
import org.json.JSONArray
import org.json.JSONObject

/** Turns an entry into the JSON kept in `transaction_history.snapshot`, and back (spec 2.9). */
object SnapshotCodec {

    fun of(t: TransactionEntity, tagNames: List<String>, automatic: Boolean = false, split: SplitPlan? = null) = EntrySnapshot(
        type = t.type, amountPaise = t.amountPaise, date = t.date, time = t.time, accountId = t.accountId,
        toAccountId = t.toAccountId, categoryId = t.categoryId, subcategoryId = t.subcategoryId, note = t.note,
        refundOfId = t.refundOfId, tags = tagNames, automatic = automatic, split = split,
    )

    fun encode(s: EntrySnapshot): String = JSONObject().apply {
        put("type", s.type)
        put("amount_paise", s.amountPaise)
        put("date", s.date)
        put("time", s.time ?: JSONObject.NULL)
        put("account_id", s.accountId ?: JSONObject.NULL)
        put("to_account_id", s.toAccountId ?: JSONObject.NULL)
        put("category_id", s.categoryId ?: JSONObject.NULL)
        put("subcategory_id", s.subcategoryId ?: JSONObject.NULL)
        put("note", s.note ?: JSONObject.NULL)
        put("refund_of_id", s.refundOfId ?: JSONObject.NULL)
        put("tags", JSONArray(s.tags))
        put("automatic", s.automatic)
        s.split?.let { put("split", SplitCodec.toJson(it)) }
    }.toString()

    fun decode(json: String): EntrySnapshot {
        val o = JSONObject(json)
        fun str(key: String): String? = if (o.isNull(key)) null else o.optString(key)
        val tags = o.optJSONArray("tags")?.let { arr -> List(arr.length()) { arr.getString(it) } }.orEmpty()
        return EntrySnapshot(
            type = o.getString("type"), amountPaise = o.getLong("amount_paise"), date = o.getString("date"),
            time = str("time"), accountId = str("account_id"), toAccountId = str("to_account_id"),
            categoryId = str("category_id"), subcategoryId = str("subcategory_id"), note = str("note"),
            refundOfId = str("refund_of_id"), tags = tags, automatic = o.optBoolean("automatic", false),
            split = o.optJSONObject("split")?.let(SplitCodec::fromJson),
        )
    }
}
