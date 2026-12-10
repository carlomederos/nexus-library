package dev.nexus.library.core.database

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import dev.nexus.library.core.database.dao.GameDao
import dev.nexus.library.core.database.dao.RomFolderDao
import dev.nexus.library.core.database.entity.GameEntity
import dev.nexus.library.core.database.entity.PlaySessionEntity
import dev.nexus.library.core.database.entity.RomFolderEntity

@Database(
    entities = [GameEntity::class, PlaySessionEntity::class, RomFolderEntity::class],
    version = 3,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3)],
)
abstract class NexusDatabase : RoomDatabase() {
    abstract fun gameDao(): GameDao
    abstract fun romFolderDao(): RomFolderDao
}
