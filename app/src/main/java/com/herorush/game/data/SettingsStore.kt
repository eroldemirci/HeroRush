package com.herorush.game.data

import android.content.Context

/** Device settings that are not game progress (kept out of the profile JSON). */
interface SettingsStore {
    /** BCP-47 tag such as "en" or "tr"; null = follow the system language. */
    var languageTag: String?
}

class PrefsSettingsStore(context: Context) : SettingsStore {
    private val prefs = context.getSharedPreferences("hero_rush_settings", Context.MODE_PRIVATE)

    override var languageTag: String?
        get() = prefs.getString(KEY_LANGUAGE, null)
        set(value) {
            prefs.edit().apply { if (value == null) remove(KEY_LANGUAGE) else putString(KEY_LANGUAGE, value) }.apply()
        }

    private companion object {
        const val KEY_LANGUAGE = "language"
    }
}
