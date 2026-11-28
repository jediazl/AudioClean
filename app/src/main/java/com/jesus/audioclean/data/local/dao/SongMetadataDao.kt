package com.jesus.audioclean.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.jesus.audioclean.data.local.entity.SongMetadataEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SongMetadataDao {

    @Query("SELECT * FROM song_metadata WHERE path = :path")
    suspend fun getByPath(path: String): SongMetadataEntity?

    @Query("SELECT * FROM song_metadata")
    fun getAllFlow(): Flow<List<SongMetadataEntity>>

    @Query("SELECT * FROM song_metadata WHERE path IN (:paths)")
    suspend fun getByPaths(paths: List<String>): List<SongMetadataEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: SongMetadataEntity)

    @Update
    suspend fun update(entity: SongMetadataEntity)

    @Query("UPDATE song_metadata SET isFavorite = :isFavorite WHERE path = :path")
    suspend fun setFavorite(path: String, isFavorite: Boolean)

    @Query("UPDATE song_metadata SET playCount = playCount + 1 WHERE path = :path")
    suspend fun incrementPlayCount(path: String)

    @Query("SELECT playCount FROM song_metadata WHERE path = :path")
    suspend fun getPlayCount(path: String): Int?

    @Query("DELETE FROM song_metadata WHERE path = :path")
    suspend fun deleteByPath(path: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(entity: SongMetadataEntity)

    @Query("UPDATE song_metadata SET playCount = :count WHERE path = :path")
    suspend fun setPlayCount(path: String, count: Int)
}
