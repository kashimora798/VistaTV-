package com.lagradost.cloudstream3.ui.settings

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build

object Globals {
    @Suppress("unused")
    var beneneCount = 0

    const val PHONE: Int = 0b001
    const val TV: Int = 0b010
    const val EMULATOR: Int = 0b100

    private var layoutId = TV

    private fun Context.isAutoTv(): Boolean {
        val uiModeManager = getSystemService(Context.UI_MODE_SERVICE) as UiModeManager?
        val model = Build.MODEL.lowercase()
        return uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION ||
            Build.MODEL.contains("AFT") ||
            model.contains("firestick") ||
            model.contains("fire tv") ||
            model.contains("chromecast")
    }

    fun Context.updateTv() {
        layoutId = if (isAutoTv()) TV else PHONE
    }

    fun resolveFrom(context: Context) {
        layoutId = runCatching {
            val leanback = context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK) ||
                context.packageManager.hasSystemFeature("android.software.leanback_only")
            if (context.isAutoTv() || leanback) TV else PHONE
        }.getOrDefault(TV)
    }

    fun isLandscape(): Boolean =
        isLayout(TV or EMULATOR) ||
            Resources.getSystem().configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    fun isLayout(flags: Int): Boolean = (layoutId and flags) != 0
}
