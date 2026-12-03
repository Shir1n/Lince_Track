package com.example.lince_track.data

import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReglasTopeTest {

    private val dia = LocalDate.of(2026, 12, 3)

    private fun servicio(
        id: Long,
        inicio: String,
        fin: String,
        estado: EstadoServicio = EstadoServicio.PENDIENTE,
        fecha: LocalDate = dia,
        diaCompleto: Boolean = false
    ) = Datos.servicio(id).copy(
        fecha = fecha,
        horaInicio = LocalTime.parse(inicio),
        horaFin = LocalTime.parse(fin),
        estado = estado,
        diaCompleto = diaCompleto
    )

    private val aceptado = servicio(1, "07:30", "11:30", EstadoServicio.ACEPTADO)

    @Test
    fun losHorariosQueSeCruzanOSeTocanSonTope() {
        assertTrue(ReglasTope.seCruzan(aceptado, servicio(2, "10:30", "14:30")))
        assertTrue(ReglasTope.seCruzan(aceptado, servicio(2, "11:30", "12:30")))
        // En los dos sentidos: uno que termina justo cuando empieza el aceptado.
        assertTrue(ReglasTope.seCruzan(aceptado, servicio(2, "06:30", "07:30")))
        assertFalse(ReglasTope.seCruzan(aceptado, servicio(2, "11:31", "12:30")))
        assertFalse(ReglasTope.seCruzan(aceptado, servicio(2, "12:30", "16:30")))
    }

    @Test
    fun elDiaCompletoBloqueaSoloEseDia() {
        val chiloe = servicio(1, "07:30", "11:30", EstadoServicio.ACEPTADO, diaCompleto = true)
        assertTrue(ReglasTope.seCruzan(chiloe, servicio(2, "21:15", "22:15")))
        assertFalse(ReglasTope.seCruzan(chiloe, servicio(2, "07:30", "11:30", fecha = dia.plusDays(1))))
    }

    @Test
    fun unTerminoPasadaLaMedianocheOcupaHastaElFinalDelDia() {
        val nocturno = servicio(1, "23:30", "00:30", EstadoServicio.ACEPTADO)
        assertTrue(ReglasTope.seCruzan(nocturno, servicio(2, "23:45", "23:59")))
        assertFalse(ReglasTope.seCruzan(nocturno, servicio(2, "10:00", "11:00")))
    }

    @Test
    fun soloBloqueaLoAceptadoYSoloMarcaLoPendiente() {
        val pendiente = servicio(2, "10:30", "14:30")
        val rechazado = servicio(3, "10:30", "14:30", EstadoServicio.RECHAZADO)
        assertEquals("1", ReglasTope.conQue(pendiente, listOf(aceptado))?.id)
        assertNull(ReglasTope.conQue(pendiente, listOf(rechazado, aceptado.copy(estado = EstadoServicio.PENDIENTE))))
        assertNull(ReglasTope.conQue(pendiente, listOf(aceptado.copy(cancelado = true))))

        val marcados = ReglasTope.marcar(listOf(aceptado, pendiente, rechazado), listOf(aceptado))
        assertEquals(listOf(null, "1", null), marcados.map { it.topeCon?.id })
    }
}
