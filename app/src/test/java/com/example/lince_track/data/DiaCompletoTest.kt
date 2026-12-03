package com.example.lince_track.data

import com.example.lince_track.data.servicios.ServicioMapper
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiaCompletoTest {

    private fun servicio(descripcion: String) =
        ServicioMapper.aDominio(Datos.dto(1).copy(descripcion = descripcion))!!

    @Test
    fun reconoceLosToursDeDiaCompleto() {
        assertTrue(servicio("Excursión Chiloé (día completo)").diaCompleto)
        assertTrue(servicio("Servicio guiado DÍA COMPLETO (Inglés)").diaCompleto)
        assertTrue(servicio("Chiloé full day").diaCompleto)
    }

    @Test
    fun losDemasConservanSuHoraDeTermino() {
        assertFalse(servicio("Servicio guiado medio día (Inglés)").diaCompleto)
        assertFalse(servicio("Tour Frutillar y Lago Llanquihue, sin guía").diaCompleto)
    }
}
