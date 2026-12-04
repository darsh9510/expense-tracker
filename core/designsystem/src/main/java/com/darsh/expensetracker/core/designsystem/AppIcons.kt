package com.darsh.expensetracker.core.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The app's icons, from Google's Material Symbols (Outlined) pack, stored as vector drawables
 * in res/drawable. Never use emoji as icons (CLAUDE.md, decision D-11).
 * To add one: download its 24px SVG from fonts.google.com/icons and convert it the same way.
 */
enum class AppIcon(@DrawableRes val res: Int) {
    Home(R.drawable.ic_home),
    Transactions(R.drawable.ic_transactions),
    People(R.drawable.ic_people),
    Plan(R.drawable.ic_plan),
    Reports(R.drawable.ic_reports),
    Settings(R.drawable.ic_settings),
    Lock(R.drawable.ic_lock),
}

@Composable
fun AppIcon.painter(): Painter = painterResource(res)

/** Shows an icon, tinted with the current content colour unless [tint] is given. */
@Composable
fun AppIconView(
    icon: AppIcon,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    tint: Color = LocalContentColor.current,
) {
    Icon(painter = icon.painter(), contentDescription = contentDescription, modifier = modifier.size(size), tint = tint)
}
