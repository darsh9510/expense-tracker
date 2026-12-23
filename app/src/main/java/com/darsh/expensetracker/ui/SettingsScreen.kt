package com.darsh.expensetracker.ui

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import com.darsh.expensetracker.core.designsystem.PrimaryButton
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Image
import com.darsh.expensetracker.core.designsystem.LocalTopBarSpace
import com.darsh.expensetracker.core.designsystem.Accent
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import com.darsh.expensetracker.core.database.dao.AccountWithBalance
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.TextButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import com.darsh.expensetracker.core.designsystem.IconBubble
import com.darsh.expensetracker.core.designsystem.ThemeChoice
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.AppViewModel
import com.darsh.expensetracker.BuildConfig
import com.darsh.expensetracker.DevFeatures
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.SectionHeading
import com.darsh.expensetracker.core.designsystem.Spacing

/** Settings: categories and tags, the look, reminders, backup and Trash, the version and (test build only) the developer switch. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: AppViewModel,
    onOpenCategories: () -> Unit = {},
    onOpenTags: () -> Unit = {},
    onOpenTrash: () -> Unit = {},
    onOpenBackup: () -> Unit = {},
    onOpenGlance: () -> Unit = {},
    onOpenCloud: () -> Unit = {},
    /** Settings › Partner (spec 19.1). */
    onOpenPartner: () -> Unit = {},
    /** Customize Home (spec 11.2). */
    onOpenHomeLayout: () -> Unit = {},
    onOpenWidgetButtons: () -> Unit = {},
    notificationsAllowed: Boolean = true,
    onAllowNotifications: () -> Unit = {},
) {
    val showUnfinished by viewModel.showUnfinished.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.md).padding(top = LocalTopBarSpace.current),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        SectionHeading("Look")
        val look by viewModel.themeLook.collectAsStateWithLifecycle()
        AppCard {
            Column(Modifier.padding(Spacing.md)) {
                Text("App theme", style = MaterialTheme.typography.titleMedium)
                Text("Dark is the app's main look.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = Spacing.sm)) {
                    ThemeChoice.all.forEachIndexed { i, c ->
                        SegmentedButton(
                            selected = look == c,
                            onClick = { viewModel.setThemeLook(c) },
                            shape = SegmentedButtonDefaults.itemShape(i, ThemeChoice.all.size),
                            label = { Text(if (c == ThemeChoice.PHONE) "Phone" else ThemeChoice.label(c), maxLines = 1) },
                        )
                    }
                }
                Text("Colour theme", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = Spacing.md))
                val accent by viewModel.themeAccent.collectAsStateWithLifecycle()
                val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
                // From your wallpaper (spec 17.6), first, on Android 12 and later.
                val wallpaperOffered = com.darsh.expensetracker.core.designsystem.Wallpaper.offered(android.os.Build.VERSION.SDK_INT)
                val onWallpaper = com.darsh.expensetracker.core.designsystem.Wallpaper.inUse(accent, android.os.Build.VERSION.SDK_INT)
                if (wallpaperOffered) {
                    Row(
                        Modifier.fillMaxWidth().padding(top = Spacing.sm).clip(MaterialTheme.shapes.medium)
                            .clickable { viewModel.setThemeAccent(com.darsh.expensetracker.core.designsystem.Wallpaper.KEY) }
                            .padding(Spacing.xs).testTag("colour-wallpaper"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // A small preview of the wallpaper's colours.
                        val wall = if (android.os.Build.VERSION.SDK_INT >= 31) {
                            val ctx = LocalContext.current
                            if (dark) androidx.compose.material3.dynamicDarkColorScheme(ctx) else androidx.compose.material3.dynamicLightColorScheme(ctx)
                        } else MaterialTheme.colorScheme
                        Row(
                            Modifier.clip(CircleShape)
                                .border(2.dp, if (onWallpaper) MaterialTheme.colorScheme.onSurface else Color.Transparent, CircleShape).padding(5.dp),
                        ) {
                            listOf(wall.primary, wall.secondary, wall.tertiary).forEach { c -> Box(Modifier.size(22.dp).clip(CircleShape).background(c)) }
                        }
                        Text(
                            "From your wallpaper",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (onWallpaper) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = Spacing.sm),
                        )
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = Spacing.sm), horizontalArrangement = Arrangement.SpaceBetween) {
                    Accent.entries.forEach { a ->
                        val chosen = !onWallpaper && accent != com.darsh.expensetracker.core.designsystem.OwnColour.KEY && Accent.of(accent) == a
                        Column(
                            Modifier.clip(MaterialTheme.shapes.medium).clickable { viewModel.setThemeAccent(a.key) }.padding(Spacing.xs),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                Modifier.size(44.dp).clip(CircleShape)
                                    .border(2.dp, if (chosen) MaterialTheme.colorScheme.onSurface else Color.Transparent, CircleShape)
                                    .padding(5.dp).clip(CircleShape).background(if (dark) a.dark else a.light),
                            )
                            Text(
                                a.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (chosen) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = Spacing.xs),
                            )
                        }
                    }
                }
                // Spec 20.1: your own colour theme, a row like From your wallpaper.
                val own by viewModel.themeOwnColour.collectAsStateWithLifecycle()
                var makingOwn by remember { mutableStateOf(false) }
                val onOwn = accent == com.darsh.expensetracker.core.designsystem.OwnColour.KEY
                Row(
                    Modifier.fillMaxWidth().padding(top = Spacing.sm).clip(MaterialTheme.shapes.medium)
                        .clickable(onClickLabel = "Make your own colour theme") { makingOwn = true }
                        .heightIn(min = 48.dp).padding(vertical = Spacing.xs).testTag("own-colour"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val ownColors = com.darsh.expensetracker.core.designsystem.OwnColour.colors(com.darsh.expensetracker.core.designsystem.OwnColour.decode(own))
                    Box(
                        Modifier.size(44.dp).clip(CircleShape)
                            .border(2.dp, if (onOwn) MaterialTheme.colorScheme.onSurface else Color.Transparent, CircleShape)
                            .padding(5.dp).clip(CircleShape)
                            .background(if (onOwn) Brush.linearGradient(listOf(ownColors.dark, ownColors.light)) else Brush.sweepGradient(RAINBOW)),
                    )
                    Column(Modifier.weight(1f).padding(start = Spacing.md)) {
                        Text("Make your own", style = MaterialTheme.typography.bodyLarge)
                        Text(if (onOwn) "Your colour is on. Tap to change it." else "Pick any colour", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    AppIconView(AppIcon.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (makingOwn) OwnColourSheet(
                    start = com.darsh.expensetracker.core.designsystem.OwnColour.decode(own),
                    dark = dark,
                    onSave = { viewModel.setOwnColour(it); makingOwn = false },
                    onClose = { makingOwn = false },
                )
                // D-36, D-58: the home screen icon.
                Text("App icon", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = Spacing.md))
                val context = LocalContext.current
                var icon by remember { mutableStateOf(LauncherIcon.current(context)) }
                Row(Modifier.fillMaxWidth().padding(top = Spacing.sm), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    LauncherIcon.entries.forEach { li ->
                        val chosen = icon == li
                        Column(
                            Modifier.clip(MaterialTheme.shapes.medium)
                                .clickable(enabled = !chosen) { LauncherIcon.choose(context, li); icon = li }
                                .padding(Spacing.xs),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                Modifier.size(64.dp).clip(RoundedCornerShape(20.dp))
                                    .border(2.dp, if (chosen) MaterialTheme.colorScheme.onSurface else Color.Transparent, RoundedCornerShape(20.dp))
                                    .padding(4.dp).clip(RoundedCornerShape(16.dp))
                                    .background(Brush.linearGradient(li.background.map { Color(it) })),
                                contentAlignment = Alignment.Center,
                            ) {
                                Image(
                                    painter = painterResource(li.foreground),
                                    contentDescription = null,
                                    modifier = Modifier.requiredSize(84.dp),
                                )
                            }
                            Text(
                                li.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (chosen) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = Spacing.xs),
                            )
                        }
                    }
                }
                Text(
                    "Your home screen can take a few seconds to show the new icon.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // Spec 12.1: small vibrations, on by default.
            val haptics by viewModel.haptics.collectAsStateWithLifecycle()
            // Lined up with Colours and App icon above it (they sit 16 dp in; the row adds 8 dp of its own).
            Box(Modifier.padding(start = Spacing.sm, end = Spacing.sm, bottom = Spacing.sm).testTag("vibrations-row")) {
                SwitchRow(
                    title = "Vibrations",
                    description = "A light tick when you save, turn a wheel or move a card.",
                    checked = haptics,
                    enabled = true,
                    onCheckedChange = viewModel::setHaptics,
                )
            }
        }

        // Accounts, Templates, Recurring, Subscriptions, Income and Investments moved to the top of Plan (spec 12.6).
        SectionHeading("Entries")
        SettingsGroup {
            val (defaultId, usable) = viewModel.defaultAccount.collectAsStateWithLifecycle().value
            DefaultAccountRow(defaultId, usable, viewModel::setDefaultAccount)
            MonthStartRow(viewModel.monthStartDay.collectAsStateWithLifecycle().value, viewModel::setMonthStartDay)
            SettingsLink("Categories", AppIcon.Category, onOpenCategories)
            SettingsLink("Tags", AppIcon.Tag, onOpenTags)
        }

        val aiMonthly by viewModel.aiMonthlyReview.collectAsStateWithLifecycle()
        SectionHeading("AI")
        SettingsGroup {
            SwitchRow(
                title = "Monthly review on the 1st",
                description = "Writes a review of last month by itself and tells you when it's ready.",
                checked = aiMonthly,
                enabled = true,
                onCheckedChange = viewModel::setAiMonthlyReview,
            )
        }

        DailyRemindersCard(viewModel, notificationsAllowed, onAllowNotifications)
        WeeklyRecapCard(viewModel, notificationsAllowed, onAllowNotifications)

        SectionHeading("Home screen")
        SettingsGroup {
            SettingsLink("Customize Home", AppIcon.Home, onOpenHomeLayout)
            QuickTileRow()
        }

        val hideWidget by viewModel.widgetHideAmounts.collectAsStateWithLifecycle()
        SectionHeading("Widget")
        SettingsGroup {
            // Spec 12.4: templates as buttons on the widget.
            SettingsLink("Buttons on the widget", AppIcon.Template, onOpenWidgetButtons)
            SwitchRow(
                title = "Hide amounts",
                description = "The home screen widget shows \u20b9 \u2022\u2022\u2022\u2022\u2022 instead of your numbers.",
                checked = hideWidget,
                enabled = true,
                onCheckedChange = viewModel::setWidgetHideAmounts,
            )
            val widgetBackground by viewModel.widgetBackground.collectAsStateWithLifecycle()
            Column(Modifier.fillMaxWidth().padding(horizontal = Spacing.md, vertical = Spacing.sm)) {
                Text("Background", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "Solid, see-through, or clear so your wallpaper shows.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                androidx.compose.foundation.layout.Row(
                    Modifier.fillMaxWidth().padding(top = Spacing.sm),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(Spacing.sm),
                ) {
                    com.darsh.expensetracker.widget.WidgetBackground.entries.forEach { b ->
                        com.darsh.expensetracker.core.designsystem.FilterChip(
                            selected = widgetBackground == b.key,
                            onClick = { viewModel.setWidgetBackground(b.key) },
                            label = { Text(b.label) },
                        )
                    }
                }
            }
        }

        SectionHeading("Your data")
        SettingsGroup {
            SettingsLink("Your data at a glance", AppIcon.Reports, onOpenGlance)
            SettingsLink("Backup and restore", AppIcon.Backup, onOpenBackup)
            SettingsLink("Cloud sync", AppIcon.Cloud, onOpenCloud)
            SettingsLink("Partner", AppIcon.People, onOpenPartner)
            SettingsLink("Trash", AppIcon.Delete, onOpenTrash)
            CleanUpRow(viewModel)
        }

        SectionHeading("About")
        Text(
            "Version ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = Spacing.xs),
        )

        if (DevFeatures.AVAILABLE) {
            SectionHeading("Developer")
            SettingsGroup {
                SwitchRow(
                    title = "Show unfinished features",
                    description = "Test build only. Shows screens that are still being built.",
                    checked = showUnfinished,
                    enabled = true,
                    onCheckedChange = viewModel::setShowUnfinished,
                )
                TestDataRow()
                StartupTimesRow()
            }
            if (showUnfinished) {
                AppCard {
                    Text(
                        "Sample unfinished entry · In progress",
                        modifier = Modifier.padding(Spacing.md),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
        }
        Spacer(Modifier.navigationBarsPadding().height(Spacing.xl))
    }
}

/**
 * How long start-up took (issue 76), folded away under Developer in the test app only, so Settings stays tidy
 * (Darsh, 11 Dec 2026). Tap to open.
 */
@Composable
private fun StartupTimesRow() {
    var open by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { open = !open }.padding(Spacing.sm)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Start-up timings", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            AppIconView(if (open) AppIcon.ExpandLess else AppIcon.ExpandMore, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (open) {
            Text(
                "Seconds since the app started, for each step. Close the app fully, open it again, then look here.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = Spacing.xs),
            )
            com.darsh.expensetracker.core.common.StartupTimes.lines().forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

/**
 * "Add expense" in the Quick Settings panel (spec 15.4): how to add the tile, and on Android 13 and later a button
 * that asks Android to add it.
 */
@Composable
private fun QuickTileRow() {
    val context = androidx.compose.ui.platform.LocalContext.current
    Column(Modifier.fillMaxWidth().padding(horizontal = Spacing.sm, vertical = Spacing.sm)) {
        Text("Add expense in Quick Settings", style = MaterialTheme.typography.bodyLarge)
        Text(
            "Pull down from the top of the screen, tap the pencil, and drag Add expense into your tiles. Then you can add an entry from any app.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (com.darsh.expensetracker.quickadd.AddExpenseTile.canAsk) {
            androidx.compose.material3.OutlinedButton(
                onClick = { com.darsh.expensetracker.quickadd.AddExpenseTile.ask(context) },
                modifier = Modifier.padding(top = Spacing.sm).testTag("add-quick-tile"),
            ) { Text("Add the tile for me") }
        }
    }
}

/** A rounded card holding a few settings rows (look C). */
@Composable
private fun SettingsGroup(content: @Composable () -> Unit) {
    AppCard { Column(Modifier.padding(vertical = Spacing.xs, horizontal = Spacing.sm)) { content() } }
}

/** A row that opens one of the app's lists. */
@Composable
private fun SettingsLink(title: String, icon: AppIcon, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(onClick = onClick).padding(vertical = 12.dp, horizontal = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBubble(icon, MaterialTheme.colorScheme.primary, size = 36.dp)
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).padding(start = Spacing.md))
        AppIconView(AppIcon.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val haptics = com.darsh.expensetracker.core.designsystem.LocalHaptics.current
    // The whole row is the switch, so its name is the title and it is easy to tap.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = checked,
                enabled = enabled,
                role = androidx.compose.ui.semantics.Role.Switch,
                onValueChange = { haptics.perform(com.darsh.expensetracker.core.common.Feel.TAP); onCheckedChange(it) },
            )
            .padding(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = Spacing.md)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

/**
 * Developer > Use test data (spec 9.5): makes a separate database with ten years of made-up data, then
 * restarts the app on it. Turning it off restarts the app on your own data, which was never touched.
 */
@Composable
private fun TestDataRow() {
    val context = LocalContext.current.applicationContext
    val on = remember { com.darsh.expensetracker.core.database.testdata.TestData.isOn(context) }
    var working by remember { mutableStateOf<String?>(null) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    SwitchRow(
        title = "Use test data",
        description = "Test build only. Opens ten years of made-up data in a separate database to try the app's speed. " +
            "Your own data isn't touched. Sync, AI and backup are off while it's on. The app restarts.",
        checked = on,
        enabled = working == null,
        onCheckedChange = { turnOn ->
            scope.launch {
                if (turnOn) {
                    working = "Making ten years of test data…"
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        com.darsh.expensetracker.core.database.testdata.TestData.prepare(context) { step -> working = "$step…" }
                    }
                }
                com.darsh.expensetracker.core.database.testdata.TestData.setOn(context, turnOn)
                com.darsh.expensetracker.AppRestart.restart(context)
            }
        },
    )
    working?.let {
        Row(Modifier.fillMaxWidth().padding(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = Spacing.sm))
        }
    }
}

/** Settings > Your data > Clean up (spec 9.4): how long Trash keeps entries, and the last clean up. */
@Composable
private fun CleanUpRow(viewModel: AppViewModel) {
    val days by viewModel.trashKeepDays.collectAsStateWithLifecycle()
    val last by viewModel.lastCleanUp.collectAsStateWithLifecycle()
    var picking by remember { mutableStateOf(false) }
    /** A shorter period that would remove entries: (days, how many), waiting for a yes. */
    var asking by remember { mutableStateOf<Pair<Int?, Int>?>(null) }
    val choose: (Int?) -> Unit = { d ->
        picking = false
        viewModel.countDue(d) { n -> if (n > 0 && d != days) asking = d to n else viewModel.setTrashKeepDays(d) }
    }
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { picking = true }.padding(vertical = 12.dp, horizontal = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBubble(AppIcon.History, MaterialTheme.colorScheme.primary, size = 36.dp)
        Column(Modifier.weight(1f).padding(start = Spacing.md)) {
            Text("Clean up", style = MaterialTheme.typography.bodyLarge)
            val period = days?.let { "Trash empties after $it days" } ?: "Trash never empties by itself"
            val lastText = last?.let { (at, n) ->
                val day = java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneId.systemDefault()).format(java.time.format.DateTimeFormatter.ofPattern("d MMM"))
                "Last cleaned: $day, ${if (n == 1) "1 entry" else "$n entries"} removed"
            }
            Text(
                listOfNotNull(period, lastText).joinToString("\n"),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        AppIconView(AppIcon.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (picking) {
        AlertDialog(
            onDismissRequest = { picking = false },
            title = { Text("Empty Trash after") },
            text = {
                Column {
                    Text(
                        "Entries in Trash are deleted for good after this long. Each one shows its date in Trash.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(bottom = Spacing.sm),
                    )
                    com.darsh.expensetracker.feature.transactions.domain.CleanUp.CHOICES.forEach { d ->
                        Row(
                            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable { choose(d) }.padding(vertical = Spacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = d == days, onClick = { choose(d) })
                            Text(com.darsh.expensetracker.feature.transactions.domain.CleanUp.label(d), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { picking = false }) { Text("Close") } },
        )
    }
    asking?.let { (d, n) ->
        AlertDialog(
            onDismissRequest = { asking = null },
            title = { Text("Delete ${if (n == 1) "1 entry" else "$n entries"} from Trash?") },
            text = { Text("With ${com.darsh.expensetracker.feature.transactions.domain.CleanUp.label(d)}, the next clean up deletes ${if (n == 1) "1 entry" else "$n entries"} in Trash for good.") },
            confirmButton = {
                TextButton(onClick = { viewModel.setTrashKeepDays(d); asking = null }) { Text("Change", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { asking = null }) { Text("Cancel") } },
        )
    }
}

/** Settings > Default account (spec 9.8): the account new entries and quick add start with. */
@Composable
private fun DefaultAccountRow(selected: String?, accounts: List<AccountWithBalance>, onPick: (String) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(enabled = accounts.isNotEmpty()) { picking = true }
            .padding(vertical = 12.dp, horizontal = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBubble(AppIcon.Wallet, MaterialTheme.colorScheme.primary, size = 36.dp)
        Column(Modifier.weight(1f).padding(start = Spacing.md)) {
            Text("Default account", style = MaterialTheme.typography.bodyLarge)
            Text(
                accounts.firstOrNull { it.id == selected }?.name ?: "None yet",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        AppIconView(AppIcon.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (picking) {
        AlertDialog(
            onDismissRequest = { picking = false },
            title = { Text("Default account") },
            text = {
                Column {
                    Text(
                        "New entries start with this account. You can still change it on each entry.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(bottom = Spacing.sm),
                    )
                    accounts.forEach { a ->
                        Row(
                            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable { onPick(a.id); picking = false }
                                .padding(vertical = Spacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = a.id == selected, onClick = { onPick(a.id); picking = false })
                            Text(a.name, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { picking = false }) { Text("Close") } },
        )
    }
}

/**
 * Settings > Month starts on (spec 18.1): the day each month begins, such as payday. Every "this month" in the app
 * follows it. One tap on a day picks it.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun MonthStartRow(day: Int, onPick: (Int) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(onClickLabel = "Change the month start day") { picking = true }
            .padding(vertical = 12.dp, horizontal = Spacing.sm).testTag("month-start"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBubble(AppIcon.Calendar, MaterialTheme.colorScheme.primary, size = 36.dp)
        Column(Modifier.weight(1f).padding(start = Spacing.md)) {
            Text("Month starts on", style = MaterialTheme.typography.bodyLarge)
            Text(com.darsh.expensetracker.core.common.PayMonth.dayLabel(day), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        AppIconView(AppIcon.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (picking) MonthStartSheet(day, onPick, onClose = { picking = false })
}

/**
 * The month start picker (issue 190): a bottom sheet with the 28 days as a full-width 7 x 4 grid, one short line,
 * and what "this month" becomes. A tap saves the day at once; Done, a swipe down or Back closes it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MonthStartSheet(day: Int, onPick: (Int) -> Unit, onClose: () -> Unit) {
    val pay = com.darsh.expensetracker.core.common.PayMonth
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = Spacing.md).navigationBarsPadding().testTag("month-start-sheet"),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Text("Month starts on", style = MaterialTheme.typography.titleLarge)
            Text("Such as the day your salary comes.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Column(Modifier.fillMaxWidth().padding(vertical = Spacing.sm)) {
                (pay.FIRST_DAY..pay.LAST_DAY).chunked(7).forEach { week ->
                    Row(Modifier.fillMaxWidth()) {
                        week.forEach { d ->
                            val chosen = d == day
                            Box(
                                Modifier.weight(1f).aspectRatio(1f).padding(3.dp)
                                    .clip(androidx.compose.foundation.shape.CircleShape)
                                    .background(if (chosen) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent)
                                    .clickable(onClickLabel = "Start on the ${pay.dayLabel(d)}") { onPick(d) }
                                    .testTag("month-start-$d"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    d.toString(),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (chosen) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }
            val month = pay.now(java.time.LocalDate.now(), day)
            val shortDate = java.time.format.DateTimeFormatter.ofPattern("d MMM")
            Text(
                "This month runs " + pay.start(month, day).format(shortDate) + " to " + pay.end(month, day).format(shortDate),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.testTag("month-start-preview"),
            )
            PrimaryButton("Done", onClick = onClose, modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm).testTag("month-start-done"))
            Spacer(Modifier.height(Spacing.lg))
        }
    }
}

/** Settings > Reminders > Daily log reminders (spec 9.3): three reminders, each with its own on/off and time. */
@Composable
private fun DailyRemindersCard(viewModel: AppViewModel, notificationsAllowed: Boolean, onAllowNotifications: () -> Unit) {
    val slots = viewModel.dailyReminders.collectAsStateWithLifecycle().value ?: return
    val context = LocalContext.current.applicationContext
    // Any change books the next reminder again.
    androidx.compose.runtime.LaunchedEffect(slots) { com.darsh.expensetracker.reminders.DailyReminderScheduler.book(context, slots) }
    var editing by remember { mutableStateOf<com.darsh.expensetracker.core.common.DailyReminders.Slot?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }

    SectionHeading("Reminders")
    SettingsGroup {
        Text(
            "Daily log reminders. Each one stays quiet if you added something since the one before.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(Spacing.sm),
        )
        slots.forEach { s ->
            // One line each: the name, its time and the switch, all on the same centre line (Darsh, 23 Dec 2026).
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = Spacing.sm).testTag("reminder-row-${s.number}"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(s.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                TimePill(com.darsh.expensetracker.core.common.ClockStyle.time(s.time), "Change the ${s.name} time", "reminder-time-${s.number}") { editing = s }
                Spacer(Modifier.width(Spacing.sm))
                androidx.compose.material3.Switch(
                    modifier = Modifier.semantics { contentDescription = "${s.name} reminder" },
                    checked = s.enabled,
                    onCheckedChange = { on ->
                        if (on && !notificationsAllowed) onAllowNotifications()
                        viewModel.setDailyReminder(s.number, enabled = on) { problem = it }
                    },
                )
            }
        }
        problem?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(Spacing.sm)) }
        if (!notificationsAllowed && slots.any { it.enabled }) {
            Row(Modifier.fillMaxWidth().padding(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Text("Notifications are off for this app", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
                TextButton(onClick = onAllowNotifications) { Text("Turn on") }
            }
        }
    }

    editing?.let { s ->
        var picked by remember(s) { mutableStateOf(s.time.hour to s.time.minute) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(s.name) },
            text = { com.darsh.expensetracker.core.designsystem.WheelTimePicker(s.time.hour, s.time.minute, onChange = { h, m -> picked = h to m }) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.setDailyReminder(s.number, time = java.time.LocalTime.of(picked.first, picked.second)) { problem = it }
                    editing = null
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancel") } },
        )
    }
}

private val RAINBOW = listOf(0, 60, 120, 180, 240, 300, 360).map { Color.hsl(it.toFloat(), 0.85f, 0.6f) }

/**
 * Make your own colour theme (spec 20.1): a rainbow slider for the colour, a slider for how strong it is, and a live
 * preview of a button, a chosen chip and a card in your colours. Use this colour saves it and switches to it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OwnColourSheet(
    start: com.darsh.expensetracker.core.designsystem.OwnColour.Pick,
    dark: Boolean,
    onSave: (com.darsh.expensetracker.core.designsystem.OwnColour.Pick) -> Unit,
    onClose: () -> Unit,
) {
    var hue by remember { mutableStateOf(start.hue.toFloat()) }
    var strength by remember { mutableStateOf(start.strength.toFloat()) }
    val pick = com.darsh.expensetracker.core.designsystem.OwnColour.Pick(hue.toInt().mod(360), strength.toInt())
    val colors = com.darsh.expensetracker.core.designsystem.OwnColour.colors(pick)
    val scheme = if (dark) com.darsh.expensetracker.core.designsystem.darkColors(colors) else com.darsh.expensetracker.core.designsystem.lightColors(colors)
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = Spacing.md).navigationBarsPadding().testTag("own-colour-sheet"),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Text("Make your own", style = MaterialTheme.typography.titleLarge)
            Text("Slide to pick a colour. The app works out the rest so text stays easy to read.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Colour", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = Spacing.sm))
            Box(contentAlignment = Alignment.Center) {
                Box(Modifier.fillMaxWidth().padding(horizontal = 10.dp).height(12.dp).clip(CircleShape).background(Brush.horizontalGradient(RAINBOW)))
                androidx.compose.material3.Slider(
                    value = hue, onValueChange = { hue = it }, valueRange = 0f..359f,
                    colors = androidx.compose.material3.SliderDefaults.colors(
                        thumbColor = Color.hsl(hue, 0.85f, 0.6f),
                        activeTrackColor = Color.Transparent, inactiveTrackColor = Color.Transparent,
                    ),
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Colour" }.testTag("own-colour-hue"),
                )
            }
            Text("How strong", style = MaterialTheme.typography.titleSmall)
            Box(contentAlignment = Alignment.Center) {
                Box(
                    Modifier.fillMaxWidth().padding(horizontal = 10.dp).height(12.dp).clip(CircleShape)
                        .background(Brush.horizontalGradient(listOf(Color.hsl(hue, 0.12f, 0.6f), Color.hsl(hue, 0.95f, 0.6f)))),
                )
                androidx.compose.material3.Slider(
                    value = strength, onValueChange = { strength = it }, valueRange = 0f..100f,
                    colors = androidx.compose.material3.SliderDefaults.colors(
                        thumbColor = if (dark) colors.dark else colors.light,
                        activeTrackColor = Color.Transparent, inactiveTrackColor = Color.Transparent,
                    ),
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = "How strong" }.testTag("own-colour-strength"),
                )
            }
            // A live preview in your colours.
            MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) {
                AppCard(Modifier.fillMaxWidth().padding(top = Spacing.sm).testTag("own-colour-preview")) {
                    Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        Text("Preview", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Chosen", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.secondaryContainer).padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                            Box(Modifier.weight(1f).height(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
                                Box(Modifier.fillMaxWidth(0.62f).height(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                            }
                        }
                        Text(
                            "Save", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.primary).padding(horizontal = 20.dp, vertical = 10.dp),
                        )
                    }
                }
            }
            PrimaryButton("Use this colour", onClick = { onSave(pick) }, modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm).testTag("own-colour-save"))
            Spacer(Modifier.height(Spacing.lg))
        }
    }
}

/** A time you can tap to change, as a soft rounded pill beside its switch, 48 dp tall to be easy to tap. */
@Composable
private fun TimePill(text: String, label: String, tag: String, onClick: () -> Unit) {
    Box(
        Modifier.heightIn(min = 48.dp).clip(MaterialTheme.shapes.extraLarge)
            .clickable(onClickLabel = label, onClick = onClick).testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        // A pencil inside the pill says "tap to change" without any extra words.
        Row(
            Modifier.clip(MaterialTheme.shapes.extraLarge).background(MaterialTheme.colorScheme.secondaryContainer)
                .padding(start = 12.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
            AppIconView(AppIcon.Edit, null, size = 16.dp, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.padding(start = 6.dp))
        }
    }
}

/** Settings > Reminders > Weekly recap (spec 13.6): a calm Sunday evening summary of the week. */
@Composable
private fun WeeklyRecapCard(viewModel: AppViewModel, notificationsAllowed: Boolean, onAllowNotifications: () -> Unit) {
    val (on, time) = viewModel.weeklyRecap.collectAsStateWithLifecycle().value ?: return
    val context = LocalContext.current.applicationContext
    // Any change books the next Sunday again (switched off, nothing is booked).
    androidx.compose.runtime.LaunchedEffect(on, time) {
        com.darsh.expensetracker.reminders.WeeklyRecapScheduler.bookFromSettings(context)
    }
    var editing by remember { mutableStateOf(false) }
    Spacer(Modifier.height(Spacing.sm))
    SettingsGroup {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.sm, vertical = Spacing.sm).testTag("weekly-recap-row"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(end = Spacing.sm)) {
                Text("Weekly recap", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "Sunday evening: what you spent this week and how it compares.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TimePill("Sun " + com.darsh.expensetracker.core.common.ClockStyle.time(time), "Change the weekly recap time", "weekly-recap-time") { editing = true }
            Spacer(Modifier.width(Spacing.sm))
            androidx.compose.material3.Switch(
                modifier = Modifier.semantics { contentDescription = "Weekly recap" }.testTag("weekly-recap-switch"),
                checked = on,
                onCheckedChange = { turnOn ->
                    if (turnOn && !notificationsAllowed) onAllowNotifications()
                    viewModel.setWeeklyRecap(on = turnOn)
                },
            )
        }
        if (!notificationsAllowed && on) {
            Row(Modifier.fillMaxWidth().padding(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Text("Notifications are off for this app", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
                TextButton(onClick = onAllowNotifications) { Text("Turn on") }
            }
        }
    }
    if (editing) {
        var picked by remember { mutableStateOf(time.hour to time.minute) }
        AlertDialog(
            onDismissRequest = { editing = false },
            title = { Text("Weekly recap") },
            text = { com.darsh.expensetracker.core.designsystem.WheelTimePicker(time.hour, time.minute, onChange = { h, m -> picked = h to m }) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.setWeeklyRecap(time = java.time.LocalTime.of(picked.first, picked.second))
                    editing = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { editing = false }) { Text("Cancel") } },
        )
    }
}
