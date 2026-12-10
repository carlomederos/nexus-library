package dev.nexus.library.home

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Modo launcher: un activity-alias con CATEGORY_HOME, apagado por defecto. Al activarlo, Nexus aparece
 * como opción de “pantalla de inicio”; el usuario la elige (o la cambia) desde los ajustes del sistema.
 */
@Singleton
class HomeMode @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val alias = ComponentName(context.packageName, ALIAS_CLASS)
    private val _enabled = MutableStateFlow(readEnabled())
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    private fun readEnabled(): Boolean =
        context.packageManager.getComponentEnabledSetting(alias) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED

    fun setEnabled(enabled: Boolean) {
        context.packageManager.setComponentEnabledSetting(
            alias,
            if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP,
        )
        _enabled.value = readEnabled()
    }

    /** ¿Nexus es ahora mismo la pantalla de inicio predeterminada? */
    fun isDefaultHome(): Boolean {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return context.packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName == context.packageName
    }

    fun homeSettingsIntent(): Intent = Intent(Settings.ACTION_HOME_SETTINGS)

    private companion object {
        const val ALIAS_CLASS = "dev.nexus.library.HomeAlias"
    }
}
