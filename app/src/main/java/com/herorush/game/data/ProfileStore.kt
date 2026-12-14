package com.herorush.game.data

import android.content.Context
import com.herorush.game.progression.ItemCatalog
import com.herorush.game.progression.PlayerProfile
import kotlinx.serialization.json.Json

interface ProfileStore {
    fun load(): PlayerProfile?
    fun save(profile: PlayerProfile)
}

/** Saves the profile as JSON in SharedPreferences. Bump [KEY] only with a migration. */
class PrefsProfileStore(context: Context) : ProfileStore {
    private val prefs = context.getSharedPreferences("hero_rush", Context.MODE_PRIVATE)

    override fun load(): PlayerProfile? {
        val raw = prefs.getString(KEY, null) ?: return null
        return runCatching { json.decodeFromString<PlayerProfile>(raw) }
            .getOrNull()
            ?.let { p -> p.copy(inventory = p.inventory.filter { ItemCatalog.contains(it.defId) }) }
    }

    override fun save(profile: PlayerProfile) {
        prefs.edit().putString(KEY, json.encodeToString(PlayerProfile.serializer(), profile)).apply()
    }

    companion object {
        private const val KEY = "profile_v1"
        val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
    }
}
