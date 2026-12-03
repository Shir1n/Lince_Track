package com.example.lince_track.data

import com.example.lince_track.data.remote.dto.AsignacionDto
import com.example.lince_track.data.remote.dto.IdiomaDto
import com.example.lince_track.data.remote.dto.PaxDto
import com.example.lince_track.data.remote.dto.ReservaDto
import com.example.lince_track.data.servicios.ServicioMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime

/** Los datos de la API que antes no se usaban: idioma, adultos y niños, estado de la reserva y última actualización. */
class DatosApiMapperTest {

    @Test
    fun copiaLosDatosNuevosDeLaApi() {
        val servicio = ServicioMapper.aDominio(
            Datos.dto(3616).copy(
                idiomaRequerido = IdiomaDto(" en ", "Inglés"),
                pax = PaxDto(adultos = 4, ninos = 2, total = 6),
                reserva = ReservaDto("WHJB241333", "Smith Sophie x6", "RQ"),
                asignacion = AsignacionDto("RQ", "2026-10-13T14:04:14")
            )
        )!!
        assertEquals("EN", servicio.idiomaCodigo)
        assertEquals(4, servicio.adultos)
        assertEquals(2, servicio.ninos)
        assertEquals("RQ", servicio.estadoReserva)
        assertEquals(LocalDateTime.of(2026, 10, 13, 14, 4, 14), servicio.actualizadoApi)
    }

    @Test
    fun siFaltanOVienenMalQuedanVacios() {
        val servicio = ServicioMapper.aDominio(
            Datos.dto(3622).copy(idiomaRequerido = null, asignacion = AsignacionDto(null, "ayer"))
        )!!
        assertEquals("", servicio.idiomaCodigo)
        assertNull(servicio.actualizadoApi)
    }
}
