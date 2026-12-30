package com.lagradost.cloudstream3.syncproviders.providers

import com.lagradost.cloudstream3.syncproviders.AuthData
import com.lagradost.cloudstream3.syncproviders.AuthLoginPage
import com.lagradost.cloudstream3.syncproviders.AuthToken
import com.lagradost.cloudstream3.syncproviders.AuthUser
import com.lagradost.cloudstream3.syncproviders.SyncAPI
import com.lagradost.cloudstream3.syncproviders.SyncIdName

class AniListApi : SyncAPI() {
    override val name = "AniList"
    override val idPrefix = "anilist"
    override val icon: Int? = null
    override val requiresLogin = true
    override val mainUrl = "https://anilist.co"
    override val redirectUrlIdentifier = "anilistlogin"
    override val createAccountUrl = "https://anilist.co/signup"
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

    data class CoverImage(val medium: String? = null, val large: String? = null, val extraLarge: String? = null)
    data class Title(val english: String? = null, val romaji: String? = null)
    data class MediaTitle(val romaji: String? = null, val english: String? = null, val native: String? = null, val userPreferred: String? = null)
    data class MediaCoverImage(val extraLarge: String? = null, val large: String? = null, val medium: String? = null, val color: String? = null)
    data class RecommendedMedia(val id: Int? = null, val title: Title? = null, val idMal: Int? = null, val coverImage: CoverImage? = null, val averageScore: Int? = null)
    data class Recommendation(val mediaRecommendation: RecommendedMedia? = null)
    data class RecommendationEdge(val node: Recommendation? = null)
    data class RecommendationConnection(val edges: List<RecommendationEdge> = emptyList(), val nodes: List<Recommendation> = emptyList())
    data class SeasonNextAiringEpisode(val episode: Int? = null, val timeUntilAiring: Int? = null)
    data class LikePageInfo(val total: Int? = null, val currentPage: Int? = null, val lastPage: Int? = null, val perPage: Int? = null, val hasNextPage: Boolean? = null)
}
