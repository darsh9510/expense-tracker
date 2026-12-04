package com.darsh.expensetracker

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/** The app process. Hilt starts here and hands every part of the app what it needs. */
@HiltAndroidApp
class ExpenseTrackerApp : Application()
