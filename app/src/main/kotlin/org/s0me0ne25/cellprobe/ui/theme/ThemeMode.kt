// SPDX-License-Identifier: GPL-3.0-or-later

package org.s0me0ne25.cellprobe.ui.theme

import android.app.UiModeManager
import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.core.content.edit
import androidx.core.content.getSystemService
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

/**
 * The theme chosen in the settings (spec §9.2). The names are part of the
 * configuration format (spec §9.5): never change them.
 */
@Serializable
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Where the theme is read and written; [ThemePreference] on the phone. */
interface ThemeStore {
    fun get(): ThemeMode
    fun set(mode: ThemeMode)
}

/**
 * Where the theme is kept. Not in DataStore with the other settings: the
 * window must get it synchronously, before its first frame, or a dark
 * theme flashes white at start.
 *
 * From API 31 the system applies it itself ([UiModeManager.setApplicationNightMode]),
 * splash screen included; before that every activity applies it to its
 * resources ([withThemeMode]).
 */
class ThemePreference(context: Context) : ThemeStore {

    private val appContext = context.applicationContext
    private val preferences: SharedPreferences = appContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    override fun get(): ThemeMode = preferences.getString(KEY, null)
        ?.let { name -> ThemeMode.entries.firstOrNull { it.name == name } }
        ?: ThemeMode.SYSTEM

    /** The current mode, then every change. */
    val modes: Flow<ThemeMode> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key -> if (key == KEY) trySend(get()) }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        trySend(get())
        awaitClose { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }.conflate()

    override fun set(mode: ThemeMode) {
        preferences.edit { putString(KEY, mode.name) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            appContext.getSystemService<UiModeManager>()?.setApplicationNightMode(
                when (mode) {
                    ThemeMode.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
                    ThemeMode.LIGHT -> UiModeManager.MODE_NIGHT_NO
                    ThemeMode.DARK -> UiModeManager.MODE_NIGHT_YES
                },
            )
        }
    }

    private companion object {
        const val FILE = "ui"
        const val KEY = "theme"
    }
}

/**
 * Before API 31: recreates the activity when the theme changes while it
 * lives (the settings, a configuration import), so that [withThemeMode]
 * applies the new one. From API 31 the system recreates it itself.
 */
fun ComponentActivity.recreateOnThemeChange() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) return
    val preference = ThemePreference(this)
    val applied = preference.get()
    lifecycleScope.launch {
        repeatOnLifecycle(Lifecycle.State.STARTED) {
            preference.modes.first { it != applied }
            recreate()
        }
    }
}

/**
 * Before API 31: [base] with the night mode of the chosen theme, for an
 * activity's `attachBaseContext`. From API 31 the system does it.
 */
fun Context.withThemeMode(base: Context = this): Context {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) return base
    val night = when (ThemePreference(base).get()) {
        ThemeMode.SYSTEM -> return base
        ThemeMode.LIGHT -> Configuration.UI_MODE_NIGHT_NO
        ThemeMode.DARK -> Configuration.UI_MODE_NIGHT_YES
    }
    val configuration = Configuration(base.resources.configuration)
    configuration.uiMode = (configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or night
    return base.createConfigurationContext(configuration)
}
