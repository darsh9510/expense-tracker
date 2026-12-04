package com.darsh.expensetracker.feature.transactions.ui

import androidx.compose.ui.graphics.Color
import com.darsh.expensetracker.core.designsystem.AppIcon

/** The icons a category can use, all from Material Symbols (D-11). */
val categoryIcons: List<AppIcon> = listOf(
    AppIcon.Food, AppIcon.Transport, AppIcon.Shopping, AppIcon.Bills, AppIcon.Health, AppIcon.Entertainment,
    AppIcon.Education, AppIcon.PersonalCare, AppIcon.Gifts, AppIcon.Travel, AppIcon.Salary, AppIcon.Family,
    AppIcon.Interest, AppIcon.Cashback, AppIcon.Income, AppIcon.Bank, AppIcon.Wallet, AppIcon.Investment, AppIcon.Category,
)

/** The 12 preset colours, the same ones accounts use. */
val categoryColors: List<String> = listOf(
    "#2E7D32", "#00838F", "#1565C0", "#283593", "#6A1B9A", "#AD1457",
    "#C62828", "#EF6C00", "#F9A825", "#6D4C41", "#455A64", "#37474F",
)

fun categoryIcon(name: String): AppIcon = AppIcon.entries.firstOrNull { it.name == name } ?: AppIcon.Category

fun hexColor(hex: String): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(Color.Gray)
