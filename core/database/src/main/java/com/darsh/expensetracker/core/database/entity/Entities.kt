package com.darsh.expensetracker.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.darsh.expensetracker.core.common.AppInfo

// Every table from docs/DATABASE.md, one class per table.
// This file is generated from the table list in docs/DATABASE.md: keep the two in step.
// Shared columns (section 1): id, user_id, created_at, updated_at, is_deleted, deleted_at, sync_status.

/** Table `accounts`. See docs/DATABASE.md. */
@Entity(
    tableName = "accounts",
    indices = [
        Index(value = ["sync_status"]),
    ],
)
data class AccountEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "user_id") val userId: String = AppInfo.LOCAL_USER_ID,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "sync_status") val syncStatus: String = SyncStatus.PENDING,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "type") val type: String,
    @ColumnInfo(name = "icon") val icon: String,
    @ColumnInfo(name = "color") val color: String,
    @ColumnInfo(name = "opening_balance_paise") val openingBalancePaise: Long,
    @ColumnInfo(name = "opening_date") val openingDate: String,
    @ColumnInfo(name = "include_in_net_worth") val includeInNetWorth: Boolean,
    @ColumnInfo(name = "is_archived") val isArchived: Boolean,
    @ColumnInfo(name = "sort_order") val sortOrder: Int,
)

/** Table `credit_cards`. See docs/DATABASE.md. */
@Entity(
    tableName = "credit_cards",
    indices = [
        Index(value = ["account_id"], unique = true),
        Index(value = ["sync_status"]),
    ],
)
data class CreditCardEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "user_id") val userId: String = AppInfo.LOCAL_USER_ID,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "sync_status") val syncStatus: String = SyncStatus.PENDING,
    @ColumnInfo(name = "account_id") val accountId: String,
    @ColumnInfo(name = "statement_day") val statementDay: Int,
    @ColumnInfo(name = "due_day") val dueDay: Int,
    @ColumnInfo(name = "credit_limit_paise") val creditLimitPaise: Long?,
    @ColumnInfo(name = "reminder_days_before") val reminderDaysBefore: Int,
)

/** Table `categories`. See docs/DATABASE.md. */
@Entity(
    tableName = "categories",
    indices = [
        Index(value = ["parent_id"]),
        Index(value = ["sync_status"]),
    ],
)
data class CategoryEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "user_id") val userId: String = AppInfo.LOCAL_USER_ID,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "sync_status") val syncStatus: String = SyncStatus.PENDING,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "kind") val kind: String,
    @ColumnInfo(name = "parent_id") val parentId: String?,
    @ColumnInfo(name = "icon") val icon: String,
    @ColumnInfo(name = "color") val color: String,
    @ColumnInfo(name = "is_archived") val isArchived: Boolean,
    @ColumnInfo(name = "sort_order") val sortOrder: Int,
)

/** Table `tags`. See docs/DATABASE.md. */
@Entity(
    tableName = "tags",
    indices = [
        Index(value = ["name"]),
        Index(value = ["sync_status"]),
    ],
)
data class TagEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "user_id") val userId: String = AppInfo.LOCAL_USER_ID,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "sync_status") val syncStatus: String = SyncStatus.PENDING,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "color") val color: String?,
    @ColumnInfo(name = "tax_section") val taxSection: String?,
)

