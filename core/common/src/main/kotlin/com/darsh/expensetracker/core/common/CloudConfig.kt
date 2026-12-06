package com.darsh.expensetracker.core.common

/**
 * Where the cloud copy lives (spec 7.1). The values come from GitHub secrets at build time
 * (SUPABASE_URL, SUPABASE_PUBLISHABLE_KEY, GOOGLE_WEB_CLIENT_ID) and are never written in the code.
 * A build without them works fully offline.
 */
data class CloudConfig(
    val supabaseUrl: String,
    val supabasePublishableKey: String,
    val googleWebClientId: String,
) {
    val isSetUp: Boolean get() = supabaseUrl.isNotBlank() && supabasePublishableKey.isNotBlank() && googleWebClientId.isNotBlank()
}
