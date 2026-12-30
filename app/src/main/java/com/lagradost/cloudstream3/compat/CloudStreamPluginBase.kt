package com.lagradost.cloudstream3.plugins

import android.content.Context
import android.content.res.Resources

// Do NOT declare a manual `$stable` field; Compose compiler already generates it.
abstract class Plugin : BasePlugin() {
    open fun load(context: Context) {
        load()
    }

    var resources: Resources? = null
    var needsResources: Boolean = false
    var openSettings: ((context: Context) -> Unit)? = null
}