/** Table `transactions`. See docs/DATABASE.md. */
@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["date"]),
        Index(value = ["account_id", "date"]),
        Index(value = ["to_account_id"]),
        Index(value = ["category_id", "date"]),
        Index(value = ["subcategory_id"]),
        Index(value = ["refund_of_id"]),
        Index(value = ["type", "date"]),
        Index(value = ["person_id"]),
        Index(value = ["paid_by_person_id"]),
        Index(value = ["sync_status"]),
    ],
)
data class TransactionEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "user_id") val userId: String = AppInfo.LOCAL_USER_ID,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "sync_status") val syncStatus: String = SyncStatus.PENDING,
    @ColumnInfo(name = "type") val type: String,
    @ColumnInfo(name = "amount_paise") val amountPaise: Long,
    @ColumnInfo(name = "my_share_paise") val mySharePaise: Long,
    @ColumnInfo(name = "date") val date: String,
    @ColumnInfo(name = "time") val time: String?,
    @ColumnInfo(name = "account_id") val accountId: String?,
    @ColumnInfo(name = "to_account_id") val toAccountId: String?,
    @ColumnInfo(name = "category_id") val categoryId: String?,
    @ColumnInfo(name = "subcategory_id") val subcategoryId: String?,
    @ColumnInfo(name = "note") val note: String?,
    @ColumnInfo(name = "direction") val direction: String?,
    @ColumnInfo(name = "person_id") val personId: String?,
    @ColumnInfo(name = "paid_by_person_id") val paidByPersonId: String?,
    @ColumnInfo(name = "refund_of_id") val refundOfId: String?,
    @ColumnInfo(name = "recurring_rule_id") val recurringRuleId: String?,
    @ColumnInfo(name = "subscription_id") val subscriptionId: String?,
    @ColumnInfo(name = "income_source_id") val incomeSourceId: String?,
    @ColumnInfo(name = "sip_id") val sipId: String?,
)

/** Table `transaction_tags`. See docs/DATABASE.md. */
@Entity(
    tableName = "transaction_tags",
    indices = [
        Index(value = ["transaction_id", "tag_id"], unique = true),
        Index(value = ["tag_id"]),
        Index(value = ["sync_status"]),
    ],
)
data class TransactionTagEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "user_id") val userId: String = AppInfo.LOCAL_USER_ID,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "sync_status") val syncStatus: String = SyncStatus.PENDING,
    @ColumnInfo(name = "transaction_id") val transactionId: String,
    @ColumnInfo(name = "tag_id") val tagId: String,
)

/** Table `transaction_history`. See docs/DATABASE.md. */
@Entity(
    tableName = "transaction_history",
    indices = [
        Index(value = ["transaction_id", "version"]),
        Index(value = ["sync_status"]),
    ],
)
data class TransactionHistoryEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "user_id") val userId: String = AppInfo.LOCAL_USER_ID,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "sync_status") val syncStatus: String = SyncStatus.PENDING,
    @ColumnInfo(name = "transaction_id") val transactionId: String,
    @ColumnInfo(name = "version") val version: Int,
    @ColumnInfo(name = "action") val action: String,
    @ColumnInfo(name = "snapshot") val snapshot: String,
)

/** Table `recurring_rules`. See docs/DATABASE.md. */
@Entity(
    tableName = "recurring_rules",
    indices = [
        Index(value = ["next_date"]),
        Index(value = ["sync_status"]),
    ],
)
data class RecurringRuleEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "user_id") val userId: String = AppInfo.LOCAL_USER_ID,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "sync_status") val syncStatus: String = SyncStatus.PENDING,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "entry") val entry: String,
    @ColumnInfo(name = "frequency") val frequency: String,
    @ColumnInfo(name = "interval") val interval: Int,
    @ColumnInfo(name = "day_of_month") val dayOfMonth: Int?,
    @ColumnInfo(name = "day_of_week") val dayOfWeek: Int?,
    @ColumnInfo(name = "start_date") val startDate: String,
    @ColumnInfo(name = "end_date") val endDate: String?,
    @ColumnInfo(name = "next_date") val nextDate: String,
    @ColumnInfo(name = "mode") val mode: String,
    @ColumnInfo(name = "is_paused") val isPaused: Boolean,
)

/** Table `templates`. See docs/DATABASE.md. */
@Entity(
    tableName = "templates",
    indices = [
        Index(value = ["sync_status"]),
    ],
)
data class TemplateEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "user_id") val userId: String = AppInfo.LOCAL_USER_ID,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "sync_status") val syncStatus: String = SyncStatus.PENDING,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "entry") val entry: String,
    @ColumnInfo(name = "use_count") val useCount: Int,
    @ColumnInfo(name = "sort_order") val sortOrder: Int,
)

/** Table `people`. See docs/DATABASE.md. */
@Entity(
    tableName = "people",
    indices = [
        Index(value = ["sync_status"]),
    ],
)
data class PersonEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "user_id") val userId: String = AppInfo.LOCAL_USER_ID,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "sync_status") val syncStatus: String = SyncStatus.PENDING,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "phone") val phone: String?,
    @ColumnInfo(name = "contact_key") val contactKey: String?,
    @ColumnInfo(name = "note") val note: String?,
    @ColumnInfo(name = "is_archived") val isArchived: Boolean,
)

