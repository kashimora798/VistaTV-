package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "playlists")
data class PlaylistSourceEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val name: String,
  val manifestUrl: String,
  val channelCount: Int,
  val lastSyncedAt: Long,
  val isActive: Boolean = true,
  val isBuiltIn: Boolean = false,
  val cachedRawM3u: String = "",
  val sourceType: String = "M3U",
  val addonVersion: String? = null,
)

@Entity(
  tableName = "channels",
  indices = [Index("playlistId"), Index("groupTitle"), Index("isFavorite"), Index("number")],
)
data class ChannelEntity(
  @PrimaryKey val id: String,
  val number: Int,
  val name: String,
  val streamUrl: String,
  val logoUrl: String?,
  val groupTitle: String,
  val tvgId: String,
  val language: String,
  val playlistId: Long,
  val isFavorite: Boolean = false,
  val lastWatchedAt: Long = 0L,
  val sourceType: String = "M3U",
  val addonBaseUrl: String? = null,
  val addonMediaType: String? = null,
  val addonMetaId: String? = null,
  val providerTag: String? = null,
  val isHidden: Boolean = false,
  val description: String? = null,
)

@Entity(
  tableName = "epg_programs",
  indices = [Index("channelId"), Index("startTimeMs"), Index("endTimeMs")],
)
data class EpgProgramEntity(
  @PrimaryKey val id: String,
  val channelId: String,
  val channelNumber: Int,
  val title: String,
  val description: String,
  val category: String,
  val startTimeMs: Long,
  val endTimeMs: Long,
)
