package com.example.lince_track.ui.detalle

import com.example.lince_track.R
import com.example.lince_track.data.EstadoServicio
import com.example.lince_track.data.EtiquetaInforme
import com.example.lince_track.data.InformeAporte
import com.example.lince_track.data.InformesViaje
import com.example.lince_track.data.ResultadoViaje
import com.example.lince_track.data.Rol
import com.example.lince_track.data.Servicio
import com.example.lince_track.data.remote.BloqueoApiException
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
import java.time.LocalDate
import java.time.LocalTime

@OptIn(ExperimentalCoroutinesApi::class)
class InformeViajeViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    private val servicio = Servicio(
        id = "6001",
        titulo = "Petrohué",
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

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun cargaYGuardaInformeCorrectamente() = runTest {
        val vacio = InformesViaje("RES-1", puedeRedactar = true, conductor = null, guia = null)
        val conConductor = vacio.copy(
            conductor = InformeAporte(
                id = 1L,
                referenciaReserva = "RES-1",
                servicioId = 6001L,
                rol = Rol.CONDUCTOR,
                autorNombre = "Carlos",
                resultado = ResultadoViaje.CON_OBSERVACIONES,
                etiquetas = listOf(EtiquetaInforme.RETRASO_TRAFICO),
                sucesos = "Tráfico en costanera",
                observaciones = null,
                creadoEn = "",
                actualizadoEn = ""
            )
        )
        val vm = InformeViajeViewModel(
            cargarInformes = { _, _ -> Result.success(vacio) },
            enviarInforme = { _, _, _, _, _, _ -> Result.success(conConductor) }
        )

        vm.cargar(servicio, tieneCheckOutLocal = true)
        advanceUntilIdle()
        assertEquals(vacio, vm.estado.value.informes)

        vm.guardar(ResultadoViaje.CON_OBSERVACIONES, listOf(EtiquetaInforme.RETRASO_TRAFICO), "Tráfico en costanera", "", "Carlos")
        advanceUntilIdle()
        assertEquals(conConductor, vm.estado.value.informes)
        assertEquals(1, vm.estado.value.guardadas)
        assertEquals(UiText.StringResource(R.string.informe_guardado), vm.estado.value.mensaje)
        vm.limpiarMensaje()
        assertNull(vm.estado.value.mensaje)
    }

    @Test
    fun validaSucesosVaciosYLargoAntesDeLlamarApi() = runTest {
        val vm = InformeViajeViewModel(
            cargarInformes = { _, _ -> Result.success(InformesViaje("RES-1", true, null, null)) },
            enviarInforme = { _, _, _, _, _, _ -> error("No debería llamarse") }
        )
        vm.cargar(servicio, true)
        advanceUntilIdle()

        vm.guardar(ResultadoViaje.SIN_NOVEDADES, emptyList(), "   ", "", "Carlos")
        assertEquals(UiText.StringResource(R.string.informe_error_sucesos_vacio), vm.estado.value.errorFormulario)

        vm.guardar(ResultadoViaje.SIN_NOVEDADES, emptyList(), "a".repeat(1001), "", "Carlos")
        assertEquals(UiText.StringResource(R.string.informe_error_sucesos_largo), vm.estado.value.errorFormulario)

        vm.guardar(ResultadoViaje.SIN_NOVEDADES, emptyList(), "Bien", "b".repeat(501), "Carlos")
        assertEquals(UiText.StringResource(R.string.informe_error_obs_largo), vm.estado.value.errorFormulario)

        vm.limpiarErrorFormulario()
        assertNull(vm.estado.value.errorFormulario)
    }

    @Test
    fun manejaErroresDeRedYCheckoutPendiente() = runTest {
        val vmErrorCarga = InformeViajeViewModel(
            cargarInformes = { _, _ -> Result.failure(IOException("offline")) },
            enviarInforme = { _, _, _, _, _, _ -> Result.failure(IOException("offline")) }
        )
        vmErrorCarga.cargar(servicio, true)
        advanceUntilIdle()
        assertEquals(UiText.StringResource(R.string.api_sin_conexion), vmErrorCarga.estado.value.error)

        val vmErrorCheckout = InformeViajeViewModel(
            cargarInformes = { _, _ -> Result.success(InformesViaje("RES-1", true, null, null)) },
            enviarInforme = { _, _, _, _, _, _ ->
                Result.failure(BloqueoApiException("Falta check-out", codigoHttp = 409, codigoApi = "CHECKOUT_PENDIENTE"))
            }
        )
        vmErrorCheckout.cargar(servicio, true)
        advanceUntilIdle()
        vmErrorCheckout.guardar(ResultadoViaje.SIN_NOVEDADES, emptyList(), "Viaje ok", "", "Carlos")
        advanceUntilIdle()
        assertNotNull(vmErrorCheckout.estado.value.errorFormulario)
        assertEquals(UiText.StringResource(R.string.informe_error_checkout), vmErrorCheckout.estado.value.errorFormulario)
    }
}