/** Table `events`. See docs/DATABASE.md. */
@Entity(
    tableName = "events",
    indices = [
        Index(value = ["sync_status"]),
    ],
)
data class EventEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "user_id") val userId: String = AppInfo.LOCAL_USER_ID,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "sync_status") val syncStatus: String = SyncStatus.PENDING,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "start_date") val startDate: String?,
    @ColumnInfo(name = "end_date") val endDate: String?,
    @ColumnInfo(name = "note") val note: String?,
    @ColumnInfo(name = "is_archived") val isArchived: Boolean,
)

/** Table `splits`. See docs/DATABASE.md. */
@Entity(
    tableName = "splits",
    indices = [
        Index(value = ["transaction_id"], unique = true),
        Index(value = ["event_id"]),
        Index(value = ["sync_status"]),
    ],
)
data class SplitEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "user_id") val userId: String = AppInfo.LOCAL_USER_ID,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "sync_status") val syncStatus: String = SyncStatus.PENDING,
    @ColumnInfo(name = "transaction_id") val transactionId: String,
    @ColumnInfo(name = "method") val method: String,
    @ColumnInfo(name = "event_id") val eventId: String?,
)

/** Table `split_shares`. See docs/DATABASE.md. */
@Entity(
    tableName = "split_shares",
    indices = [
        Index(value = ["split_id"]),
        Index(value = ["sync_status"]),
    ],
)
data class SplitShareEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "user_id") val userId: String = AppInfo.LOCAL_USER_ID,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "sync_status") val syncStatus: String = SyncStatus.PENDING,
    @ColumnInfo(name = "split_id") val splitId: String,
    @ColumnInfo(name = "person_id") val personId: String?,
    @ColumnInfo(name = "input_value") val inputValue: Long,
    @ColumnInfo(name = "share_paise") val sharePaise: Long,
)

/** Table `ledger_entries`. See docs/DATABASE.md. */
@Entity(
    tableName = "ledger_entries",
    indices = [
        Index(value = ["person_id", "date"]),
        Index(value = ["event_id"]),
        Index(value = ["transaction_id"]),
        Index(value = ["sync_status"]),
    ],
)
data class LedgerEntryEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "user_id") val userId: String = AppInfo.LOCAL_USER_ID,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "sync_status") val syncStatus: String = SyncStatus.PENDING,
    @ColumnInfo(name = "person_id") val personId: String,
    @ColumnInfo(name = "amount_paise") val amountPaise: Long,
    @ColumnInfo(name = "kind") val kind: String,
    @ColumnInfo(name = "date") val date: String,
    @ColumnInfo(name = "transaction_id") val transactionId: String?,
    @ColumnInfo(name = "split_id") val splitId: String?,
    @ColumnInfo(name = "event_id") val eventId: String?,
    @ColumnInfo(name = "note") val note: String?,
)

/** Table `subscriptions`. See docs/DATABASE.md. */
@Entity(
    tableName = "subscriptions",
    indices = [
        Index(value = ["next_due_date"]),
        Index(value = ["sync_status"]),
    ],
)
data class SubscriptionEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "user_id") val userId: String = AppInfo.LOCAL_USER_ID,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "sync_status") val syncStatus: String = SyncStatus.PENDING,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "amount_paise") val amountPaise: Long,
    @ColumnInfo(name = "billing_cycle") val billingCycle: String,
    @ColumnInfo(name = "next_due_date") val nextDueDate: String,
    @ColumnInfo(name = "account_id") val accountId: String,
    @ColumnInfo(name = "category_id") val categoryId: String?,
    @ColumnInfo(name = "subcategory_id") val subcategoryId: String?,
    @ColumnInfo(name = "auto_create") val autoCreate: Boolean,
    @ColumnInfo(name = "reminder_days_before") val reminderDaysBefore: Int,
    @ColumnInfo(name = "is_active") val isActive: Boolean,
    @ColumnInfo(name = "note") val note: String?,
)

