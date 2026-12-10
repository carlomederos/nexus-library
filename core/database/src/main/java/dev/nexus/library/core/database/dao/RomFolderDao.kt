package dev.nexus.library.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import dev.nexus.library.core.database.entity.RomFolderEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RomFolderDao {
    @Query("SELECT * FROM rom_folders ORDER BY uri")
    fun observeAll(): Flow<List<RomFolderEntity>>

    @Query("SELECT * FROM rom_folders")
    suspend fun getAll(): List<RomFolderEntity>

    @Upsert
    suspend fun upsert(folder: RomFolderEntity)

    @Query("UPDATE rom_folders SET lastScanAt = :timestamp WHERE uri = :uri")
    suspend fun markScanned(uri: String, timestamp: Long)

    @Query("DELETE FROM rom_folders WHERE uri = :uri")
    suspend fun delete(uri: String)
}
