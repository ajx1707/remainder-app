package com.dayblock.app.config

/**
 * Pre-configured Supabase Project URL & client-side Publishable Key.
 * Never place `sb_secret_...` keys in client apps or APKs.
 */
object SupabaseConfig {
    const val SUPABASE_URL: String = "https://tdrxieamshguofxkqkbd.supabase.co"
    const val SUPABASE_ANON_KEY: String = "sb_publishable_XkF4L-7RT_SNLvESvgVCTQ_eMX0jCbQ"
    const val DEFAULT_WORKSPACE_ID: String = "default"
}
