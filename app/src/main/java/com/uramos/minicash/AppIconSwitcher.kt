package com.uramos.minicash

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.uramos.minicash.data.preferences.AppIcon

/** Deja activo solo el alias de [icon]. Android puede cerrar la app al hacerlo: llamar al salir de ella. */
fun applyAppIcon(activity: Activity, icon: AppIcon) {
    if (isAliasEnabled(activity, icon) && AppIcon.entries.count { isAliasEnabled(activity, it) } == 1) return
    // La pantalla de arranque va primero: deshabilitar el alias puede terminar la actividad
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) activity.splashScreen.setSplashScreenTheme(splashTheme(icon))
    // Primero se activa el nuevo: en ningún momento puede quedar la app sin ícono
    setAlias(activity, icon, true)
    AppIcon.entries.filter { it != icon }.forEach { setAlias(activity, it, false) }
}

private fun aliasName(context: Context, icon: AppIcon) =
    ComponentName(context.packageName, "com.uramos.minicash.${icon.alias}")

private fun isAliasEnabled(context: Context, icon: AppIcon): Boolean =
    when (context.packageManager.getComponentEnabledSetting(aliasName(context, icon))) {
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
        // Sin tocar manda el manifiesto, que solo trae activo el azul
        PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> icon == AppIcon.BLUE
        else -> false
    }

private fun setAlias(context: Context, icon: AppIcon, enabled: Boolean) {
    context.packageManager.setComponentEnabledSetting(
        aliasName(context, icon),
        if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
        PackageManager.DONT_KILL_APP
    )
}

private fun splashTheme(icon: AppIcon): Int = when (icon) {
    AppIcon.BLUE -> R.style.Theme_Minicash_Starting
    AppIcon.GREEN -> R.style.Theme_Minicash_Starting_Green
    AppIcon.PURPLE -> R.style.Theme_Minicash_Starting_Purple
    AppIcon.PINK -> R.style.Theme_Minicash_Starting_Pink
    AppIcon.ORANGE -> R.style.Theme_Minicash_Starting_Orange
    AppIcon.DARK -> R.style.Theme_Minicash_Starting_Dark
    AppIcon.CHRISTMAS -> R.style.Theme_Minicash_Starting_Christmas
    AppIcon.DEAD_DAY -> R.style.Theme_Minicash_Starting_Deadday
    AppIcon.INDEPENDENCE -> R.style.Theme_Minicash_Starting_Independence
    AppIcon.VALENTINE -> R.style.Theme_Minicash_Starting_Valentine
}
