package com.music.bitchord

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

/** The home screen icons there are to pick from, drawn by tools/icons.py. Each is an activity-alias in the manifest. */
enum class AppIcon(val alias: String, val iconRes: Int) {
    Midnight("LauncherDefault", R.mipmap.ic_launcher),
    Sunset("LauncherSunset", R.mipmap.ic_sunset),
    Rain("LauncherRain", R.mipmap.ic_rain),
    Neon("LauncherNeon", R.mipmap.ic_neon),
    Honey("LauncherHoney", R.mipmap.ic_honey),
    Paper("LauncherPaper", R.mipmap.ic_paper),
    Ink("LauncherInk", R.mipmap.ic_ink),
    Record("LauncherRecord", R.mipmap.ic_record),
    Headphones("LauncherHeadphones", R.mipmap.ic_phones),
    Cassette("LauncherCassette", R.mipmap.ic_cassette),
    Bars("LauncherBars", R.mipmap.ic_bars),
    Pixel("LauncherPixel", R.mipmap.ic_pixel),
    Valley("LauncherValley", R.mipmap.ic_valley),
    Waves("LauncherWaves", R.mipmap.ic_waves),
    Stripes("LauncherStripes", R.mipmap.ic_stripes),
    Candy("LauncherCandy", R.mipmap.ic_candy),
    Gold("LauncherGold", R.mipmap.ic_gold),
    Tube("LauncherTube", R.mipmap.ic_tube),
    Heart("LauncherHeart", R.mipmap.ic_heart),
    Aurora("LauncherAurora", R.mipmap.ic_aurora);

    private fun component(context: Context) =
        ComponentName(context.packageName, "com.music.bitchord.$alias")

    /**
     * An icon that was picked can be gone from the next version, which would
     * leave the app installed and nowhere to be found. Run as an update lands.
     */
    class Mend : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED && context.packageManager.getLaunchIntentForPackage(context.packageName) == null) apply(context, Midnight)
        }
    }

    companion object {
        fun current(context: Context): AppIcon {
            val pm = context.packageManager
            return entries.firstOrNull {
                pm.getComponentEnabledSetting(it.component(context)) ==
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } ?: Midnight
        }

        /** Enables [icon] before disabling the rest so there is never a moment with no launcher entry. */
        fun apply(context: Context, icon: AppIcon) {
            val pm = context.packageManager
            pm.setComponentEnabledSetting(
                icon.component(context),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP,
            )
            entries.filter { it != icon }.forEach {
                pm.setComponentEnabledSetting(
                    it.component(context),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP,
                )
            }
        }
    }
}