/** Table `income_sources`. See docs/DATABASE.md. */
@Entity(
    tableName = "income_sources",
    indices = [
        Index(value = ["sync_status"]),
    ],
)
data class IncomeSourceEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "user_id") val userId: String = AppInfo.LOCAL_USER_ID,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "sync_status") val syncStatus: String = SyncStatus.PENDING,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "kind") val kind: String,
    @ColumnInfo(name = "expected_amount_paise") val expectedAmountPaise: Long?,
    @ColumnInfo(name = "account_id") val accountId: String?,
    @ColumnInfo(name = "category_id") val categoryId: String,
    @ColumnInfo(name = "recurring_rule_id") val recurringRuleId: String?,
)

/** Table `funds`. See docs/DATABASE.md. */
@Entity(
    tableName = "funds",
    indices = [
        Index(value = ["amfi_code"]),
        Index(value = ["sync_status"]),
    ],
)
data class FundEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "user_id") val userId: String = AppInfo.LOCAL_USER_ID,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "sync_status") val syncStatus: String = SyncStatus.PENDING,
    @ColumnInfo(name = "amfi_code") val amfiCode: String,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "fund_house") val fundHouse: String?,
    @ColumnInfo(name = "is_elss") val isElss: Boolean,
    /** Version 3 (spec 6.5): the investment account the fund sits in, so net worth can value it at today's NAV. */
    @ColumnInfo(name = "account_id") val accountId: String? = null,
)

/** Table `nav_history`. See docs/DATABASE.md. */
@Entity(
    tableName = "nav_history",
    indices = [
        Index(value = ["fund_id", "nav_date"], unique = true),
    ],
)
data class NavHistoryEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "user_id") val userId: String = AppInfo.LOCAL_USER_ID,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "sync_status") val syncStatus: String = SyncStatus.PENDING,
    @ColumnInfo(name = "fund_id") val fundId: String,
    @ColumnInfo(name = "nav_date") val navDate: String,
    @ColumnInfo(name = "nav_x10000") val navX10000: Long,
)

/** Table `sips`. See docs/DATABASE.md. */
@Entity(
    tableName = "sips",
    indices = [
        Index(value = ["sync_status"]),
    ],
)
data class SipEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "user_id") val userId: String = AppInfo.LOCAL_USER_ID,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "sync_status") val syncStatus: String = SyncStatus.PENDING,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "day_of_month") val dayOfMonth: Int,
    @ColumnInfo(name = "account_id") val accountId: String,
    @ColumnInfo(name = "investment_account_id") val investmentAccountId: String?,
    @ColumnInfo(name = "mode") val mode: String,
    @ColumnInfo(name = "start_date") val startDate: String,
    @ColumnInfo(name = "end_date") val endDate: String?,
    @ColumnInfo(name = "next_date") val nextDate: String,
    @ColumnInfo(name = "status") val status: String,
)

/** Table `sip_versions`. See docs/DATABASE.md. */
@Entity(
    tableName = "sip_versions",
    indices = [
        Index(value = ["sip_id", "effective_from"]),
        Index(value = ["sync_status"]),
    ],
)
data class SipVersionEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "user_id") val userId: String = AppInfo.LOCAL_USER_ID,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "sync_status") val syncStatus: String = SyncStatus.PENDING,
    @ColumnInfo(name = "sip_id") val sipId: String,
    @ColumnInfo(name = "effective_from") val effectiveFrom: String,
    @ColumnInfo(name = "total_amount_paise") val totalAmountPaise: Long,
    @ColumnInfo(name = "note") val note: String?,
)

/** Table `sip_version_funds`. See docs/DATABASE.md. */
@Entity(
    tableName = "sip_version_funds",
    indices = [
        Index(value = ["sip_version_id"]),
        Index(value = ["sync_status"]),
    ],
)
data class SipVersionFundEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "user_id") val userId: String = AppInfo.LOCAL_USER_ID,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "sync_status") val syncStatus: String = SyncStatus.PENDING,
    @ColumnInfo(name = "sip_version_id") val sipVersionId: String,
    @ColumnInfo(name = "fund_id") val fundId: String,
    @ColumnInfo(name = "amount_paise") val amountPaise: Long,
)

