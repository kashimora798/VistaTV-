package com.lagradost.cloudstream3

import android.content.Context
import com.lagradost.cloudstream3.utils.DataStore
import com.lagradost.cloudstream3.utils.Event

class AcraApplication {
    companion object {
        val context: Context? get() = CloudStreamApp.getContext()

        fun <T> setKey(path: String, value: T) = CloudStreamApp.setKey(path, value)

        fun <T> setKey(folder: String, path: String, value: T) =
            CloudStreamApp.setKey(DataStore.getFolderName(folder, path), value)

        fun <T> getKey(path: String): T? = CloudStreamApp.getKey(path)

        fun <T> getKey(path: String, defVal: T?): T? = CloudStreamApp.getKey(path, defVal)

        fun removeKey(path: String) = CloudStreamApp.removeKey(path)

        fun removeKeys(folder: String): Int {
            val ctx = CloudStreamApp.getContext() ?: return 0
            return with(DataStore) { ctx.removeKeys(folder) }
        }
    }
}

class MainActivity {
    companion object {
        val afterPluginsLoadedEvent = Event<Boolean>()
        val mainPluginsLoadedEvent = Event<Boolean>()
        val afterRepositoryLoadedEvent = Event<Boolean>()
        val bookmarksUpdatedEvent = Event<Boolean>()
        val reloadHomeEvent = Event<Boolean>()
        val reloadLibraryEvent = Event<Boolean>()
        val reloadAccountEvent = Event<Boolean>()
    }
}
