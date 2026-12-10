package dev.nexus.library.core.designsystem

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.requestFocus
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.nexus.library.core.designsystem.component.GameCard
import dev.nexus.library.core.designsystem.theme.NexusTheme
import dev.nexus.library.core.model.Game
import dev.nexus.library.core.model.GameType
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GameCardTest {
    @get:Rule val compose = createComposeRule()

    @After fun restoreTouchMode() = InstrumentationRegistry.getInstrumentation().setInTouchMode(true)

    private val rom = Game(id = "rom:1", title = "Aventura Galáctica", type = GameType.ROM, platformId = "snes")

    @Test fun showsTitleAndPlatformBadge() {
        compose.setContent { NexusTheme { GameCard(game = rom, onClick = {}) } }
        compose.onNodeWithText("Aventura Galáctica").assertIsDisplayed()
        compose.onNodeWithText("SNES").assertIsDisplayed()
    }

    @Test fun titleCanBeHidden() {
        compose.setContent { NexusTheme { GameCard(game = rom, onClick = {}, showTitle = false) } }
        compose.onNodeWithText("Aventura Galáctica").assertDoesNotExist()
    }

    @Test fun clickAndFocusAreReported() {
        // Con un mando, Android sale del modo táctil y los elementos clicables pasan a ser enfocables.
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
        var clicks = 0
        var focused: Game? = null
        compose.setContent {
            NexusTheme { GameCard(game = rom, onClick = { clicks++ }, onFocused = { focused = it }) }
        }
        compose.onNode(hasClickAction()).performClick()
        assertEquals(1, clicks)
        // Lo que hace el D-pad: mover el foco a la carátula.
        compose.onNode(hasClickAction()).requestFocus()
        compose.waitForIdle()
        assertEquals(rom, focused)
    }
}
