package com.example.lince_track.ui.admin

import com.example.lince_track.R
import com.example.lince_track.data.EtiquetaInforme
import com.example.lince_track.data.InformeAporte
import com.example.lince_track.data.ResultadoViaje
import com.example.lince_track.data.Rol
import com.example.lince_track.util.UiText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class AdminInformesViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    private val lista = listOf(
        InformeAporte(
            id = 1L,
            referenciaReserva = "RES-1",
            servicioId = 6001L,
            rol = Rol.CONDUCTOR,
            autorNombre = "Carlos Morales",
            resultado = ResultadoViaje.CON_INCIDENTES,
            etiquetas = listOf(EtiquetaInforme.VEHICULO_MECANICA),
            sucesos = "Falla en sensor",
            observaciones = "Revisar taller",
            creadoEn = "",
            actualizadoEn = ""
        ),
        InformeAporte(
            id = 2L,
            referenciaReserva = "RES-1",
            servicioId = 6002L,
            rol = Rol.GUIA,
            autorNombre = "Alfredo Pizarro",
            resultado = ResultadoViaje.SIN_NOVEDADES,
            etiquetas = emptyList(),
            sucesos = "Todo bien con el grupo",
            observaciones = null,
            creadoEn = "",
            actualizadoEn = ""
        ),
        InformeAporte(
            id = 3L,
            referenciaReserva = "RES-2",
            servicioId = 6003L,
            rol = Rol.CONDUCTOR,
            autorNombre = "Carlos Morales",
            resultado = ResultadoViaje.CON_OBSERVACIONES,
            etiquetas = listOf(EtiquetaInforme.CLIMA_ADVERSO),
            sucesos = "Lluvia fuerte",
            observaciones = null,
            creadoEn = "",
            actualizadoEn = ""
        )
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun agrupaPorPersonaYPorViajeConFiltros() = runTest {
        val vm = AdminInformesViewModel(cargarTodos = { Result.success(lista) })
        vm.cargar()
        advanceUntilIdle()

        val e = vm.estado.value
        assertEquals(1, e.totalSinNovedades)
        assertEquals(1, e.totalObservaciones)
        assertEquals(1, e.totalIncidentes)

        // Por persona: Carlos primero (tiene incidentes y 2 informes), luego Alfredo (1 informe)
        assertEquals(2, e.personasFiltradas.size)
        assertEquals("Carlos Morales", e.personasFiltradas[0].nombre)
        assertEquals(2, e.personasFiltradas[0].total)
        assertEquals(1, e.personasFiltradas[0].conIncidentes)

        // Abrir historial de Carlos
        vm.abrirPersona(e.personasFiltradas[0].clave)
        assertNotNull(vm.estado.value.personaSeleccionada)
        assertEquals(2, vm.estado.value.personaSeleccionada?.informes?.size)

        // Filtrar solo guías
        vm.abrirPersona(null)
        vm.filtrarRol(Rol.GUIA)
        assertEquals(1, vm.estado.value.personasFiltradas.size)
        assertEquals("Alfredo Pizarro", vm.estado.value.personasFiltradas[0].nombre)

        // Cambiar a Por viaje y filtrar por incidentes
        vm.seleccionarPestana(PestanaAdminInformes.POR_VIAJE)
        assertNull(vm.estado.value.personaSeleccionada)
        assertEquals(2, vm.estado.value.viajesFiltrados.size)
        vm.filtrarResultado(ResultadoViaje.CON_INCIDENTES)
        assertEquals(1, vm.estado.value.viajesFiltrados.size)
        assertEquals("RES-1", vm.estado.value.viajesFiltrados[0].referenciaReserva)

        // Búsqueda por texto
        vm.filtrarResultado(null)
        vm.actualizarBusqueda("RES-2")
        assertEquals(1, vm.estado.value.viajesFiltrados.size)
    }

    @Test
    fun manejaErrorDeConexionAlCargar() = runTest {
        val vm = AdminInformesViewModel(cargarTodos = { Result.failure(IOException("sin red")) })
        vm.cargar()
        advanceUntilIdle()
        assertEquals(UiText.StringResource(R.string.api_sin_conexion), vm.estado.value.error)
    }
}
