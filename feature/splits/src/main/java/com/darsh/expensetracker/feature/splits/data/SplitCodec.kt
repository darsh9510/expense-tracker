package com.darsh.expensetracker.feature.splits.data

import com.darsh.expensetracker.feature.splits.domain.SplitMethod
import com.darsh.expensetracker.feature.splits.domain.SplitPart
import com.darsh.expensetracker.feature.splits.domain.SplitPlan
import org.json.JSONArray
import org.json.JSONObject

/** A split as JSON, for edit history snapshots and templates. */
object SplitCodec {
    fun toJson(p: SplitPlan): JSONObject = JSONObject().apply {
        put("method", p.method.name)
        put("parts", JSONArray(p.parts.map { JSONObject().put("person_id", it.personId ?: JSONObject.NULL).put("value", it.value) }))
        put("paid_by", p.paidBy ?: JSONObject.NULL)
        put("event_id", p.eventId ?: JSONObject.NULL)
    }

    fun fromJson(o: JSONObject): SplitPlan {
        val arr = o.getJSONArray("parts")
        return SplitPlan(
            method = SplitMethod.from(o.getString("method")),
            parts = List(arr.length()) { i ->
                val part = arr.getJSONObject(i)
                SplitPart(if (part.isNull("person_id")) null else part.getString("person_id"), part.getLong("value"))
            },
            paidBy = if (o.isNull("paid_by")) null else o.getString("paid_by"),
            eventId = if (o.isNull("event_id")) null else o.getString("event_id"),
        )
    }
}
