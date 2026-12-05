package com.darsh.expensetracker.feature.investments.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.darsh.expensetracker.core.designsystem.SectionHeading
import com.darsh.expensetracker.feature.investments.data.SipView
import com.darsh.expensetracker.feature.investments.domain.SipHistoryText

/** Every version of a SIP, newest first (spec 6.6). */
@Composable
internal fun SipHistory(s: SipView, names: Map<String, String>) {
    if (s.versions.size < 2) return
    SectionHeading("History")
    s.versions.reversed().forEach { v ->
        Text(SipHistoryText.line(v), style = MaterialTheme.typography.bodyMedium)
    }
}
