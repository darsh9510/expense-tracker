package com.darsh.expensetracker.feature.ai.data

import com.darsh.expensetracker.core.common.DailyTask
import com.darsh.expensetracker.core.common.Notice
import com.darsh.expensetracker.core.common.ReminderChannel
import com.darsh.expensetracker.core.database.SettingsStore
import com.darsh.expensetracker.core.database.SettingsStore.Key
import com.darsh.expensetracker.feature.ai.domain.AiPeriods
import com.darsh.expensetracker.feature.ai.domain.MonthlyRules
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject

/**
 * The automatic review of last month (spec 8.3), run by the 9 AM job (D-15). Made once per month: a month that
 * already has one (even a deleted one, or one from the cloud) is skipped. Failures are quiet and tried again the
 * next day, up to the 7th.
 */
class AiMonthlyJob @Inject constructor(
    private val reports: AiReportRepository,
    private val settings: SettingsStore,
) : DailyTask {
    override suspend fun run(now: Long, zone: ZoneId): List<Notice> {
        // Until the v0.8 release the AI is an unfinished feature: only with the developer switch on (test build).
        if (!settings.getBoolean(Key.DevShowUnfinished)) return emptyList()
        if (!settings.getBoolean(Key.AiMonthlyReview)) return emptyList()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val month = MonthlyRules.monthToReview(today) ?: return emptyList()
        val scope = AiPeriods.month(month, today)
        if (reports.hasMonthly(scope.start.toString())) return emptyList()
        val result = runCatching { reports.write(scope, monthly = true, now = now) }.getOrNull()
        return if (result is WriteResult.Saved) {
            listOf(Notice(ReminderChannel.AI_REVIEWS, "Your ${month.format(MONTH)} review is ready", "Where your money went, and three ideas to cut back.", "$ROUTE:${result.id}"))
        } else emptyList()
    }

    companion object {
        /** Notifications open the review: "ai_review:<id>", the same route the app shell uses. */
        const val ROUTE = "ai_review"
        private val MONTH: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM")
    }
}

@Module
@InstallIn(SingletonComponent::class)
interface AiMonthlyModule {
    @Binds @IntoSet fun task(job: AiMonthlyJob): DailyTask
}
