package com.example.lince_track.data

import com.example.lince_track.data.remote.BloqueoApi
import com.example.lince_track.data.remote.BloqueoApiException
import com.example.lince_track.data.remote.dto.CupoDto
import com.example.lince_track.data.remote.dto.CupoSolicitudDto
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
import java.time.Instant
import java.time.LocalDate

/** Cliente de la bolsa del backend, con la API simulada (MockK). */
class CupoRepositoryTest {

    private val api = mockk<BloqueoApi>()
    private val repo = CupoRepository(api)
    private val desde = LocalDate.of(2026, 12, 1)
    private val hasta = LocalDate.of(2026, 12, 31)

    private fun errorHttp(codigo: Int, code: String, mensaje: String) = HttpException(
        Response.error<Any>(
            codigo,
            """{"error":{"code":"$code","message":"$mensaje","requestId":"r1"}}""".toResponseBody("application/json".toMediaType())
        )
    )

    private fun servicio(id: String, tipo: String) = Datos.servicio(3100).copy(id = id, tipo = tipo)

    @Test
    fun listarConvierteLosCuposEIgnoraLoDesconocido() = runBlocking {
        coEvery { api.cupos("2026-12-01", "2026-12-31") } returns listOf(
            CupoDto("3100", 3100, "conductor", "RESERVADO", asignadoIdApi = 37, plazo = "2026-12-09T15:00:00Z"),
            CupoDto("3100-G", 3100, "guia", "TOMADO", uid = "uid-alfredo", nombre = "Alfredo", asignadoUid = " "),
            CupoDto("3200", 3200, "conductor", "EN_REVISION"),
            CupoDto("3300", 3300, "piloto", "LIBRE"),
            CupoDto("3400", 3400, "conductor", "LIBRE", uid = "", plazo = "mañana")
        )

        val cupos = repo.listar(desde, hasta).getOrThrow()

        assertEquals(setOf("3100", "3100-G", "3400"), cupos.keys)
        assertEquals(
            CupoBolsa("3100", Rol.CONDUCTOR, EstadoCupo.RESERVADO, asignadoIdApi = 37, plazo = Instant.parse("2026-12-09T15:00:00Z")),
            cupos["3100"]
        )
        assertEquals("uid-alfredo", cupos["3100-G"]!!.uid)
        assertEquals(Rol.GUIA, cupos["3100-G"]!!.rol)
        assertNull(cupos["3100-G"]!!.asignadoUid)
        assertNull(cupos["3400"]!!.uid)
        assertNull(cupos["3400"]!!.plazo)
    }

    @Test
    fun aceptarEnviaElIdDeLaApiYElRolDelCupo() = runBlocking {
        coEvery { api.aceptarCupo(CupoSolicitudDto(3100, "guia")) } returns
            CupoDto("3100-G", 3100, "guia", "TOMADO", uid = "uid-alfredo")
        coEvery { api.rechazarCupo(CupoSolicitudDto(3100, "conductor")) } returns
            CupoDto("3100", 3100, "conductor", "LIBRE")

        val tomado = repo.aceptar(servicio("3100-G", "GUIDED_SERVICE")).getOrThrow()
        assertEquals(EstadoCupo.TOMADO, tomado!!.estado)
        assertEquals(EstadoCupo.LIBRE, repo.rechazar(servicio("3100", "TRANSFER")).getOrThrow()!!.estado)
    }

    @Test
    fun losServiciosDeEjemploNoLleganAlBackend() = runBlocking {
        val resultado = repo.aceptar(servicio("demo-1", "TRANSFER"))
        assertTrue(resultado.exceptionOrNull() is BloqueoApiException)
        coVerify(exactly = 0) { api.aceptarCupo(any()) }
    }

    @Test
    fun siOtraPersonaSeAdelantoLlegaElCodigoYElMensajeDelBackend() = runBlocking {
        coEvery { api.aceptarCupo(any()) } throws errorHttp(409, "CUPO_TOMADO", "Otra persona ya tomó este servicio.")

        val error = repo.aceptar(servicio("3100", "TRANSFER")).exceptionOrNull() as BloqueoApiException

        assertEquals(409, error.codigoHttp)
        assertEquals("CUPO_TOMADO", error.codigoApi)
        assertTrue(error.codigoApi in CupoRepository.CODIGOS_NO_DISPONIBLE)
        assertEquals("Otra persona ya tomó este servicio.", error.message)
    }

    @Test
    fun sinRedListarYRechazarFallanSinCerrarLaApp() = runBlocking {
        coEvery { api.cupos(any(), any()) } throws IOException("sin red")
        coEvery { api.rechazarCupo(any()) } throws IOException("sin red")

        val listar = repo.listar(desde, hasta).exceptionOrNull() as BloqueoApiException
        assertNull(listar.codigoHttp)
        assertTrue(repo.rechazar(servicio("3100", "TRANSFER")).isFailure)
    }

    @Test(expected = CancellationException::class)
    fun laCancelacionNoSeTransformaEnError() {
        coEvery { api.cupos(any(), any()) } throws CancellationException("salió de la pantalla")
        runBlocking { repo.listar(desde, hasta) }
    }

    @Test
    fun losRolesSeTraducenEnAmbosSentidos() {
        assertEquals("guia", CupoRepository.claveRol(Rol.GUIA))
        assertEquals("conductor", CupoRepository.claveRol(Rol.CONDUCTOR))
        assertEquals(Rol.GUIA, CupoRepository.rolDesde(" guia "))
        assertNull(CupoRepository.rolDesde("administrador"))
    }
}
