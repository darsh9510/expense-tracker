package com.darsh.expensetracker.feature.investments.data

import com.darsh.expensetracker.core.common.DailyTask
import com.darsh.expensetracker.core.common.Notice
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.feature.investments.domain.AmfiScheme
import com.darsh.expensetracker.feature.investments.domain.NavStatus
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Keeps your funds' NAV up to date (spec 6.7): downloads AMFI's file, saves only your funds' NAV, then fills in units
 * of purchases that were waiting for it. Offline or a strange file: nothing is saved, and it tries again next time.
 */
@Singleton
class NavUpdater @Inject constructor(
    private val db: AppDatabase,
    private val amfi: AmfiClient,
    private val repo: InvestmentRepository,
) {
    private val _status = MutableStateFlow(NavStatus())
    val status: StateFlow<NavStatus> = _status.asStateFlow()

    /** Returns true when the NAVs were updated. Does nothing when you have no funds. */
    suspend fun update(now: Long = System.currentTimeMillis(), maxAgeMs: Long = 0): Boolean {
        val funds = db.investmentDao().funds()
        if (funds.isEmpty()) return false
        val schemes = runCatching { amfi.schemes(maxAgeMs) }.getOrElse {
            _status.value = _status.value.copy(lastTriedAt = now, failed = true)
            return false
        }
        val missing = save(schemes, now)
        repo.fillPendingUnits(now)
        _status.value = NavStatus(lastTriedAt = now, lastOkAt = now, failed = false, missing = missing)
        return true
    }

    /** Saves the NAV of each of your funds found in [schemes]. Returns the codes that weren't found. */
    suspend fun save(schemes: List<AmfiScheme>, now: Long = System.currentTimeMillis()): Set<String> {
        val byCode = schemes.associateBy { it.code }
        val missing = mutableSetOf<String>()
        db.investmentDao().funds().forEach { f ->
            val s = byCode[f.amfiCode]
            val nav = s?.navX10000
            val date = s?.navDate
            if (nav == null || date == null) missing += f.amfiCode else repo.saveNav(f.id, date, nav, now)
        }
        return missing
    }
}

/** The daily job also updates NAVs. */
class NavJob @Inject constructor(private val updater: NavUpdater) : DailyTask {
    override suspend fun run(now: Long, zone: ZoneId): List<Notice> {
        updater.update(now)
        return emptyList()
    }
}

@Module
@InstallIn(SingletonComponent::class)
interface NavJobModule {
    @Binds @IntoSet fun task(job: NavJob): DailyTask
}
