package com.darsh.expensetracker.core.database.sync

/**
 * Which parts of the phone database have a cloud copy (spec 7.1, docs/DATABASE.md section 12).
 * Every other table and column is synced. CloudSchemaTest checks supabase/migrations against this.
 */
object CloudTables {
    /**
     * Every synced table, in the order sync goes through them (spec 7.4): lists such as accounts and
     * categories before the entries that point at them, and rules (recurring entries, subscriptions, SIPs)
     * after the entries they already made, so a job running during a restore never makes an entry twice (spec 7.6).
     * CloudSchemaTest checks nothing is missing.
     */
    /**
     * Cloud tables with no phone table: Partner mode's links and shared copies (specs 19.1 and 19.2). Sync never
     * downloads them into your own data; only the partner feature reads them.
     */
    val CLOUD_ONLY_TABLES = setOf("partners", "partner_snapshots")

    val SYNC_ORDER = listOf(
        "settings", "accounts", "credit_cards", "categories", "tags", "people", "events",
        "transactions", "transaction_tags", "transaction_history", "splits", "split_shares", "ledger_entries",
        "funds", "fund_transactions",
        "recurring_rules", "templates", "subscriptions", "income_sources", "sips", "sip_versions", "sip_version_funds",
        "budgets", "budget_alerts", "savings_goals", "goal_contributions", "net_worth_snapshots",
        "ai_reports", "ai_chat_messages", "reminders",
    )

    /** Tables that never leave the phone. */
    val PHONE_ONLY_TABLES = setOf("nav_history", "sync_state", "sync_tombstones", "transactions_fts")

    /** Columns that never leave the phone, by table. `sync_status` is phone-only in every table. */
    val PHONE_ONLY_COLUMNS: Map<String, Set<String>> = mapOf("people" to setOf("contact_key"))

    const val SYNC_STATUS = "sync_status"

    /** Cloud-only column: when Supabase last saved the row, in milliseconds by its own clock. */
    const val SERVER_UPDATED_AT = "server_updated_at"

    /** Settings that describe this phone's cloud sign-in. A backup restore keeps the current ones (spec 7.3). */
    val SESSION_SETTING_KEYS = setOf(
        "cloud_user_id", "cloud_email", "cloud_access_token", "cloud_refresh_token", "cloud_expires_at", "data_owner_id",
    )

    fun isPhoneOnly(table: String, column: String): Boolean =
        column == SYNC_STATUS || PHONE_ONLY_COLUMNS[table]?.contains(column) == true
}
