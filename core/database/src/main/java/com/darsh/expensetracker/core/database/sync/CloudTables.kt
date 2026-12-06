package com.darsh.expensetracker.core.database.sync

/**
 * Which parts of the phone database have a cloud copy (spec 7.1, docs/DATABASE.md section 12).
 * Every other table and column is synced. CloudSchemaTest checks supabase/migrations against this.
 */
object CloudTables {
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
