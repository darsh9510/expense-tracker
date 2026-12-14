package com.darsh.expensetracker.quickadd

import android.app.PendingIntent
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.darsh.expensetracker.R

/**
 * "Add expense" in the Quick Settings panel (spec 15.4): tap it from any app and the quick add card opens over that
 * app. A locked phone asks to unlock first.
 */
class AddExpenseTile : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            state = Tile.STATE_INACTIVE
            label = getString(R.string.tile_add_expense)
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        if (isLocked) unlockAndRun { open() } else open()
    }

    private fun open() {
        val intent = QuickAddActivity.intent(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pending = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            startActivityAndCollapse(pending)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    companion object {
        /** Android 13 and later can add the tile from a button in Settings, after asking you. */
        val canAsk: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

        fun ask(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
            val bar = context.getSystemService(StatusBarManager::class.java) ?: return
            bar.requestAddTileService(
                ComponentName(context, AddExpenseTile::class.java),
                context.getString(R.string.tile_add_expense),
                Icon.createWithResource(context, R.drawable.ic_tile_add),
                context.mainExecutor,
            ) { }
        }
    }
}
