package com.example.i18n

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.annotation.StringRes
import com.example.data.model.AppLanguage
import java.util.Locale

/**
 * Applies the language chosen inside the app (Arabic by default) to every context:
 * activities, services, receivers and notifications.
 *
 * On Android 13+ the system per-app language API is used, so the choice also shows in
 * system settings. On older versions each context is wrapped with a configuration
 * that carries the chosen locale.
 */
object AppLocale {
    private const val PREFS = "care_monitor_prefs"
    private const val KEY_LANGUAGE = "key_app_language"

    private lateinit var appContext: Context

    fun init(context: Context) {
        appContext = context.applicationContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val lm = appContext.getSystemService(LocaleManager::class.java)
            val wanted = LocaleList.forLanguageTags(stored(appContext).code)
            if (lm != null && lm.applicationLocales != wanted) lm.applicationLocales = wanted
        }
    }

    fun stored(context: Context): AppLanguage {
        val code = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_LANGUAGE, AppLanguage.ARABIC.code)
        return if (code == AppLanguage.ENGLISH.code) AppLanguage.ENGLISH else AppLanguage.ARABIC
    }

    fun locale(): Locale = if (::appContext.isInitialized) locale(appContext) else Locale.forLanguageTag("ar")

    fun locale(context: Context): Locale = Locale.forLanguageTag(stored(context).code)

    /**
     * Applies [language] after it was saved to preferences. Returns true when the caller
     * must recreate the activity itself (Android 12 and older).
     */
    fun apply(context: Context, language: AppLanguage): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.getSystemService(LocaleManager::class.java)?.applicationLocales =
                LocaleList.forLanguageTags(language.code)
            return false
        }
        return true
    }

    /** A context whose resources use the app language. */
    fun wrap(base: Context): Context {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return base
        val locale = locale(base)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }

    /** Resolves a string in the app language from code that has no UI context. */
    fun string(@StringRes id: Int, vararg args: Any): String {
        // Plain JVM unit tests never create the Application.
        if (!::appContext.isInitialized) return ""
        val res = wrap(appContext).resources
        return if (args.isEmpty()) res.getString(id) else res.getString(id, *args)
    }

    val isArabic: Boolean get() = !::appContext.isInitialized || stored(appContext) == AppLanguage.ARABIC
}

/** Shorthand for [AppLocale.string]. */
fun str(@StringRes id: Int, vararg args: Any): String = AppLocale.string(id, *args)
