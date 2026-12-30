package com.lagradost.cloudstream3.syncproviders

data class AuthToken(
    val accessToken: String? = null,
    val refreshToken: String? = null,
    val accessTokenLifetime: Long? = null,
    val refreshTokenLifetime: Long? = null,
    val payload: String? = null,
)

data class AuthUser(
    val name: String? = null,
    val id: Int? = null,
    val profilePicture: String? = null,
    val profilePictureHeaders: Map<String, String>? = null,
)

data class AuthData(val user: AuthUser? = null, val token: AuthToken? = null)

class AuthLoginPage(val url: String = "", val payload: String? = null)

class AuthPinData

class AuthLoginRequirement

class AuthLoginResponse

abstract class AuthRepo(open val api: AuthAPI) {
    open val name: String get() = api.name

    // MUST be a method (no `get` prefix) to match plugin bytecode.
    fun authData(): AuthData? = null
}

class SyncRepo(override val api: SyncAPI) : AuthRepo(api) {
    val syncIdName get() = api.syncIdName
    fun authUser(): AuthUser? = null
    suspend fun library(): kotlin.Result<SyncAPI.LibraryMetadata?> = kotlin.Result.success(null)
}
