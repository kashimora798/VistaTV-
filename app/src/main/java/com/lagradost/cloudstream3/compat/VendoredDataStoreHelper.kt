package com.lagradost.cloudstream3.utils

import android.content.Context

object DataStoreHelper {
    data class Account(val keyIndex: Int)
    data class ResumeWatchingResult(val id: Int?, val parentId: Int?)

    val currentAccount: String get() = "0"
    fun getAccounts(context: Context): List<Account> = listOf(Account(0))
    fun getCurrentAccount(): Account? = Account(0)
    fun deleteAllResumeStateIds() {}
}
