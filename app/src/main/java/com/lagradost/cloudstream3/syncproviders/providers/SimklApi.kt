package com.lagradost.cloudstream3.syncproviders.providers

import com.lagradost.cloudstream3.syncproviders.AuthData
import com.lagradost.cloudstream3.syncproviders.AuthLoginPage
import com.lagradost.cloudstream3.syncproviders.AuthToken
import com.lagradost.cloudstream3.syncproviders.AuthUser
import com.lagradost.cloudstream3.syncproviders.SyncAPI
import com.lagradost.cloudstream3.syncproviders.SyncIdName

class SimklApi : SyncAPI() {
    override val name = "Simkl"
    override val idPrefix = "simkl"
    override val icon: Int? = null
    override val requiresLogin = true
    override val mainUrl = "https://simkl.com"
    override val redirectUrlIdentifier = "simkllogin"
    override val createAccountUrl = "https://simkl.com/signup"
    override val hasOAuth2 = true
    override val syncIdName: SyncIdName? = null

    override fun loginRequest(): AuthLoginPage? = null
    override suspend fun login(redirectUrl: String, payload: String?): AuthToken? = null
    override suspend fun refreshToken(token: AuthToken): AuthToken? = null
    override suspend fun user(token: AuthToken?): AuthUser? = null
    override fun urlToId(url: String): String? = null
    override suspend fun search(auth: AuthData?, query: String): List<SyncSearchResult>? = null
    override suspend fun load(auth: AuthData?, id: String): SyncResult? = null
    override suspend fun status(auth: AuthData?, id: String): AbstractSyncStatus? = null
    override suspend fun library(auth: AuthData?): LibraryMetadata? = null
    override suspend fun updateStatus(auth: AuthData?, id: String, newStatus: AbstractSyncStatus): Boolean = false
}
