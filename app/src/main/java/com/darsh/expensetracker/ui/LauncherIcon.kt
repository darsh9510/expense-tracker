package com.darsh.expensetracker.ui

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.darsh.expensetracker.R

/**
 * The app's home screen icon (D-36, D-58). Each one is an <activity-alias> in the manifest; exactly one is turned on.
 * Switching asks Android to swap them; some launchers take a few seconds to show the new one.
 *
 * [onByDefault] must match the alias's android:enabled in the manifest. [background] is the icon's
 * background colours (top left to bottom right), used for the preview in Settings.
 */
enum class LauncherIcon(
    val label: String,
    val alias: String,
    val foreground: Int,
    val background: List<Long>,
    val onByDefault: Boolean = false,
) {
    SAVINGS(
        "Savings rings", "com.darsh.expensetracker.IconSavings", R.mipmap.ic_launcher_savings_foreground,
        listOf(0xFFF7F3FF, 0xFFEEE8FD), onByDefault = true,
    ),
    TREND("Trend line", "com.darsh.expensetracker.IconTrend", R.mipmap.ic_launcher_trend_foreground, DARK),
    RING("Glow ring", "com.darsh.expensetracker.IconRing", R.mipmap.ic_launcher_ring_foreground, DARK);

    companion object {
        /** The icon turned on now. The manifest default (savings rings) counts as on until something is chosen. */
        fun current(context: Context): LauncherIcon {
            val pm = context.packageManager
            return entries.firstOrNull { icon ->
                when (pm.getComponentEnabledSetting(ComponentName(context.packageName, icon.alias))) {
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                    PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> icon.onByDefault
                    else -> false
                }
            } ?: entries.first { it.onByDefault }
        }

        /** Turns [icon] on and every other one off, without closing the app. */
        fun choose(context: Context, icon: LauncherIcon) {
            val pm = context.packageManager
            // Turn the new one on first, so there is never a moment with no icon at all.
            pm.setComponentEnabledSetting(
                ComponentName(context.packageName, icon.alias),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP,
            )
            entries.filter { it != icon }.forEach { other ->
                pm.setComponentEnabledSetting(
                    ComponentName(context.packageName, other.alias),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP,
                )
            }
        }
    }
}

/** The near-black background shared by the trend line and the glow ring. */
private val DARK = listOf(0xFF161A22, 0xFF07080A)
