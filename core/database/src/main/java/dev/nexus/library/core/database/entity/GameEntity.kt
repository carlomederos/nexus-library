package dev.nexus.library.core.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import dev.nexus.library.core.model.Game
import dev.nexus.library.core.model.GameType

@Entity(
    tableName = "games",
    indices = [Index("platformId"), Index("lastPlayedAt")],
)
data class GameEntity(
    @PrimaryKey val id: String,
    val title: String,
    val type: GameType,
    val platformId: String,
    val packageName: String?,
    val romUri: String?,
    val romCrc32: String?,
    val emulatorOverrideId: String?,
    val coverUrl: String?,
    val heroUrl: String?,
    val logoUrl: String?,
    val iconUrl: String?,
    val coverLocalPath: String?,
    val dominantColor: Int?,
    val description: String?,
    val developer: String?,
    val releaseYear: Int?,
    val genres: String?,
    val isFavorite: Boolean,
    val isHidden: Boolean,
    val addedAt: Long,
    val lastPlayedAt: Long?,
    val totalPlayTimeMs: Long,
    val boosterProfileId: String?,
)

fun GameEntity.asModel() = Game(
    id = id,
    title = title,
    type = type,
    platformId = platformId,
    packageName = packageName,
    romUri = romUri,
    coverUrl = coverLocalPath ?: coverUrl,
    heroUrl = heroUrl,
    logoUrl = logoUrl,
    dominantColor = dominantColor,
    isFavorite = isFavorite,
    isHidden = isHidden,
    addedAt = addedAt,
    lastPlayedAt = lastPlayedAt,
    totalPlayTimeMs = totalPlayTimeMs,
)

fun Game.asEntity() = GameEntity(
    id = id,
    title = title,
    type = type,
    platformId = platformId,
    packageName = packageName,
    romUri = romUri,
    romCrc32 = null,
    emulatorOverrideId = null,
    coverUrl = coverUrl,
    heroUrl = heroUrl,
    logoUrl = logoUrl,
    iconUrl = null,
    coverLocalPath = null,
    dominantColor = dominantColor,
    description = null,
    developer = null,
    releaseYear = null,
    genres = null,
    isFavorite = isFavorite,
    isHidden = isHidden,
    addedAt = addedAt,
    lastPlayedAt = lastPlayedAt,
    totalPlayTimeMs = totalPlayTimeMs,
    boosterProfileId = null,
)
