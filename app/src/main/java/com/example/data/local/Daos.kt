package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TvDao {

  @Query("SELECT * FROM playlists ORDER BY isBuiltIn DESC, lastSyncedAt DESC")
  fun observePlaylists(): Flow<List<PlaylistSourceEntity>>

  @Query("SELECT * FROM playlists")
  suspend fun getAllPlaylists(): List<PlaylistSourceEntity>

  @Query("SELECT * FROM playlists WHERE id = :playlistId LIMIT 1")
  suspend fun getPlaylistById(playlistId: Long): PlaylistSourceEntity?

  @Query("SELECT * FROM playlists WHERE manifestUrl = :url LIMIT 1")
  suspend fun getPlaylistByUrl(url: String): PlaylistSourceEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertPlaylist(playlist: PlaylistSourceEntity): Long

  @Query("DELETE FROM playlists WHERE id = :playlistId")
  suspend fun deletePlaylistById(playlistId: Long)

  @Query("UPDATE playlists SET isActive = :active WHERE id = :playlistId")
  suspend fun setPlaylistActive(playlistId: Long, active: Boolean)

  @Query(
    """
    SELECT c.* FROM channels c
    INNER JOIN playlists p ON c.playlistId = p.id
    WHERE p.isActive = 1 AND c.isHidden = 0
    ORDER BY c.number ASC, c.name ASC
    """
  )
  fun observeActiveChannels(): Flow<List<ChannelEntity>>

  @Query(
    """
    SELECT c.* FROM channels c
    INNER JOIN playlists p ON c.playlistId = p.id
    WHERE p.isActive = 1 AND c.isHidden = 0 AND c.isFavorite = 1
    ORDER BY c.number ASC, c.name ASC
    """
  )
  fun observeFavoriteChannels(): Flow<List<ChannelEntity>>

  @Query(
    """
    SELECT c.* FROM channels c
    INNER JOIN playlists p ON c.playlistId = p.id
    WHERE p.isActive = 1 AND c.isHidden = 0 AND c.lastWatchedAt > 0
    ORDER BY c.lastWatchedAt DESC
    LIMIT 16
    """
  )
  fun observeRecentlyWatched(): Flow<List<ChannelEntity>>

  @Query(
    """
    SELECT c.* FROM channels c
    INNER JOIN playlists p ON c.playlistId = p.id
    WHERE p.isActive = 1 AND c.isHidden = 1
    ORDER BY c.number ASC, c.name ASC
    """
  )
  fun observeHiddenChannels(): Flow<List<ChannelEntity>>

  @Query("SELECT id, isFavorite, lastWatchedAt, isHidden FROM channels WHERE playlistId = :playlistId")
  suspend fun getChannelUserStates(playlistId: Long): List<ChannelUserState>

  @Query("SELECT number FROM channels WHERE playlistId != :excludePlaylistId")
  suspend fun getUsedChannelNumbersExcluding(excludePlaylistId: Long): List<Int>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertChannels(channels: List<ChannelEntity>)

  @Query("DELETE FROM channels WHERE playlistId = :playlistId")
  suspend fun deleteChannelsForPlaylist(playlistId: Long)

  @Query("UPDATE channels SET isFavorite = :isFavorite WHERE id = :channelId")
  suspend fun setFavorite(channelId: String, isFavorite: Boolean)

  @Query("UPDATE channels SET isHidden = :isHidden WHERE id = :channelId")
  suspend fun setChannelHidden(channelId: String, isHidden: Boolean)

  @Query("UPDATE channels SET isHidden = 0")
  suspend fun unhideAllChannels()

  @Query("UPDATE channels SET lastWatchedAt = :timestampMs WHERE id = :channelId")
  suspend fun setLastWatched(channelId: String, timestampMs: Long)

  @Query("SELECT * FROM epg_programs ORDER BY channelNumber ASC, startTimeMs ASC")
  fun observeAllPrograms(): Flow<List<EpgProgramEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertPrograms(programs: List<EpgProgramEntity>)

  @Query("DELETE FROM epg_programs WHERE channelId IN (SELECT id FROM channels WHERE playlistId = :playlistId)")
  suspend fun deleteProgramsForPlaylist(playlistId: Long)

  @Query("DELETE FROM epg_programs")
  suspend fun deleteAllPrograms()

  @Transaction
  suspend fun replaceAllPrograms(programs: List<EpgProgramEntity>) {
    deleteAllPrograms()
    if (programs.isNotEmpty()) {
      programs.chunked(500).forEach { chunk -> insertPrograms(chunk) }
    }
  }

  @Transaction
  suspend fun replacePlaylistData(
    playlistId: Long,
    channels: List<ChannelEntity>,
    programs: List<EpgProgramEntity>,
  ) {
    deleteProgramsForPlaylist(playlistId)
    deleteChannelsForPlaylist(playlistId)
    if (channels.isNotEmpty()) {
      insertChannels(channels)
    }
    if (programs.isNotEmpty()) {
      insertPrograms(programs)
    }
  }
}

data class ChannelUserState(
  val id: String,
  val isFavorite: Boolean,
  val lastWatchedAt: Long,
  val isHidden: Boolean,
)
