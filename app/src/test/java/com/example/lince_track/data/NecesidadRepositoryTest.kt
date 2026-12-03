package com.example.lince_track.data

import com.example.lince_track.data.remote.BloqueoApi
import com.example.lince_track.data.remote.BloqueoApiException
import com.example.lince_track.data.remote.dto.NecesidadDto
import com.example.lince_track.data.remote.dto.NecesidadSolicitudDto
import com.example.lince_track.data.remote.dto.ResumenNecesidadesDto
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.time.LocalDate

/** Necesidades especiales de los pasajeros, con el backend simulado (MockK). */
class NecesidadRepositoryTest {

    private val api = mockk<BloqueoApi>()
    private val repo = NecesidadRepository(api)

    private fun errorHttp(codigo: Int, code: String) = HttpException(
        Response.error<Any>(
            codigo,
            """{"error":{"code":"$code","message":"no","requestId":"r1"}}""".toResponseBody("application/json".toMediaType())
        )
    )

    @Test
    fun listarConvierteLoQueEntregaElBackend() = runBlocking {
        coEvery { api.necesidades(5001) } returns listOf(
            NecesidadDto(1, "Pasajero 2", "MOVILIDAD_REDUCIDA", "Silla de ruedas", "2026-11-23"),
            NecesidadDto(2, "Ana", "TELEPATIA", "Código nuevo del backend", "fecha-rara")
        )

        val lista = repo.listar("5001").getOrThrow()

        assertEquals(
            NecesidadPasajero(1, "Pasajero 2", TipoNecesidad.MOVILIDAD_REDUCIDA, "Silla de ruedas", LocalDate.of(2026, 11, 23)),
            lista[0]
        )
        // Un tipo desconocido se muestra como OTRO y una fecha inválida queda en null, sin fallar.
        assertEquals(TipoNecesidad.OTRO, lista[1].tipo)
        assertNull(lista[1].venceEl)
    }

    @Test
    fun losServiciosDeEjemploYLosQueElBackendNoEncuentraNoTienenNecesidades() = runBlocking {
        assertEquals(emptyList<NecesidadPasajero>(), repo.listar("demo-1").getOrThrow())
        coVerify(exactly = 0) { api.necesidades(any()) }

        coEvery { api.necesidades(8941) } throws errorHttp(404, "NOT_FOUND")
        assertEquals(emptyList<NecesidadPasajero>(), repo.listar("8941").getOrThrow())
    }

    @Test
    fun sinPermisoOSinRedListarFalla() = runBlocking {
        coEvery { api.necesidades(5001) } throws errorHttp(403, "FORBIDDEN")
        val error = repo.listar("5001").exceptionOrNull() as BloqueoApiException
        assertEquals(403, error.codigoHttp)
        assertEquals("r1", error.requestId)

        coEvery { api.necesidades(5001) } throws IOException("sin red")
        assertTrue(repo.listar("5001").exceptionOrNull()?.cause is IOException)
    }

    @Test
    fun registrarEnviaElTipoYLosTextosSinEspaciosSobrantes() = runBlocking {
        coEvery { api.registrarNecesidad(5001, any()) } returns NecesidadDto(7, "Pasajero 1", "ALERGIA", "Maní", "2026-11-23")

        val nueva = repo.registrar("5001", "  Pasajero 1 ", TipoNecesidad.ALERGIA, " Maní ").getOrThrow()

        assertEquals(7L, nueva.id)
        coVerify { api.registrarNecesidad(5001, NecesidadSolicitudDto("Pasajero 1", "ALERGIA", "Maní")) }
    }

    @Test
    fun registrarEnUnServicioDeEjemploOConErrorDelBackendFalla() = runBlocking {
        assertTrue(repo.registrar("demo", "P", TipoNecesidad.OTRO, "X").isFailure)

        coEvery { api.registrarNecesidad(any(), any()) } throws errorHttp(422, "SERVICIO_PASADO")
        val error = repo.registrar("5006", "P", TipoNecesidad.OTRO, "X").exceptionOrNull() as BloqueoApiException
        assertEquals("SERVICIO_PASADO", error.codigoApi)
    }

    @Test
    fun eliminarToleraQueYaNoExista() = runBlocking {
        coEvery { api.eliminarNecesidad(7) } returns Unit
        assertTrue(repo.eliminar(7).isSuccess)

        coEvery { api.eliminarNecesidad(8) } throws errorHttp(404, "NOT_FOUND")
        assertTrue(repo.eliminar(8).isSuccess)

        coEvery { api.eliminarNecesidad(9) } throws errorHttp(403, "FORBIDDEN")
        assertTrue(repo.eliminar(9).isFailure)
    }

    @Test
    fun elResumenQuedaPorReferenciaSinVaciosNiTiposRepetidos() = runBlocking {
        coEvery { api.resumenNecesidades() } returns listOf(
            ResumenNecesidadesDto(" RES-1 ", 3, listOf("ALERGIA", "IDIOMA", "RARO", "OTRO")),
            ResumenNecesidadesDto("", 1, listOf("ALERGIA")),
            ResumenNecesidadesDto("RES-2", 0, emptyList())
        )

        val resumen = repo.resumen().getOrThrow()

        assertEquals(setOf("RES-1"), resumen.keys)
        assertEquals(ResumenNecesidad(3, listOf(TipoNecesidad.ALERGIA, TipoNecesidad.IDIOMA, TipoNecesidad.OTRO)), resumen["RES-1"])

        coEvery { api.resumenNecesidades() } throws IOException("sin red")
        assertTrue(repo.resumen().isFailure)
    }

    @Test
    fun laCancelacionNoSeConvierteEnError() = runBlocking {
        coEvery { api.necesidades(any()) } throws CancellationException("cancelado")
        assertTrue(runCatching { repo.listar("5001") }.exceptionOrNull() is CancellationException)
        coEvery { api.registrarNecesidad(any(), any()) } throws CancellationException("cancelado")
        assertTrue(runCatching { repo.registrar("5001", "P", TipoNecesidad.OTRO, "X") }.exceptionOrNull() is CancellationException)
        coEvery { api.eliminarNecesidad(any()) } throws CancellationException("cancelado")
        assertTrue(runCatching { repo.eliminar(1) }.exceptionOrNull() is CancellationException)
        coEvery { api.resumenNecesidades() } throws CancellationException("cancelado")
        assertTrue(runCatching { repo.resumen() }.exceptionOrNull() is CancellationException)
    }

    @Test
    fun laReferenciaDeUnServicioSeLeeSinElNumeral() {
        assertEquals("WHAB000000", NecesidadRepository.referenciaDe(Datos.servicio(3008).copy(reserva = "#WHAB000000")))
        assertEquals(TipoNecesidad.IDIOMA, TipoNecesidad.desde(" IDIOMA "))
        assertEquals(TipoNecesidad.SALUD, TipoNecesidad.desde("SALUD"))
    }
}
