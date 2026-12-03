package com.example.lince_track.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class ReglasInformeTest {

    @Test
    fun validaSucesosYObservaciones() {
        assertTrue(ReglasInforme.validarSucesos("Viaje completado sin inconvenientes"))
        assertFalse(ReglasInforme.validarSucesos("   "))
        assertFalse(ReglasInforme.validarSucesos("a".repeat(1001)))

        assertTrue(ReglasInforme.validarObservaciones(""))
        assertTrue(ReglasInforme.validarObservaciones("a".repeat(500)))
        assertFalse(ReglasInforme.validarObservaciones("a".repeat(501)))
    }

    @Test
    fun habilitaTarjetaSoloPostCheckOutParaOperadoresYSiempreParaAdmin() {
        val ahora = System.currentTimeMillis()
        val enCurso = CheckinServicio(
            servicioId = "100",
            checkInEn = ahora,
            distanciaM = 12,
            gpsReal = true,
            checkOutEn = null
        )
        val terminado = CheckinServicio(
            servicioId = "100",
            checkInEn = ahora,
            distanciaM = 12,
            gpsReal = true,
            checkOutEn = ahora + 3600_000L
        )

        assertTrue(ReglasInforme.debeMostrarTarjeta(Rol.ADMINISTRADOR, null))
        assertFalse(ReglasInforme.debeMostrarTarjeta(Rol.CONDUCTOR, null))
        assertFalse(ReglasInforme.debeMostrarTarjeta(Rol.CONDUCTOR, enCurso))
        assertTrue(ReglasInforme.debeMostrarTarjeta(Rol.CONDUCTOR, terminado))
        assertFalse(ReglasInforme.debeMostrarTarjeta(Rol.GUIA, enCurso))
        assertTrue(ReglasInforme.debeMostrarTarjeta(Rol.GUIA, terminado))
    }

    @Test
    fun enumsConFallbackSeguro() {
        assertEquals(ResultadoViaje.CON_OBSERVACIONES, ResultadoViaje.desde("CON_OBSERVACIONES"))
        assertEquals(ResultadoViaje.SIN_NOVEDADES, ResultadoViaje.desde("DESCONOCIDO"))
        assertEquals(EtiquetaInforme.CLIMA_ADVERSO, EtiquetaInforme.desde("clima_adverso"))
        assertNull(EtiquetaInforme.desde("NO_EXISTE"))
    }
}
