package com.darsh.expensetracker.feature.accounts.ui

import androidx.compose.ui.graphics.Color
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.feature.accounts.domain.AccountType

/** The icons an account can use (spec 2.1: a small Material Symbols set). */
val accountIcons: List<AppIcon> = listOf(AppIcon.Cash, AppIcon.Bank, AppIcon.CreditCard, AppIcon.Wallet, AppIcon.Investment)

fun AccountType.defaultIcon(): AppIcon = when (this) {
    AccountType.CASH -> AppIcon.Cash
    AccountType.BANK -> AppIcon.Bank
    AccountType.CREDIT_CARD -> AppIcon.CreditCard
    AccountType.UPI_WALLET -> AppIcon.Wallet
    AccountType.INVESTMENT -> AppIcon.Investment
}

fun iconFromName(name: String, type: AccountType): AppIcon =
    AppIcon.entries.firstOrNull { it.name == name } ?: type.defaultIcon()

fun colorFromHex(hex: String): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(Color.Gray)
