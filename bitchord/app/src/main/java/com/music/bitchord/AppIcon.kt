package com.music.bitchord

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/**
 * Launcher icon selector. In the merged Session + Pollinate app, Session's own
 * launcher aliases own the home-screen icon, so lookups and changes degrade
 * safely to [Default] when Pollinate's aliases are absent.
 */
enum class AppIcon(val alias: String, val iconRes: Int, val labelRes: Int, val previewRes: Int? = null) {
    Default("LauncherDefault", R.drawable.ic_brand_logo, R.string.app_icon_default),
    Monochrome("LauncherMonochrome", R.drawable.ic_brand_logo, R.string.app_icon_monochrome),
    LiquidGlass("LauncherGlassLight", R.drawable.ic_brand_logo, R.string.app_icon_liquid_glass, R.drawable.ic_brand_logo),
    LiquidGlassDark("LauncherGlassDark", R.drawable.ic_brand_logo, R.string.app_icon_liquid_glass_dark, R.drawable.ic_brand_logo),
    LiquidGlassClear("LauncherGlassClear", R.drawable.ic_brand_logo, R.string.app_icon_liquid_glass_clear, R.drawable.ic_brand_logo),
    LiquidGlassClearDark("LauncherGlassClearDark", R.drawable.ic_brand_logo, R.string.app_icon_liquid_glass_clear_dark, R.drawable.ic_brand_logo),
    SamsungGlass("LauncherSamsungGlass", R.drawable.ic_brand_logo, R.string.app_icon_samsung_glass, R.drawable.ic_brand_logo),
    SamsungGlassDark("LauncherSamsungGlassDark", R.drawable.ic_brand_logo, R.string.app_icon_samsung_glass_dark, R.drawable.ic_brand_logo),
    SamsungGlassClear("LauncherSamsungGlassClear", R.drawable.ic_brand_logo, R.string.app_icon_samsung_glass_clear, R.drawable.ic_brand_logo),
    SamsungGlassClearDark("LauncherSamsungGlassClearDark", R.drawable.ic_brand_logo, R.string.app_icon_samsung_glass_clear_dark, R.drawable.ic_brand_logo),
    PixelGlass("LauncherPixelGlass", R.drawable.ic_brand_logo, R.string.app_icon_pixel_glass, R.drawable.ic_brand_logo),
    PixelGlassDark("LauncherPixelGlassDark", R.drawable.ic_brand_logo, R.string.app_icon_pixel_glass_dark, R.drawable.ic_brand_logo),
    PixelGlassClear("LauncherPixelGlassClear", R.drawable.ic_brand_logo, R.string.app_icon_pixel_glass_clear, R.drawable.ic_brand_logo),
    PixelGlassClearDark("LauncherPixelGlassClearDark", R.drawable.ic_brand_logo, R.string.app_icon_pixel_glass_clear_dark, R.drawable.ic_brand_logo),
    NeonSilver("LauncherNeonSilver", R.drawable.ic_brand_logo, R.string.app_icon_neon_silver, R.drawable.ic_brand_logo),
    NeonCyan("LauncherNeonCyan", R.drawable.ic_brand_logo, R.string.app_icon_neon_cyan, R.drawable.ic_brand_logo),
    NeonViolet("LauncherNeonViolet", R.drawable.ic_brand_logo, R.string.app_icon_neon_violet, R.drawable.ic_brand_logo),
    SamsungNeonSilver("LauncherSamsungNeonSilver", R.drawable.ic_brand_logo, R.string.app_icon_samsung_neon_silver, R.drawable.ic_brand_logo),
    SamsungNeonCyan("LauncherSamsungNeonCyan", R.drawable.ic_brand_logo, R.string.app_icon_samsung_neon_cyan, R.drawable.ic_brand_logo),
    SamsungNeonViolet("LauncherSamsungNeonViolet", R.drawable.ic_brand_logo, R.string.app_icon_samsung_neon_violet, R.drawable.ic_brand_logo),
    PixelNeonSilver("LauncherPixelNeonSilver", R.drawable.ic_brand_logo, R.string.app_icon_pixel_neon_silver, R.drawable.ic_brand_logo),
    PixelNeonCyan("LauncherPixelNeonCyan", R.drawable.ic_brand_logo, R.string.app_icon_pixel_neon_cyan, R.drawable.ic_brand_logo),
    PixelNeonViolet("LauncherPixelNeonViolet", R.drawable.ic_brand_logo, R.string.app_icon_pixel_neon_violet, R.drawable.ic_brand_logo);

    private fun component(context: Context) =
        ComponentName(context.packageName, "com.music.bitchord.$alias")

    companion object {
        fun current(context: Context): AppIcon {
            val pm = context.packageManager
            return entries.firstOrNull {
                runCatching {
                    pm.getComponentEnabledSetting(it.component(context)) ==
                        PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                }.getOrDefault(false)
            } ?: Default
        }

        fun apply(context: Context, icon: AppIcon) {
            val pm = context.packageManager
            runCatching {
                pm.setComponentEnabledSetting(
                    icon.component(context),
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP,
                )
            }
            entries.filter { it != icon }.forEach {
                runCatching {
                    pm.setComponentEnabledSetting(
                        it.component(context),
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP,
                    )
                }
            }
        }
    }
}
