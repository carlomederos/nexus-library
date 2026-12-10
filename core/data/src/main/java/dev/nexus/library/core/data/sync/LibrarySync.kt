package dev.nexus.library.core.data.sync

import dev.nexus.library.core.database.dao.GameDao
import dev.nexus.library.core.database.entity.asEntity
import dev.nexus.library.core.model.Game
import dev.nexus.library.core.model.GameType
import dev.nexus.library.core.model.Platform
import dev.nexus.library.scanner.android.AppKind
import dev.nexus.library.scanner.android.InstalledApp
import dev.nexus.library.scanner.android.InstalledAppsScanner
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

data class SyncResult(val added: Int, val uninstalled: Int, val reinstalled: Int)

/**
 * Sincroniza la biblioteca con lo que hay instalado:
 * - juegos nuevos → se agregan,
 * - juegos desinstalados → se marcan como no instalados (no se borran: conservan su historial),
 * - juegos reinstalados → vuelven a aparecer.
 * Los juegos que el usuario ocultó siguen ocultos aunque se vuelvan a detectar.
 */
@Singleton
class LibrarySync @Inject constructor(
    private val scanner: InstalledAppsScanner,
    private val gameDao: GameDao,
) {
    private val mutex = Mutex()

    suspend fun syncInstalledApps(now: Long = System.currentTimeMillis()): SyncResult = mutex.withLock {
        val installed = scanner.scan()
        val installedPackages = installed.map { it.packageName }.toSet()
        val known = gameDao.nativePackages().toSet()

        val newGames = installed.filter { it.kind == AppKind.GAME && it.packageName !in known }
        gameDao.insertIfAbsent(newGames.map { it.toGame(now).asEntity() })

        val gone = known - installedPackages
        val back = known intersect installedPackages
        if (gone.isNotEmpty()) gameDao.setInstalled(gone.toList(), installed = false)
        if (back.isNotEmpty()) gameDao.setInstalled(back.toList(), installed = true)

        SyncResult(added = newGames.size, uninstalled = gone.size, reinstalled = back.size)
    }

    /** Apps instaladas que no están en la biblioteca visible (para “Agregar app”). */
    suspend fun appsNotInLibrary(visibleIds: Set<String>): List<InstalledApp> =
        scanner.scan().filter { it.kind != AppKind.EMULATOR && Game.nativeId(it.packageName) !in visibleIds }

    /** Agrega a mano una app como juego (o la vuelve a mostrar si estaba oculta). */
    suspend fun addManually(app: InstalledApp, now: Long = System.currentTimeMillis()) {
        val color = app.dominantColor ?: scanner.dominantColorOf(app.packageName)
        val game = app.toGame(now).copy(dominantColor = color)
        gameDao.insertIfAbsent(listOf(game.asEntity()))
        gameDao.setHidden(game.id, hidden = false)
    }
}

private fun InstalledApp.toGame(now: Long) = Game(
    id = Game.nativeId(packageName),
    title = label,
    type = GameType.NATIVE,
    platformId = Platform.ANDROID.id,
    packageName = packageName,
    dominantColor = dominantColor,
    addedAt = now,
)
