package dev.nexus.library.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Carpeta de ROMs elegida con el Storage Access Framework (URI con permiso persistente). */
@Entity(tableName = "rom_folders")
data class RomFolderEntity(
    @PrimaryKey val uri: String,
    val platformId: String?,
    val lastScanAt: Long?,
)