/** Table `fund_transactions`. See docs/DATABASE.md. */
@Entity(
    tableName = "fund_transactions",
    indices = [
        Index(value = ["fund_id"]),
        Index(value = ["transaction_id"]),
        Index(value = ["sync_status"]),
    ],
)
data class FundTransactionEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "user_id") val userId: String = AppInfo.LOCAL_USER_ID,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "sync_status") val syncStatus: String = SyncStatus.PENDING,
    @ColumnInfo(name = "fund_id") val fundId: String,
    @ColumnInfo(name = "transaction_id") val transactionId: String?,
    @ColumnInfo(name = "sip_id") val sipId: String?,
    @ColumnInfo(name = "kind") val kind: String,
    @ColumnInfo(name = "date") val date: String,
    @ColumnInfo(name = "amount_paise") val amountPaise: Long,
    @ColumnInfo(name = "units_x10000") val unitsX10000: Long,
    @ColumnInfo(name = "nav_x10000") val navX10000: Long,
)

/** Table `budgets`. See docs/DATABASE.md. */
@Entity(
    tableName = "budgets",
    indices = [
        Index(value = ["category_id"]),
        Index(value = ["sync_status"]),
    ],
)
data class BudgetEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "user_id") val userId: String = AppInfo.LOCAL_USER_ID,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "sync_status") val syncStatus: String = SyncStatus.PENDING,
    @ColumnInfo(name = "category_id") val categoryId: String?,
    @ColumnInfo(name = "amount_paise") val amountPaise: Long,
    @ColumnInfo(name = "effective_from") val effectiveFrom: String,
    /** When this budget warns you, as percents such as "80,100"; empty text means no alerts (spec 10.6). */
    @ColumnInfo(name = "alert_points", defaultValue = "'80,100'") val alertPoints: String = "80,100",
    /** 1 when what's left this month carries into next month, 0 when not (spec 14.2). */
    @ColumnInfo(name = "carry_over", defaultValue = "0") val carryOver: Int = 0,
)

/** Table `budget_alerts`. See docs/DATABASE.md. */
@Entity(
    tableName = "budget_alerts",
    indices = [
        Index(value = ["budget_id", "month", "level"], unique = true),
        Index(value = ["sync_status"]),
    ],
)
data class BudgetAlertEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "user_id") val userId: String = AppInfo.LOCAL_USER_ID,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "sync_status") val syncStatus: String = SyncStatus.PENDING,
    @ColumnInfo(name = "budget_id") val budgetId: String,
    @ColumnInfo(name = "month") val month: String,
    @ColumnInfo(name = "level") val level: Int,
    @ColumnInfo(name = "sent_at") val sentAt: Long,
)

/** Table `savings_goals`. See docs/DATABASE.md. */
@Entity(
    tableName = "savings_goals",
    indices = [
        Index(value = ["sync_status"]),
    ],
)
data class SavingsGoalEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "user_id") val userId: String = AppInfo.LOCAL_USER_ID,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "sync_status") val syncStatus: String = SyncStatus.PENDING,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "target_paise") val targetPaise: Long,
    @ColumnInfo(name = "target_date") val targetDate: String?,
    @ColumnInfo(name = "monthly_plan_paise") val monthlyPlanPaise: Long?,
    @ColumnInfo(name = "icon") val icon: String,
    @ColumnInfo(name = "color") val color: String,
    @ColumnInfo(name = "status") val status: String,
)

/** Table `goal_contributions`. See docs/DATABASE.md. */
@Entity(
    tableName = "goal_contributions",
    indices = [
        Index(value = ["goal_id"]),
        Index(value = ["sync_status"]),
    ],
)
data class GoalContributionEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "user_id") val userId: String = AppInfo.LOCAL_USER_ID,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "sync_status") val syncStatus: String = SyncStatus.PENDING,
    @ColumnInfo(name = "goal_id") val goalId: String,
    @ColumnInfo(name = "amount_paise") val amountPaise: Long,
    @ColumnInfo(name = "date") val date: String,
    @ColumnInfo(name = "note") val note: String?,
)

