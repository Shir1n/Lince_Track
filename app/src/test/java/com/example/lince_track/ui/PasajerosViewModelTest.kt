package com.example.lince_track.ui

import com.example.lince_track.R
import com.example.lince_track.data.Datos
import com.example.lince_track.data.ListaPasajeros
import com.example.lince_track.data.NecesidadPasajero
import com.example.lince_track.data.PasajeroReserva
import com.example.lince_track.data.TipoNecesidad
import com.example.lince_track.data.TipoPasajero
import com.example.lince_track.data.remote.BloqueoApiException
import com.example.lince_track.ui.detalle.PasajerosViewModel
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

/** Lambdas de prueba en vez de mocks: registran las llamadas y devuelven lo que diga cada test. */
@OptIn(ExperimentalCoroutinesApi::class)
class PasajerosViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun preparar() = Dispatchers.setMain(dispatcher)

    @After
    fun limpiar() = Dispatchers.resetMain()

    private val servicio = Datos.servicio(5001)
    private val ana = PasajeroReserva(10, "Ana", TipoPasajero.ADULTO)
    private val lista = ListaPasajeros(adultos = 2, ninos = 1, total = 3, pasajeros = listOf(ana), puedeMarcar = true)
    private val alergia = NecesidadPasajero(7, "Ana", TipoNecesidad.ALERGIA, "Maní", null, 10)

    private var cargas = 0
    private val llamadas = mutableListOf<List<Any?>>()
    private var respuestaLista: suspend () -> Result<ListaPasajeros> = { Result.success(lista) }
    private var respuestaGuardar: suspend () -> Result<PasajeroReserva> = { Result.success(ana) }
    private var respuestaUnit: suspend () -> Result<Unit> = { Result.success(Unit) }
    private var respuestaMarcar: suspend () -> Result<ListaPasajeros> = {
        Result.success(lista.copy(pasajeros = listOf(ana.copy(subio = true))))
    }

    private fun vm() = PasajerosViewModel(
        cargarLista = { cargas++; respuestaLista() },
        agregarPasajero = { id, nombre, tipo, nota -> llamadas += listOf("agregar", id, nombre, tipo, nota); respuestaGuardar() },
        actualizarPasajero = { id, nombre, tipo, nota -> llamadas += listOf("actualizar", id, nombre, tipo, nota); respuestaGuardar() },
        borrarPasajero = { id -> llamadas += listOf("borrarPasajero", id); respuestaUnit() },
        enviarAsistencia = { id, pasajeroId, subio -> llamadas += listOf("marcar", id, pasajeroId, subio); respuestaMarcar() },
        guardarNecesidad = { id, pasajero, tipo, detalle, pasajeroId ->
            llamadas += listOf("necesidad", id, pasajero, tipo, detalle, pasajeroId); Result.success(alergia)
        },
        borrarNecesidad = { id -> llamadas += listOf("borrarNecesidad", id); respuestaUnit() }
    )

    private fun error(http: Int?, codigo: String? = null, requestId: String? = null, causa: Throwable? = null) =
        BloqueoApiException("no", http, codigo, requestId, causa)

    @Test
    fun cargaUnaVezPorServicioYReintentaTrasUnError() = runTest(dispatcher) {
        respuestaLista = { Result.failure(error(503)) }
        val vm = vm()
        vm.cargar(servicio)
        assertTrue(vm.estado.value.cargando)
        advanceUntilIdle()
        assertEquals(UiText.StringResource(R.string.pasajero_error), vm.estado.value.error)

        respuestaLista = { Result.success(lista) }
        vm.reintentar()
        advanceUntilIdle()
        assertEquals(lista, vm.estado.value.lista)
        assertNull(vm.estado.value.error)
        vm.cargar(servicio)
        advanceUntilIdle()
        assertEquals(2, cargas)
    }

    @Test
    fun agregarValidaGuardaYRecargaLaLista() = runTest(dispatcher) {
        val vm = vm()
        vm.cargar(servicio)
        advanceUntilIdle()

        vm.guardarPasajero(null, "  ", TipoPasajero.ADULTO, "")
        assertEquals(UiText.StringResource(R.string.pasajero_falta_nombre), vm.estado.value.errorFormulario)
        vm.guardarPasajero(null, "x".repeat(81), TipoPasajero.ADULTO, "")
        assertEquals(UiText.StringResource(R.string.pasajero_nombre_largo), vm.estado.value.errorFormulario)
        vm.guardarPasajero(null, "Beto", TipoPasajero.ADULTO, "n".repeat(201))
        assertEquals(UiText.StringResource(R.string.pasajero_nota_larga), vm.estado.value.errorFormulario)
        assertTrue(llamadas.isEmpty())

        vm.guardarPasajero(null, "Beto", TipoPasajero.ADULTO, "  ")
        assertTrue(vm.estado.value.guardando)
        advanceUntilIdle()
        assertEquals(listOf("agregar", servicio.id, "Beto", TipoPasajero.ADULTO, null), llamadas.single())
        assertEquals(1, vm.estado.value.guardadas)
        assertEquals(UiText.StringResource(R.string.pasajero_agregado), vm.estado.value.mensaje)
        assertEquals(2, cargas)

        vm.guardarPasajero(10, "Ana", TipoPasajero.ADULTO, "Coche")
        advanceUntilIdle()
        assertEquals(listOf("actualizar", 10L, "Ana", TipoPasajero.ADULTO, "Coche"), llamadas.last())
        assertEquals(UiText.StringResource(R.string.pasajero_actualizado), vm.estado.value.mensaje)
    }

    @Test
    fun losRechazosDelBackendQuedanEnElFormulario() = runTest(dispatcher) {
        val vm = vm()
        vm.cargar(servicio)
        advanceUntilIdle()
        val casos = listOf(
            error(409, "SIN_CUPO") to R.string.pasajero_sin_cupo,
            error(409, "LISTA_DE_LA_API") to R.string.pasajero_lista_api,
            error(422, "SERVICIO_PASADO") to R.string.pasajero_servicio_pasado,
            error(422, "SIN_RESERVA") to R.string.necesidad_sin_reserva,
            error(403) to R.string.pasajero_sin_permiso,
            error(null, causa = IOException("sin red")) to R.string.error_sin_conexion_servidor
        )
        casos.forEach { (e, texto) ->
            respuestaGuardar = { Result.failure(e) }
            vm.guardarPasajero(null, "Beto", TipoPasajero.ADULTO, "")
            advanceUntilIdle()
            assertEquals(UiText.StringResource(texto), vm.estado.value.errorFormulario)
            assertFalse(vm.estado.value.guardando)
        }
        respuestaGuardar = { Result.failure(error(500, requestId = "abc")) }
        vm.guardarPasajero(null, "Beto", TipoPasajero.ADULTO, "")
        advanceUntilIdle()
        assertEquals(
            UiText.StringResource(R.string.error_con_id, UiText.StringResource(R.string.pasajero_error), "abc"),
            vm.estado.value.errorFormulario
        )
        vm.limpiarErrorFormulario()
        assertNull(vm.estado.value.errorFormulario)
        assertEquals(0, vm.estado.value.guardadas)
    }

    @Test
    fun laNecesidadSeAsociaAlPasajero() = runTest(dispatcher) {
        val vm = vm()
        vm.cargar(servicio)
        advanceUntilIdle()
        vm.registrarNecesidad(ana, null, "Maní")
        assertEquals(UiText.StringResource(R.string.necesidad_falta_tipo), vm.estado.value.errorFormulario)
        vm.registrarNecesidad(ana, TipoNecesidad.ALERGIA, " ")
        assertEquals(UiText.StringResource(R.string.necesidad_falta_detalle), vm.estado.value.errorFormulario)
        vm.registrarNecesidad(ana, TipoNecesidad.ALERGIA, "d".repeat(201))
        assertEquals(UiText.StringResource(R.string.necesidad_detalle_largo), vm.estado.value.errorFormulario)

        vm.registrarNecesidad(ana, TipoNecesidad.ALERGIA, "Maní")
        advanceUntilIdle()
        assertEquals(listOf("necesidad", servicio.id, "Ana", TipoNecesidad.ALERGIA, "Maní", 10L), llamadas.single())
        assertEquals(UiText.StringResource(R.string.necesidad_guardada), vm.estado.value.mensaje)
    }

    @Test
    fun borrarAvisaYRecarga() = runTest(dispatcher) {
        val vm = vm()
        vm.cargar(servicio)
        advanceUntilIdle()
        vm.eliminarPasajero(10)
        advanceUntilIdle()
        assertEquals(UiText.StringResource(R.string.pasajero_eliminado), vm.estado.value.mensaje)
        vm.limpiarMensaje()
        vm.eliminarNecesidad(7)
        advanceUntilIdle()
        assertEquals(UiText.StringResource(R.string.necesidad_eliminada), vm.estado.value.mensaje)
        assertEquals(3, cargas)

        respuestaUnit = { Result.failure(error(403)) }
        vm.eliminarPasajero(10)
        advanceUntilIdle()
        assertEquals(UiText.StringResource(R.string.pasajero_sin_permiso), vm.estado.value.mensaje)
        assertEquals(3, cargas)
    }

    @Test
    fun marcarSeVeAlTiroYSeRevierteSiFalla() = runTest(dispatcher) {
        val vm = vm()
        vm.cargar(servicio)
        advanceUntilIdle()

        vm.marcarAsistencia(10, true)
        assertTrue(vm.estado.value.lista!!.pasajeros.single().subio)
        assertEquals(setOf(10L), vm.estado.value.marcando)
        vm.marcarAsistencia(10, false) // mientras se envía, no se repite
        advanceUntilIdle()
        assertEquals(1, llamadas.size)
        assertTrue(vm.estado.value.marcando.isEmpty())
        assertTrue(vm.estado.value.lista!!.pasajeros.single().subio)

        respuestaMarcar = { Result.failure(error(422, "FUERA_DE_FECHA")) }
        vm.marcarAsistencia(10, false)
        advanceUntilIdle()
        assertTrue(vm.estado.value.lista!!.pasajeros.single().subio)
        assertEquals(UiText.StringResource(R.string.pasajero_fuera_de_fecha), vm.estado.value.mensaje)
    }

    @Test
    fun sinPoderMarcarNiServicioNoHaceNada() = runTest(dispatcher) {
        val vm = vm()
        vm.marcarAsistencia(10, true)
        vm.guardarPasajero(null, "Ana", TipoPasajero.ADULTO, "")
        vm.registrarNecesidad(ana, TipoNecesidad.ALERGIA, "Maní")
        vm.reintentar()
        respuestaLista = { Result.success(lista.copy(puedeMarcar = false)) }
        vm.cargar(servicio)
        advanceUntilIdle()
        vm.marcarAsistencia(10, true)
        advanceUntilIdle()
        assertTrue(llamadas.isEmpty())
        assertFalse(vm.estado.value.lista!!.pasajeros.single().subio)
    }

    @Test
    fun siFallaRecargarConservaLaListaYSoloAvisa() = runTest(dispatcher) {
        val vm = vm()
        vm.cargar(servicio)
        advanceUntilIdle()
        respuestaLista = { Result.failure(error(503)) }
        vm.eliminarNecesidad(7)
        advanceUntilIdle()
        assertEquals(lista, vm.estado.value.lista)
        assertNull(vm.estado.value.error)
        assertEquals(UiText.StringResource(R.string.pasajero_error), vm.estado.value.mensaje)
    }

    @Test
    fun tieneConstructorSinArgumentos() {
        assertEquals(0, PasajerosViewModel::class.java.getConstructor().parameterCount)
    }
}
