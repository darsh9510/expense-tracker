package com.darsh.expensetracker.feature.accounts.domain

/** The five account types from the README, in the order they're shown. */
enum class AccountType(val label: String) {
    CASH("Cash"),
    BANK("Bank"),
    CREDIT_CARD("Credit card"),
    UPI_WALLET("UPI wallet"),
    INVESTMENT("Investment");

    companion object {
        fun from(value: String): AccountType = entries.firstOrNull { it.name == value } ?: BANK
    }
}

/** Colour choices for accounts (spec 2.1: 12 preset colours). */
object AccountColors {
    val presets: List<String> = listOf(
        "#2E7D32", "#00838F", "#1565C0", "#283593", "#6A1B9A", "#AD1457",
        "#C62828", "#EF6C00", "#F9A825", "#6D4C41", "#455A64", "#37474F",
    )
}
