package com.darsh.expensetracker

import android.content.Context
import com.darsh.expensetracker.core.common.CloudConfig
import com.darsh.expensetracker.core.database.testdata.TestData
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Hands the cloud settings from the build (spec 7.1) to the rest of the app. */
@Module
@InstallIn(SingletonComponent::class)
object CloudModule {
    @Provides
    fun cloudConfig(@ApplicationContext context: Context): CloudConfig =
        // With test data (spec 9.5) the app has no cloud at all: nothing can sync or reach the AI.
        if (TestData.isOn(context)) CloudConfig("", "", "") else CloudConfig(
        supabaseUrl = BuildConfig.SUPABASE_URL,
        supabasePublishableKey = BuildConfig.SUPABASE_PUBLISHABLE_KEY,
        googleWebClientId = BuildConfig.GOOGLE_WEB_CLIENT_ID,
        aiFunction = if (BuildConfig.DEBUG) "ai-test" else "ai",
    )
}
