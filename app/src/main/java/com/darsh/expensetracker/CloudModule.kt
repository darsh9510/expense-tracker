package com.darsh.expensetracker

import com.darsh.expensetracker.core.common.CloudConfig
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Hands the cloud settings from the build (spec 7.1) to the rest of the app. */
@Module
@InstallIn(SingletonComponent::class)
object CloudModule {
    @Provides
    fun cloudConfig(): CloudConfig = CloudConfig(
        supabaseUrl = BuildConfig.SUPABASE_URL,
        supabasePublishableKey = BuildConfig.SUPABASE_PUBLISHABLE_KEY,
        googleWebClientId = BuildConfig.GOOGLE_WEB_CLIENT_ID,
        aiFunction = if (BuildConfig.DEBUG) "ai-test" else "ai",
    )
}
