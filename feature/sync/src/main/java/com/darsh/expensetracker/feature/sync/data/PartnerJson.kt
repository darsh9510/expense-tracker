package com.darsh.expensetracker.feature.sync.data

import com.darsh.expensetracker.feature.sync.domain.PartnerSnapshot
import org.json.JSONArray
import org.json.JSONObject

/** The shared copy as JSON, for the cloud row and the saved copy on the partner's phone (specs 19.2, 19.3). */
object PartnerJson {
    const val VERSION = 1

    fun write(s: PartnerSnapshot): String = JSONObject()
        .put("v", VERSION)
        .put("name", s.name)
        .put("updatedAt", s.updatedAt)
        .put("accounts", JSONArray(s.accounts.map { a ->
            JSONObject().put("id", a.id).put("name", a.name).put("type", a.type).put("icon", a.icon).put("color", a.color).put("balance", a.balancePaise)
        }))
        .put("entries", JSONArray(s.entries.map { e ->
            JSONObject().put("id", e.id).put("account", e.accountId).put("date", e.date).put("title", e.title).put("note", e.note ?: JSONObject.NULL).put("change", e.changePaise)
        }))
        .put("month", s.month?.let { m ->
            JSONObject().put("label", m.label).put("dates", m.dates ?: JSONObject.NULL).put("spent", m.spentPaise)
                .put("top", JSONArray(m.top.map { JSONObject().put("name", it.name).put("paise", it.paise) }))
        } ?: JSONObject.NULL)
        .put("budgets", JSONArray(s.budgets.map { b ->
            JSONObject().put("name", b.name).put("spent", b.spentPaise).put("limit", b.limitPaise).put("pace", b.paceText ?: JSONObject.NULL)
        }))
        .toString()

    fun read(text: String): PartnerSnapshot {
        val o = JSONObject(text)
        fun JSONObject.optText(key: String): String? = if (isNull(key)) null else optString(key)
        fun <T> JSONArray?.list(f: (JSONObject) -> T): List<T> = if (this == null) emptyList() else (0 until length()).map { f(getJSONObject(it)) }
        return PartnerSnapshot(
            name = o.optString("name"),
            updatedAt = o.optLong("updatedAt"),
            accounts = o.optJSONArray("accounts").list { PartnerSnapshot.Account(it.getString("id"), it.getString("name"), it.optString("type"), it.optString("icon"), it.optString("color"), it.getLong("balance")) },
            entries = o.optJSONArray("entries").list { PartnerSnapshot.Entry(it.getString("id"), it.getString("account"), it.getString("date"), it.getString("title"), it.optText("note"), it.getLong("change")) },
            month = o.optJSONObject("month")?.let { m ->
                PartnerSnapshot.Month(m.getString("label"), m.optText("dates"), m.getLong("spent"), m.optJSONArray("top").list { PartnerSnapshot.Line(it.getString("name"), it.getLong("paise")) })
            },
            budgets = o.optJSONArray("budgets").list { PartnerSnapshot.Budget(it.getString("name"), it.getLong("spent"), it.getLong("limit"), it.optText("pace")) },
        )
    }
}
