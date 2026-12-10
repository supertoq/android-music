package io.github.supertoq.music.android.ui.theme

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/**
 * The launcher icon follows the base: a dark icon on the dark base, a light one on the light base. They are two
 * aliases of the main activity in the manifest; exactly one is enabled. The launcher may take a moment to show the change.
 */
object AppIcon {
    private const val DARK = "io.github.supertoq.music.android.LauncherDark"
    private const val LIGHT = "io.github.supertoq.music.android.LauncherLight"

    fun apply(context: Context, base: AppBase) {
        val packages = context.packageManager
        val (on, off) = if (base == AppBase.LIGHT) LIGHT to DARK else DARK to LIGHT
        // Enable the new one first: there is never a moment without a launcher entry
        set(context, packages, on, enabled = true)
        set(context, packages, off, enabled = false)
    }

    private fun set(context: Context, packages: PackageManager, name: String, enabled: Boolean) {
        val component = ComponentName(context.packageName, name)
        val wanted = if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        // The manifest's own default counts as "enabled" for the dark one; only change what differs
        val now = packages.getComponentEnabledSetting(component)
        val isOn = now == PackageManager.COMPONENT_ENABLED_STATE_ENABLED || (now == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && name == DARK)
        if (isOn != enabled) packages.setComponentEnabledSetting(component, wanted, PackageManager.DONT_KILL_APP)
    }
}
