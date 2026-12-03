package com.example.lince_track.ui

import com.example.lince_track.data.Rol
import com.example.lince_track.ui.tutorial.TutorialController
import com.example.lince_track.ui.tutorial.TutorialPantalla
import com.example.lince_track.ui.tutorial.TutorialPasos
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TutorialTest {

    @After
    fun limpiar() {
        TutorialController.terminar()
    }

    @Test
    fun conductorRecorreLaPantallaPrincipal() {
        val pasos = TutorialPasos.para(Rol.CONDUCTOR, TutorialPantalla.SERVICIOS)

        assertEquals(TutorialPasos.SERVICIOS_TOP_BAR, pasos.first().id)
        assertEquals(TutorialPasos.NAV, pasos.last().id)
        assertTrue(pasos.any { it.id == TutorialPasos.SERVICIOS_RESUMEN })
        assertTrue(pasos.any { it.id == TutorialPasos.SERVICIOS_TERMINADOS })
        assertTrue(pasos.any { it.id == TutorialPasos.SERVICIOS_HOY })
        assertTrue(pasos.any { it.id == TutorialPasos.SERVICIOS_ACCIONES })
    }

    @Test
    fun guiaTieneSuPropioRecorrido() {
        val pasos = TutorialPasos.para(Rol.GUIA, TutorialPantalla.GUIA_ASIGNACIONES)

        assertEquals(TutorialPasos.GUIA_TOP_BAR, pasos.first().id)
        assertEquals(TutorialPasos.NAV, pasos.last().id)
        assertTrue(pasos.any { it.id == TutorialPasos.GUIA_HOY })
        assertTrue(pasos.any { it.id == TutorialPasos.GUIA_ACCIONES })
        assertTrue(pasos.none { it.id == TutorialPasos.ADMIN_FECHA })
    }

    @Test
    fun administradorRecorreElPanel() {
        val pasos = TutorialPasos.para(Rol.ADMINISTRADOR, TutorialPantalla.ADMIN_PANEL)

        assertEquals(TutorialPasos.ADMIN_TOP_BAR, pasos.first().id)
        assertEquals(TutorialPasos.NAV, pasos.last().id)
        assertTrue(pasos.any { it.id == TutorialPasos.ADMIN_FECHA })
        assertTrue(pasos.any { it.id == TutorialPasos.ADMIN_TOTALES })
        assertTrue(pasos.any { it.id == TutorialPasos.ADMIN_FILTROS })
        assertTrue(pasos.none { it.id == TutorialPasos.SERVICIOS_RESUMEN })
    }

    @Test
    fun cadaPantallaTieneUnRecorridoCorto() {
        listOf(Rol.CONDUCTOR, Rol.GUIA, Rol.ADMINISTRADOR).forEach { rol ->
            TutorialPantalla.entries.forEach { pantalla ->
                val pasos = TutorialPasos.para(rol, pantalla)
                assertTrue("Sin pasos para $pantalla ($rol)", pasos.isNotEmpty())
                assertTrue("Recorrido demasiado largo para $pantalla ($rol)", pasos.size <= 6)
                assertEquals("IDs repetidos en $pantalla ($rol)", pasos.size, pasos.map { it.id }.distinct().size)
            }
        }
    }

    @Test
    fun cadaRolTienePantallaPrincipalCorrecta() {
        assertEquals(TutorialPantalla.SERVICIOS, TutorialPantalla.principal(Rol.CONDUCTOR))
        assertEquals(TutorialPantalla.GUIA_ASIGNACIONES, TutorialPantalla.principal(Rol.GUIA))
        assertEquals(TutorialPantalla.ADMIN_PANEL, TutorialPantalla.principal(Rol.ADMINISTRADOR))
        assertEquals(TutorialPantalla.SERVICIOS, TutorialPantalla.principal(null))
    }

    @Test
    fun elCalendarioTieneSuPropioRecorrido() {
        val pasos = TutorialPasos.para(Rol.CONDUCTOR, TutorialPantalla.CALENDARIO)

        assertEquals(TutorialPasos.CALENDARIO_TOP_BAR, pasos.first().id)
        assertEquals(TutorialPasos.CALENDARIO_DIA, pasos.last().id)
        assertTrue(pasos.none { it.id == TutorialPasos.NAV })
    }

    @Test
    fun elPerfilTieneSuPropioRecorrido() {
        val pasos = TutorialPasos.para(Rol.CONDUCTOR, TutorialPantalla.PERFIL)

        assertEquals(TutorialPasos.PERFIL_TOP_BAR, pasos.first().id)
        assertEquals(TutorialPasos.PERFIL_CERRAR, pasos.last().id)
        assertTrue(pasos.any { it.id == TutorialPasos.PERFIL_CABECERA })
        assertTrue(pasos.any { it.id == TutorialPasos.PERFIL_AJUSTES })
    }

    @Test
    fun elPerfilAdminTieneSuPropioRecorrido() {
        val pasos = TutorialPasos.para(Rol.ADMINISTRADOR, TutorialPantalla.ADMIN_PERFIL)

        assertEquals(TutorialPasos.ADMIN_PERFIL_TOP_BAR, pasos.first().id)
        assertEquals(TutorialPasos.ADMIN_PERFIL_AJUSTES, pasos.last().id)
        assertTrue(pasos.any { it.id == TutorialPasos.ADMIN_PERFIL_OPERACION })
    }

    @Test
    fun sinRolUsaElRecorridoDeConductor() {
        val pasos = TutorialPasos.para(null)

        assertEquals(TutorialPasos.para(Rol.CONDUCTOR).map { it.id }, pasos.map { it.id })
    }

    @Test
    fun elControladorAvanzaYTermina() {
        TutorialController.iniciar(Rol.CONDUCTOR, TutorialPantalla.CALENDARIO)

        assertTrue(TutorialController.visible)
        assertEquals(TutorialPantalla.CALENDARIO, TutorialController.pantalla)
        assertEquals(0, TutorialController.indice)
        val total = TutorialController.pasos.size
        assertTrue(total > 1)

        TutorialController.siguiente()
        assertEquals(1, TutorialController.indice)

        TutorialController.anterior()
        assertEquals(0, TutorialController.indice)

        repeat(total - 1) { TutorialController.siguiente() }
        assertEquals(total - 1, TutorialController.indice)

        TutorialController.siguiente()
        assertFalse(TutorialController.visible)
        assertNull(TutorialController.pasoActual)
        assertNull(TutorialController.pantalla)
    }
}
