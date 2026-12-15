package com.herorush.game.ui.i18n

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

/** Languages the game ships. Strings: res/values (English, default) and res/values-tr (Turkish). */
enum class AppLanguage(val tag: String?) {
    SYSTEM(null), ENGLISH("en"), TURKISH("tr");

    companion object {
        fun fromTag(tag: String?): AppLanguage = entries.firstOrNull { it.tag != null && it.tag == tag } ?: SYSTEM
    }
}

/**
 * Makes every `stringResource` below it resolve in [language], without restarting the Activity.
 * The base context stays reachable through the [ContextWrapper], so Activity lookups keep working.
 */
@Composable
fun ProvideAppLanguage(language: AppLanguage, content: @Composable () -> Unit) {
    val tag = language.tag
    if (tag == null) {
        content()
        return
    }
    val base = LocalContext.current
    val baseConfig = LocalConfiguration.current
    val config = remember(baseConfig, tag) {
        Configuration(baseConfig).apply { setLocale(Locale.forLanguageTag(tag)) }
    }
    val context = remember(base, config) { LocalizedContext(base, base.createConfigurationContext(config).resources) }
    CompositionLocalProvider(LocalContext provides context, LocalConfiguration provides config, content = content)
}

private class LocalizedContext(base: Context, private val res: Resources) : ContextWrapper(base) {
    override fun getResources(): Resources = res
}
