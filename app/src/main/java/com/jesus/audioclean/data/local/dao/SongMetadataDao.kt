package com.jesus.audioclean.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.jesus.audioclean.data.local.entity.SongMetadataEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SongMetadataDao {

    @Query("SELECT * FROM song_metadata WHERE path = :path")
    suspend fun getByPath(path: String): SongMetadataEntity?

    @Query("SELECT * FROM song_metadata")
    fun getAllFlow(): Flow<List<SongMetadataEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: SongMetadataEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(entities: List<SongMetadataEntity>)

    @Query("UPDATE song_metadata SET isFavorite = :isFavorite WHERE path = :path")
    suspend fun setFavorite(path: String, isFavorite: Boolean)

    @Query("UPDATE song_metadata SET playCount = playCount + 1 WHERE path = :path")
    suspend fun incrementPlayCount(path: String)

    @Query("UPDATE song_metadata SET titleOverride = :title WHERE path = :path")
    suspend fun setTitleOverride(path: String, title: String?)

    @Query("UPDATE song_metadata SET genreOverride = :genre WHERE path = :path")
    suspend fun setGenreOverride(path: String, genre: String?)

    @Query("DELETE FROM song_metadata WHERE path = :path")
    suspend fun deleteByPath(path: String)

    /** Borra metadatos de archivos que ya no están en la biblioteca escaneada. */
    @Query("DELETE FROM song_metadata WHERE path NOT IN (:paths)")
    suspend fun deleteNotIn(paths: List<String>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(entity: SongMetadataEntity)
}
