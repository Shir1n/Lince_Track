package com.example.lince_track.ui

import com.example.lince_track.R
import com.example.lince_track.data.NecesidadPasajero
import com.example.lince_track.data.TipoNecesidad
import com.example.lince_track.data.remote.BloqueoApiException
import com.example.lince_track.ui.detalle.NecesidadesViewModel
import com.example.lince_track.util.UiText
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

/** Lambdas de prueba en vez de mocks: registran las llamadas y devuelven lo que diga cada test. */
@OptIn(ExperimentalCoroutinesApi::class)
class NecesidadesViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun preparar() = Dispatchers.setMain(dispatcher)

    @After
    fun limpiar() = Dispatchers.resetMain()

    private val alergia = NecesidadPasajero(1, "Pasajero 1", TipoNecesidad.ALERGIA, "Maní", null)
    private val silla = NecesidadPasajero(2, "Pasajero 2", TipoNecesidad.MOVILIDAD_REDUCIDA, "Silla de ruedas", null)

    private val cargas = mutableListOf<String>()
    private val enviadas = mutableListOf<List<Any>>()
    private val borradas = mutableListOf<Long>()
    private var respuestaLista: suspend () -> Result<List<NecesidadPasajero>> = { Result.success(listOf(alergia)) }
    private var respuestaRegistro: suspend () -> Result<NecesidadPasajero> = { Result.success(silla) }
    private var respuestaBorrado: suspend () -> Result<Unit> = { Result.success(Unit) }

    private fun vm() = NecesidadesViewModel(
        cargarNecesidades = { id -> cargas += id; respuestaLista() },
        guardarNecesidad = { id, pasajero, tipo, detalle -> enviadas += listOf(id, pasajero, tipo, detalle); respuestaRegistro() },
        borrarNecesidad = { id -> borradas += id; respuestaBorrado() }
    )

    private fun error(http: Int?, codigo: String? = null, requestId: String? = null, causa: Throwable? = null) =
        BloqueoApiException("no", http, codigo, requestId, causa)

    @Test
    fun cargaUnaVezPorServicioYReintentaSoloTrasUnError() = runTest(dispatcher) {
        val vm = vm()
        vm.cargar("5001")
        assertTrue(vm.estado.value.cargando)
        vm.cargar("5001")
        advanceUntilIdle()
        assertEquals(listOf(alergia), vm.estado.value.necesidades)
        assertFalse(vm.estado.value.cargando)
        vm.cargar("5001")
        advanceUntilIdle()
        assertEquals(listOf("5001"), cargas)

        respuestaLista = { Result.failure(error(503)) }
        vm.cargar("5002")
        advanceUntilIdle()
        assertEquals(UiText.StringResource(R.string.necesidad_error), vm.estado.value.error)

        respuestaLista = { Result.success(listOf(silla)) }
        vm.cargar("5002") // con error, volver a abrir el servicio sí vuelve a pedir
        advanceUntilIdle()
        assertEquals(listOf(silla), vm.estado.value.necesidades)
        assertNull(vm.estado.value.error)

        vm.reintentar()
        advanceUntilIdle()
        assertEquals(listOf("5001", "5002", "5002", "5002"), cargas)
    }

    @Test
    fun cadaErrorTieneSuTextoYElRequestId() = runTest(dispatcher) {
        val casos = listOf(
            error(403) to UiText.StringResource(R.string.necesidad_sin_permiso),
            error(null, causa = IOException("sin red")) to UiText.StringResource(R.string.error_sin_conexion_servidor),
            IllegalStateException("raro") to UiText.StringResource(R.string.necesidad_error),
            error(500, requestId = "r9") to UiText.StringResource(
                R.string.error_con_id, UiText.StringResource(R.string.necesidad_error), "r9"
            )
        )
        casos.forEachIndexed { i, (falla, esperado) ->
            respuestaLista = { Result.failure(falla) }
            val vm = vm()
            vm.cargar("servicio-$i")
            advanceUntilIdle()
            assertEquals(esperado, vm.estado.value.error)
        }
    }

    @Test
    fun registrarValidaAntesDeEnviar() = runTest(dispatcher) {
        val vm = vm()
        vm.registrar("Pasajero 1", TipoNecesidad.ALERGIA, "Maní") // sin servicio cargado no hace nada
        vm.cargar("5001")
        advanceUntilIdle()

        val casos = listOf(
            Triple(" ", TipoNecesidad.ALERGIA, "Maní") to R.string.necesidad_falta_pasajero,
            Triple("P", null, "Maní") to R.string.necesidad_falta_tipo,
            Triple("P", TipoNecesidad.ALERGIA, "  ") to R.string.necesidad_falta_detalle,
            Triple("P".repeat(81), TipoNecesidad.ALERGIA, "Maní") to R.string.necesidad_pasajero_largo,
            Triple("P", TipoNecesidad.ALERGIA, "D".repeat(201)) to R.string.necesidad_detalle_largo
        )
        for ((datos, texto) in casos) {
            vm.registrar(datos.first, datos.second, datos.third)
            assertEquals(UiText.StringResource(texto), vm.estado.value.errorFormulario)
        }
        vm.limpiarErrorFormulario()
        assertNull(vm.estado.value.errorFormulario)
        assertTrue(enviadas.isEmpty())
    }

    @Test
    fun registrarAgregaALaListaAvisaYNoSeRepiteMientrasGuarda() = runTest(dispatcher) {
        val respuesta = CompletableDeferred<Result<NecesidadPasajero>>()
        respuestaRegistro = { respuesta.await() }
        val vm = vm()
        vm.cargar("5001")
        advanceUntilIdle()

        vm.registrar("Pasajero 2", TipoNecesidad.MOVILIDAD_REDUCIDA, "Silla de ruedas")
        assertTrue(vm.estado.value.guardando)
        vm.registrar("Pasajero 2", TipoNecesidad.MOVILIDAD_REDUCIDA, "Silla de ruedas")
        respuesta.complete(Result.success(silla))
        advanceUntilIdle()

        val estado = vm.estado.value
        assertFalse(estado.guardando)
        assertEquals(listOf(alergia, silla), estado.necesidades)
        assertEquals(1, estado.guardadas)
        assertEquals(UiText.StringResource(R.string.necesidad_guardada), estado.mensaje)
        assertEquals(listOf(listOf<Any>("5001", "Pasajero 2", TipoNecesidad.MOVILIDAD_REDUCIDA, "Silla de ruedas")), enviadas)
        vm.limpiarMensaje()
        assertNull(vm.estado.value.mensaje)
    }

    @Test
    fun unRechazoDelBackendQuedaEnElFormulario() = runTest(dispatcher) {
        val vm = vm()
        vm.cargar("5006")
        advanceUntilIdle()

        respuestaRegistro = { Result.failure(error(422, "SERVICIO_PASADO")) }
        vm.registrar("P", TipoNecesidad.OTRO, "X")
        advanceUntilIdle()
        assertEquals(UiText.StringResource(R.string.necesidad_servicio_pasado), vm.estado.value.errorFormulario)
        assertEquals(0, vm.estado.value.guardadas)

        respuestaRegistro = { Result.failure(error(422, "SIN_RESERVA")) }
        vm.registrar("P", TipoNecesidad.OTRO, "X")
        advanceUntilIdle()
        assertEquals(UiText.StringResource(R.string.necesidad_sin_reserva), vm.estado.value.errorFormulario)
        assertFalse(vm.estado.value.guardando)
    }

    @Test
    fun eliminarLaQuitaDeLaListaOAvisaElError() = runTest(dispatcher) {
        respuestaLista = { Result.success(listOf(alergia, silla)) }
        val vm = vm()
        vm.cargar("5001")
        advanceUntilIdle()

        vm.eliminar(1)
        advanceUntilIdle()
        assertEquals(listOf(silla), vm.estado.value.necesidades)
        assertEquals(UiText.StringResource(R.string.necesidad_eliminada), vm.estado.value.mensaje)

        respuestaBorrado = { Result.failure(error(403)) }
        vm.eliminar(2)
        advanceUntilIdle()
        assertEquals(listOf(silla), vm.estado.value.necesidades)
        assertEquals(UiText.StringResource(R.string.necesidad_sin_permiso), vm.estado.value.mensaje)
        assertEquals(listOf(1L, 2L), borradas)
    }

    @Test
    fun seCreaSinArgumentos() {
        // Compose lo crea con viewModel(), que necesita el constructor sin argumentos.
        assertEquals(0, NecesidadesViewModel::class.java.getConstructor().parameterCount)
    }
}
