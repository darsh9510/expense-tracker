package com.darsh.expensetracker

import android.content.Context
import android.content.Intent

/** Starts the app again from Home in a fresh process, so it opens the other database (spec 9.5). */
object AppRestart {
    fun restart(context: Context) {
        val intent = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        context.startActivity(intent)
        Runtime.getRuntime().exit(0)
    }
}