/** Table `net_worth_snapshots`. See docs/DATABASE.md. */
@Entity(
    tableName = "net_worth_snapshots",
    indices = [
        Index(value = ["month"], unique = true),
        Index(value = ["sync_status"]),
    ],
)
data class NetWorthSnapshotEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "user_id") val userId: String = AppInfo.LOCAL_USER_ID,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "sync_status") val syncStatus: String = SyncStatus.PENDING,
    @ColumnInfo(name = "month") val month: String,
    @ColumnInfo(name = "cash_and_bank_paise") val cashAndBankPaise: Long,
    @ColumnInfo(name = "investments_paise") val investmentsPaise: Long,
    @ColumnInfo(name = "card_dues_paise") val cardDuesPaise: Long,
    @ColumnInfo(name = "owed_to_you_paise") val owedToYouPaise: Long,
    @ColumnInfo(name = "you_owe_paise") val youOwePaise: Long,
    @ColumnInfo(name = "net_worth_paise") val netWorthPaise: Long,
)

/** Table `ai_reports`. See docs/DATABASE.md. */
@Entity(
    tableName = "ai_reports",
    indices = [
        Index(value = ["sync_status"]),
    ],
)
data class AiReportEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "user_id") val userId: String = AppInfo.LOCAL_USER_ID,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "sync_status") val syncStatus: String = SyncStatus.PENDING,
    @ColumnInfo(name = "kind") val kind: String,
    @ColumnInfo(name = "period_start") val periodStart: String,
    @ColumnInfo(name = "period_end") val periodEnd: String,
    @ColumnInfo(name = "content") val content: String,
    @ColumnInfo(name = "model") val model: String,
)

/** Table `ai_chat_messages`. See docs/DATABASE.md. */
@Entity(
    tableName = "ai_chat_messages",
    indices = [
        Index(value = ["conversation_id"]),
        Index(value = ["sync_status"]),
    ],
)
data class AiChatMessageEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "user_id") val userId: String = AppInfo.LOCAL_USER_ID,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "sync_status") val syncStatus: String = SyncStatus.PENDING,
    @ColumnInfo(name = "conversation_id") val conversationId: String,
    @ColumnInfo(name = "role") val role: String,
    @ColumnInfo(name = "content") val content: String,
)

/** Table `settings`. See docs/DATABASE.md. */
@Entity(
    tableName = "settings",
    indices = [
        Index(value = ["key"], unique = true),
        Index(value = ["sync_status"]),
    ],
)
data class SettingEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "user_id") val userId: String = AppInfo.LOCAL_USER_ID,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "sync_status") val syncStatus: String = SyncStatus.PENDING,
    @ColumnInfo(name = "key") val key: String,
    @ColumnInfo(name = "value") val value: String,
    @ColumnInfo(name = "scope") val scope: String,
)

/** Table `reminders`. See docs/DATABASE.md. */
@Entity(
    tableName = "reminders",
    indices = [
        Index(value = ["next_fire_at"]),
        Index(value = ["sync_status"]),
    ],
)
data class ReminderEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "user_id") val userId: String = AppInfo.LOCAL_USER_ID,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "sync_status") val syncStatus: String = SyncStatus.PENDING,
    @ColumnInfo(name = "kind") val kind: String,
    @ColumnInfo(name = "ref_id") val refId: String?,
    @ColumnInfo(name = "next_fire_at") val nextFireAt: Long,
    @ColumnInfo(name = "last_fired_at") val lastFiredAt: Long?,
    @ColumnInfo(name = "is_enabled") val isEnabled: Boolean,
)

/** Table `sync_state` (phone only, no shared columns). See docs/DATABASE.md section 10. */
@Entity(tableName = "sync_state")
data class SyncStateEntity(
    @PrimaryKey @ColumnInfo(name = "table_name") val tableName: String,
    @ColumnInfo(name = "last_pulled_at") val lastPulledAt: Long,
    @ColumnInfo(name = "last_pushed_at") val lastPushedAt: Long,
)

/** Table `sync_tombstones` (phone only, no shared columns). See docs/DATABASE.md section 10. */
@Entity(tableName = "sync_tombstones", primaryKeys = ["table_name", "row_id"])
data class SyncTombstoneEntity(
    @ColumnInfo(name = "table_name") val tableName: String,
    @ColumnInfo(name = "row_id") val rowId: String,
    @ColumnInfo(name = "purged_at") val purgedAt: Long,
)
