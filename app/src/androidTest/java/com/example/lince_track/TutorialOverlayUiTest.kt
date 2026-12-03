package com.example.lince_track

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.example.lince_track.data.Rol
import com.example.lince_track.ui.theme.Lince_TrackTheme
import com.example.lince_track.ui.tutorial.TutorialController
import com.example.lince_track.ui.tutorial.TutorialOverlay
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class TutorialOverlayUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun texto(id: Int, vararg args: Any): String =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(id, *args)

    @After
    fun limpiar() {
        TutorialController.terminar()
    }

    @Test
    fun recorreTodosLosPasosYTermina() {
        var completado = false
        TutorialController.iniciar(Rol.CONDUCTOR)
        val total = TutorialController.pasos.size

        composeRule.setContent {
            Lince_TrackTheme {
                TutorialOverlay(onCompletado = { completado = true })
            }
        }

        composeRule.onNodeWithText(texto(R.string.tutorial_inicio_titulo)).assertExists()
        repeat(total - 1) {
            composeRule.onNodeWithText(texto(R.string.tutorial_siguiente)).performClick()
        }
        composeRule.onNodeWithText(texto(R.string.tutorial_nav_titulo)).assertExists()
        composeRule.onNodeWithText(texto(R.string.tutorial_listo)).performClick()

        composeRule.runOnIdle {
            assertTrue(completado)
            assertTrue(!TutorialController.visible)
        }
    }
}
