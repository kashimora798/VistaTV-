package com.lagradost.cloudstream3.ui.settings.extensions

data class RepositoryData(
    val name: String,
    val url: String,
    val iconUrl: String? = null,
) {
    constructor(name: String, url: String) : this(name, url, null)
}
