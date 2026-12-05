package com.darsh.expensetracker.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.darsh.expensetracker.core.database.entity.SubscriptionEntity
import kotlinx.coroutines.flow.Flow

/** A past payment of a subscription (spec 4.4). */
data class SubscriptionPayment(val id: String, val date: String, val amountPaise: Long)

/** Reads and writes `subscriptions` (docs/DATABASE.md section 6). */
@Dao
interface SubscriptionDao {
    @Query("SELECT * FROM subscriptions WHERE is_deleted = 0 ORDER BY next_due_date, name")
    fun observeAll(): Flow<List<SubscriptionEntity>>

    @Query("SELECT * FROM subscriptions WHERE is_deleted = 0")
    suspend fun all(): List<SubscriptionEntity>

    @Query("SELECT * FROM subscriptions WHERE id = :id AND is_deleted = 0")
    suspend fun get(id: String): SubscriptionEntity?

    @Upsert
    suspend fun upsert(subscription: SubscriptionEntity)

    /** Its payments that aren't in Trash, newest first. */
    @Query(
        """
        SELECT id, date, amount_paise AS amountPaise FROM transactions
        WHERE subscription_id = :id AND is_deleted = 0 ORDER BY date DESC
        """,
    )
    fun observePayments(id: String): Flow<List<SubscriptionPayment>>

    /** Its earliest payment date, Trash included: where its renewal schedule started. */
    @Query("SELECT MIN(date) FROM transactions WHERE subscription_id = :id")
    suspend fun firstPaymentDate(id: String): String?

    /** Whether a payment for that renewal date already exists, Trash included, so one is never added twice. */
    @Query("SELECT COUNT(*) FROM transactions WHERE subscription_id = :id AND date = :date")
    suspend fun paymentsOn(id: String, date: String): Int

    /** Links an entry to a subscription, once you've added its payment by hand. */
    @Query("UPDATE transactions SET subscription_id = :subscriptionId, updated_at = :now, sync_status = 'PENDING' WHERE id = :transactionId")
    suspend fun link(transactionId: String, subscriptionId: String, now: Long)
}
