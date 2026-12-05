package com.darsh.expensetracker.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.darsh.expensetracker.core.database.entity.FundEntity
import com.darsh.expensetracker.core.database.entity.FundTransactionEntity
import com.darsh.expensetracker.core.database.entity.NavHistoryEntity
import com.darsh.expensetracker.core.database.entity.SipEntity
import com.darsh.expensetracker.core.database.entity.SipVersionEntity
import com.darsh.expensetracker.core.database.entity.SipVersionFundEntity
import kotlinx.coroutines.flow.Flow

/** Units held and money put in, per fund. Sales count against both. */
data class HoldingRow(val fundId: String, val unitsX10000: Long, val investedPaise: Long)

/** A fund's newest NAV. */
data class LatestNavRow(val fundId: String, val navX10000: Long, val navDate: String)

/** Reads and writes the investment tables (docs/DATABASE.md section 7). */
@Dao
interface InvestmentDao {
    // ----- Funds -----

    @Query("SELECT * FROM funds WHERE is_deleted = 0 ORDER BY name")
    fun observeFunds(): Flow<List<FundEntity>>

    @Query("SELECT * FROM funds WHERE is_deleted = 0")
    suspend fun funds(): List<FundEntity>

    @Query("SELECT * FROM funds WHERE id = :id")
    suspend fun fund(id: String): FundEntity?

    @Query("SELECT * FROM funds WHERE amfi_code = :code AND is_deleted = 0 LIMIT 1")
    suspend fun fundByCode(code: String): FundEntity?

    @Upsert
    suspend fun upsertFund(fund: FundEntity)

    @Query(
        """
        SELECT fund_id AS fundId,
               SUM(CASE WHEN kind = 'SELL' THEN -units_x10000 ELSE units_x10000 END) AS unitsX10000,
               SUM(CASE WHEN kind = 'SELL' THEN -amount_paise ELSE amount_paise END) AS investedPaise
        FROM fund_transactions WHERE is_deleted = 0 GROUP BY fund_id
        """,
    )
    fun observeHoldings(): Flow<List<HoldingRow>>

    // ----- NAV -----

    @Query(
        """
        SELECT n.fund_id AS fundId, n.nav_x10000 AS navX10000, n.nav_date AS navDate FROM nav_history n
        WHERE n.is_deleted = 0 AND n.nav_date = (SELECT MAX(m.nav_date) FROM nav_history m WHERE m.fund_id = n.fund_id AND m.is_deleted = 0)
        """,
    )
    fun observeLatestNavs(): Flow<List<LatestNavRow>>

    @Query("SELECT nav_x10000 FROM nav_history WHERE fund_id = :fundId AND nav_date = :date AND is_deleted = 0")
    suspend fun navOn(fundId: String, date: String): Long?

    @Query("SELECT * FROM nav_history WHERE fund_id = :fundId AND nav_date = :date")
    suspend fun navRow(fundId: String, date: String): NavHistoryEntity?

    @Upsert
    suspend fun upsertNav(nav: NavHistoryEntity)

    // ----- Purchases and sales -----

    @Query("SELECT * FROM fund_transactions WHERE fund_id = :fundId AND is_deleted = 0 ORDER BY date DESC, created_at DESC")
    fun observeFundTransactions(fundId: String): Flow<List<FundTransactionEntity>>

    @Query("SELECT * FROM fund_transactions WHERE id = :id")
    suspend fun fundTransaction(id: String): FundTransactionEntity?

    /** Purchases still waiting for that day's NAV (units 0), to fill in once it arrives (spec 6.5). */
    @Query("SELECT * FROM fund_transactions WHERE units_x10000 = 0 AND is_deleted = 0")
    suspend fun pendingUnits(): List<FundTransactionEntity>

    @Upsert
    suspend fun upsertFundTransaction(row: FundTransactionEntity)

    // ----- SIPs -----

    @Query("SELECT * FROM sips WHERE is_deleted = 0 ORDER BY name")
    fun observeSips(): Flow<List<SipEntity>>

    @Query("SELECT * FROM sips WHERE is_deleted = 0")
    suspend fun sips(): List<SipEntity>

    @Query("SELECT * FROM sips WHERE id = :id")
    suspend fun sip(id: String): SipEntity?

    @Upsert
    suspend fun upsertSip(sip: SipEntity)

    @Query("SELECT * FROM sip_versions WHERE is_deleted = 0 ORDER BY effective_from")
    fun observeVersions(): Flow<List<SipVersionEntity>>

    @Query("SELECT * FROM sip_versions WHERE sip_id = :sipId AND is_deleted = 0 ORDER BY effective_from")
    suspend fun versions(sipId: String): List<SipVersionEntity>

    @Upsert
    suspend fun upsertVersion(version: SipVersionEntity)

    @Query("SELECT * FROM sip_version_funds WHERE is_deleted = 0")
    fun observeVersionFunds(): Flow<List<SipVersionFundEntity>>

    @Query("SELECT * FROM sip_version_funds WHERE sip_version_id = :versionId AND is_deleted = 0")
    suspend fun versionFunds(versionId: String): List<SipVersionFundEntity>

    @Upsert
    suspend fun upsertVersionFund(row: SipVersionFundEntity)

    @Query("UPDATE sip_version_funds SET is_deleted = 1, deleted_at = :now, updated_at = :now, sync_status = 'PENDING' WHERE sip_version_id = :versionId AND is_deleted = 0")
    suspend fun deleteVersionFunds(versionId: String, now: Long)

    /** Whether an instalment for that date exists, Trash included, so one is never made twice. */
    @Query("SELECT COUNT(*) FROM transactions WHERE sip_id = :sipId AND date = :date")
    suspend fun instalmentCount(sipId: String, date: String): Int
}
