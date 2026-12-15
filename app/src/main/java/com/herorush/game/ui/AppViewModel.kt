package com.herorush.game.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.herorush.game.data.PrefsProfileStore
import com.herorush.game.data.PrefsSettingsStore
import com.herorush.game.data.ProfileStore
import com.herorush.game.data.SettingsStore
import com.herorush.game.progression.PlayerProfile
import com.herorush.game.progression.ProgressionService
import com.herorush.game.progression.PurchaseResult
import com.herorush.game.progression.RunResult
import com.herorush.game.ui.i18n.AppLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Holds the profile; every rule is delegated to [ProgressionService]. */
class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val store: ProfileStore = PrefsProfileStore(app)
    private val settings: SettingsStore = PrefsSettingsStore(app)
    private val _profile = MutableStateFlow(store.load() ?: PlayerProfile.starter())
    val profile: StateFlow<PlayerProfile> = _profile.asStateFlow()

    private val _language = MutableStateFlow(AppLanguage.fromTag(settings.languageTag))
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    private fun commit(profile: PlayerProfile) {
        _profile.value = profile
        store.save(profile)
    }

    private fun commit(result: PurchaseResult): Boolean =
        if (result is PurchaseResult.Success) {
            commit(result.profile)
            true
        } else false

    fun buyUpgrade(id: String): Boolean = commit(ProgressionService.buyMetaUpgrade(_profile.value, id))
    fun upgradeItem(uid: Long): Boolean = commit(ProgressionService.upgradeItem(_profile.value, uid))
    fun equip(uid: Long) = commit(ProgressionService.equip(_profile.value, uid))
    fun sell(uid: Long) = commit(ProgressionService.sell(_profile.value, uid))
    fun applyRunResult(result: RunResult) = commit(ProgressionService.applyRunResult(_profile.value, result))
    fun buyHero(id: String): Boolean = commit(ProgressionService.buyHero(_profile.value, id))
    fun selectHero(id: String) = commit(ProgressionService.selectHero(_profile.value, id))
    fun selectCapeColor(index: Int) = commit(ProgressionService.selectCapeColor(_profile.value, index))

    fun setLanguage(language: AppLanguage) {
        settings.languageTag = language.tag
        _language.value = language
    }
}
