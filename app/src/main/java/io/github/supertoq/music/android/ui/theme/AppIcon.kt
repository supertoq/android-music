package io.github.supertoq.music.android.ui.theme

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import io.github.supertoq.music.android.R

/**
 * The launcher icons to choose from in Settings › Theming, in the order shown there: each one an alias of the main
 * activity in the manifest ([alias]), drawn in the picker from its [background] and [foreground].
 */
enum class LauncherIcon(val alias: String, val background: Color, @DrawableRes val foreground: Int, @StringRes val label: Int) {
    WHITE_ORANGE("LauncherLight", Color.White, R.drawable.ic_launcher_foreground, R.string.label_icon_white_orange),
    BLACK_ORANGE("LauncherDark", Color.Black, R.drawable.ic_launcher_foreground, R.string.label_icon_black_orange),
    BLACK_AMBER("LauncherAmber", Color.Black, R.drawable.ic_launcher_foreground_amber, R.string.label_icon_black_amber),
    BLACK_RED("LauncherRed", Color.Black, R.drawable.ic_launcher_foreground_red, R.string.label_icon_black_red),
}

/**
 * The launcher icon is chosen by hand (Settings › Theming › App icon), not with the base. Exactly one alias is enabled;
 * a new install starts with [DEFAULT], the one the manifest enables. The launcher may take a moment to show the change,
 * and switching closes the app's screen (its alias changes).
 */
object AppIcon {
    val DEFAULT = LauncherIcon.BLACK_ORANGE

    fun apply(context: Context, icon: LauncherIcon) {
        val packages = context.packageManager
        // Enable the new one first: there is never a moment without a launcher entry
        set(context, packages, icon, enabled = true)
        LauncherIcon.entries.filter { it != icon }.forEach { set(context, packages, it, enabled = false) }
    }

    /** The icon the launcher shows now: the enabled alias ([DEFAULT] as long as none was switched). */
    fun current(context: Context): LauncherIcon =
        LauncherIcon.entries.firstOrNull { isOn(context.packageManager, component(context, it), it) } ?: DEFAULT

    // The aliases' class names come from the namespace, not the application ID
    private fun component(context: Context, icon: LauncherIcon) = ComponentName(context.packageName, "io.github.supertoq.music.android.${icon.alias}")

    // The manifest's own default counts as "enabled" for the default icon only
    private fun isOn(packages: PackageManager, component: ComponentName, icon: LauncherIcon): Boolean {
        val now = packages.getComponentEnabledSetting(component)
        return now == PackageManager.COMPONENT_ENABLED_STATE_ENABLED || (now == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && icon == DEFAULT)
    }

    // Only change what differs
    private fun set(context: Context, packages: PackageManager, icon: LauncherIcon, enabled: Boolean) {
        val component = component(context, icon)
        val wanted = if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        if (isOn(packages, component, icon) != enabled) packages.setComponentEnabledSetting(component, wanted, PackageManager.DONT_KILL_APP)
    }
}
