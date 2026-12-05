package com.darsh.expensetracker.feature.planning.data

import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.feature.planning.domain.Tax80C
import com.darsh.expensetracker.feature.planning.domain.TaxItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** This financial year's 80C items (spec 6.8): entries with an 80C tag (refunds lower them) and ELSS purchases. */
@Singleton
class TaxRepository @Inject constructor(private val db: AppDatabase) {
    fun observeYear(today: LocalDate): Flow<List<TaxItem>> {
        val (from, to) = Tax80C.yearOf(today)
        return db.planningDao().observeTaxItems(from.toString(), to.toString()).map { rows ->
            rows.map { r ->
                val refund = r.kind == "ENTRY" && r.type == "REFUND"
                TaxItem(r.id, r.kind == "ELSS", r.name.ifBlank { if (refund) "Refund" else "Entry" }, LocalDate.parse(r.date), if (refund) -r.paise else r.paise)
            }.sortedByDescending { it.date }
        }
    }
}
