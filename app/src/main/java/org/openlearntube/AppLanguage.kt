package org.openlearntube

import android.content.Context
import android.content.res.Configuration
import android.view.ContextThemeWrapper
import java.util.Locale

/**
 * The app's interface language. Media3 ships its own player and notification strings, which would otherwise
 * follow the device language, so on an English device TalkBack read "Play" and "Settings" among Vietnamese
 * labels.
 */
internal val APP_LOCALE: Locale=Locale.forLanguageTag("vi")

// Only the locale is set; every other field stays undefined, so the font scale, night mode and density of the
// base context carry over.
private fun appLanguage()=Configuration().apply { setLocale(APP_LOCALE) }

/** A context for Media3 views: the app language and the app theme, whose attributes resolve in that language. */
internal fun Context.inAppLanguage():Context=
    ContextThemeWrapper(this,R.style.Theme_OpenLearnTube).apply { applyOverrideConfiguration(appLanguage()) }

/** A base context in the app language, for a component such as the playback service that has no theme. */
internal fun Context.withAppLanguage():Context=createConfigurationContext(appLanguage())
