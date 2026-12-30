package com.lagradost.cloudstream3.plugins

data class PluginData(
    val internalName: String,
    val isOnline: Boolean = false,
    val filePath: String = "",
    val url: String? = null,
    val version: Int = 1,
)

object PluginManager {
    fun getPluginsOnline(): Array<PluginData> = emptyArray()
    fun getPluginsLocal(): Array<PluginData> = emptyArray()
    fun unloadPlugin(absolutePath: String) {}
}
