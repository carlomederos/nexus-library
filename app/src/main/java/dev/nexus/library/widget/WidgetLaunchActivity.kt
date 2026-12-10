package dev.nexus.library.widget

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import dev.nexus.library.MainActivity
import dev.nexus.library.core.data.repository.GameRepository
import dev.nexus.library.launcher.GameLauncher
import dev.nexus.library.launcher.LaunchResult
import dev.nexus.library.ui.common.userMessage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Pantalla invisible que abre un juego desde un widget. Android solo deja abrir otra app desde una actividad
 * visible, así que el widget pasa por aquí: lanza el juego (con su sesión de Booster) y se cierra.
 * Si no se puede (falta el emulador, etc.) abre Nexus con el aviso.
 */
@AndroidEntryPoint
class WidgetLaunchActivity : ComponentActivity() {

    @Inject lateinit var repository: GameRepository
    @Inject lateinit var launcher: GameLauncher

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getStringExtra(EXTRA_GAME_ID)
        lifecycleScope.launch {
            val game = id?.let { repository.observeGame(it).first() }
            val result = game?.let { launcher.launch(it) }
            if (result != LaunchResult.Launched) {
                result?.userMessage()?.let { Toast.makeText(this@WidgetLaunchActivity, it, Toast.LENGTH_LONG).show() }
                startActivity(Intent(this@WidgetLaunchActivity, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            finish()
        }
    }

    companion object {
        const val EXTRA_GAME_ID = "game_id"
    }
}
