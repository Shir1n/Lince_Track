package com.example.lince_track.data

import com.example.lince_track.data.remote.BloqueoApi
import com.example.lince_track.data.remote.dto.InformeDto
import com.example.lince_track.data.remote.dto.InformesServicioDto
import com.example.lince_track.data.remote.dto.ResumenInformeDto
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class InformeRepositoryTest {

    private val servicioReal = Servicio(
        id = "6001",
        titulo = "Saltos del Petrohué",
        origen = "Hotel",
        destino = "Petrohué",
        fecha = LocalDate.of(2026, 11, 20),
        horaInicio = LocalTime.of(8, 30),
        horaFin = LocalTime.of(12, 30),
        pasajeros = 4,
        nombresPasajeros = emptyList(),
        idiomaTour = "Español",
        liderGrupo = "Ana Pérez",
        fonoLider = "",
        notasGrupo = "",
        guia = "Alfredo",
        conductor = "Carlos",
        tarifa = 0,
        estado = EstadoServicio.ACEPTADO,
        reserva = "#RES-1"
    )

    private val servicioEjemplo = servicioReal.copy(id = "ej-1")

    @Test
    fun obtenerMapeaConsolidadoDeConductorYGuia() = runTest {
        val api = mockk<BloqueoApi>()
        coEvery { api.informes(6001L) } returns InformesServicioDto(
            referenciaReserva = "RES-1",
            puedeRedactar = true,
            conductor = InformeDto(
                id = 1L,
                referenciaReserva = "RES-1",
                servicioId = 6001L,
                rol = "CONDUCTOR",
                autorNombre = "Carlos",
                resultado = "CON_OBSERVACIONES",
                etiquetas = listOf("CLIMA_ADVERSO"),
                sucesos = "Lluvia fuerte",
                observaciones = "Revisar plumillas"
            ),
            guia = InformeDto(
                id = 2L,
                referenciaReserva = "RES-1",
                servicioId = 6002L,
                rol = "GUIA",
                autorNombre = "Alfredo",
                resultado = "SIN_NOVEDADES",
                etiquetas = emptyList(),
                sucesos = "Grupo puntual"
            )
        )

        val res = InformeRepository(api).obtener(servicioReal, tieneCheckOutLocal = true).getOrThrow()
        assertEquals("RES-1", res.referenciaReserva)
        assertTrue(res.puedeRedactar)
        assertEquals(2, res.cantidadAportes)
        assertEquals(Rol.CONDUCTOR, res.conductor?.rol)
        assertEquals(Rol.GUIA, res.guia?.rol)
        assertEquals(listOf(EtiquetaInforme.CLIMA_ADVERSO), res.conductor?.etiquetas)
    }

    @Test
    fun servicioDeEjemploDevuelveVacioYSinGuardarEnServidor() = runTest {
        val api = mockk<BloqueoApi>(relaxed = true)
        val repo = InformeRepository(api)

        val vacio = repo.obtener(servicioEjemplo, tieneCheckOutLocal = true).getOrThrow()
        assertEquals(0, vacio.cantidadAportes)
        assertTrue(vacio.puedeRedactar)

        val guardado = repo.guardar("ej-1", ResultadoViaje.SIN_NOVEDADES, emptyList(), "Ok", null, "Carlos")
        assertTrue(guardado.isFailure)
    }

    @Test
    fun guardarYResumenFuncionanConApi() = runTest {
        val api = mockk<BloqueoApi>()
        coEvery { api.guardarInforme(6001L, any()) } returns InformesServicioDto(
            referenciaReserva = "RES-1",
            puedeRedactar = true,
            conductor = InformeDto(
                id = 10L,
                referenciaReserva = "RES-1",
                servicioId = 6001L,
                rol = "CONDUCTOR",
                autorNombre = "Carlos",
                resultado = "SIN_NOVEDADES",
                sucesos = "Todo bien"
            )
        )
        coEvery { api.resumenInformes() } returns listOf(
            ResumenInformeDto("RES-1", 1, tieneConductor = true, tieneGuia = false),
            ResumenInformeDto(" ", 0, tieneConductor = false, tieneGuia = false)
        )

        val repo = InformeRepository(api)
        val actualizado = repo.guardar(
            "6001", ResultadoViaje.SIN_NOVEDADES, emptyList(), "Todo bien", null, "Carlos"
        ).getOrThrow()
        assertNotNull(actualizado.conductor)

        val resumen = repo.resumen().getOrThrow()
        assertEquals(1, resumen.size)
        assertEquals(1, resumen["RES-1"]?.total)
        assertTrue(resumen["RES-1"]?.tieneConductor == true)
    }
}
