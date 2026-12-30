package com.lagradost.cloudstream3

import android.content.Context

class CloudStreamApp {
    companion object {
        @Volatile
        private var appContext: Context? = null

        fun setContext(context: Context) {
            appContext = context.applicationContext
        }

        fun getContext(): Context? = appContext

        // Keep as plain companion methods (NO @JvmStatic) to match plugin bytecode.
        fun setKey(path: String, value: Any?) =
            com.lagradost.cloudstream3.utils.DataStore.setKey(path, value)

        fun <T> getKey(path: String): T? = getKey(path, null)

        @Suppress("UNCHECKED_CAST")
        fun <T> getKey(path: String, defVal: T?): T? =
            (com.lagradost.cloudstream3.utils.DataStore.getKey(path, Any::class.java) as? T)
                ?: defVal

        fun removeKey(path: String) {
            appContext?.let {
                com.lagradost.cloudstream3.utils.DataStore.getSharedPrefs(it)
                    .edit().remove(path).apply()
            }
        }
    }
}
