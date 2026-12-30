package com.lagradost.cloudstream3.syncproviders

abstract class AccountManager {
    companion object {
        const val NONE_ID: Int = -1
        @JvmStatic val aniListApi = com.lagradost.cloudstream3.syncproviders.providers.AniListApi()
        @JvmStatic val simklApi = com.lagradost.cloudstream3.syncproviders.providers.SimklApi()
        @JvmStatic val allApis = arrayOf(aniListApi, simklApi)
        @JvmStatic val syncApis = arrayOf(aniListApi, simklApi)
        const val APP_STRING = "cloudstreamapp"
        const val APP_STRING_REPO = "cloudstreamrepo"
        const val APP_STRING_PLAYER = "cloudstreamplayer"
        const val APP_STRING_SEARCH = "cloudstreamsearch"
        const val APP_STRING_RESUME_WATCHING = "cloudstreamcontinuewatching"
        const val APP_STRING_SHARE = "csshare"
        const val ACCOUNT_TOKEN = "auth_tokens"
        const val ACCOUNT_IDS = "auth_ids"
    }
}
