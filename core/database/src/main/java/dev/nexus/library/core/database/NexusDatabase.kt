package dev.nexus.library.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import dev.nexus.library.core.database.dao.GameDao
import dev.nexus.library.core.database.entity.GameEntity
import dev.nexus.library.core.database.entity.PlaySessionEntity
import dev.nexus.library.core.database.entity.RomFolderEntity

@Database(
    entities = [GameEntity::class, PlaySessionEntity::class, RomFolderEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class NexusDatabase : RoomDatabase() {
    abstract fun gameDao(): GameDao
}
