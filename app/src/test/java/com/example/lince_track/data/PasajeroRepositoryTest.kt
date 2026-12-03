package com.example.lince_track.data

import com.example.lince_track.data.remote.BloqueoApi
import com.example.lince_track.data.remote.BloqueoApiException
import com.example.lince_track.data.remote.dto.AsistenciaSolicitudDto
import com.example.lince_track.data.remote.dto.ListaPasajerosDto
import com.example.lince_track.data.remote.dto.NecesidadDto
import com.example.lince_track.data.remote.dto.PasajeroDto
import com.example.lince_track.data.remote.dto.PasajeroSolicitudDto
import com.example.lince_track.data.remote.dto.ResumenPasajerosDto
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

/** Cliente de pasajeros del backend, con la API simulada (MockK). */
class PasajeroRepositoryTest {

    private val api = mockk<BloqueoApi>()
    private val repo = PasajeroRepository(api)

    private fun errorHttp(codigo: Int, code: String) = HttpException(
        Response.error<Any>(
            codigo,
            """{"error":{"code":"$code","message":"no","requestId":"r1"}}""".toResponseBody("application/json".toMediaType())
        )
    )

    private val dto = ListaPasajerosDto(
        fuente = "COORDINACION", adultos = 2, ninos = 1, total = 3, principal = " ",
        pasajeros = listOf(
            PasajeroDto(
                10, "Ana", "ADULTO", nota = " ", origen = "COORDINACION", subio = true,
                necesidades = listOf(NecesidadDto(7, "Ana", "ALERGIA", "Maní", "2026-12-05", pasajeroId = 10))
            ),
            PasajeroDto(11, "Tomás", "NINO", origen = "API")
        ),
        sinPasajero = listOf(NecesidadDto(8, "Pasajero 3", "IDIOMA", "Inglés")),
        puedeMarcar = true,
        ocultas = 2
    )

    @Test
    fun listarConvierteLaRespuesta() = runBlocking {
        coEvery { api.pasajeros(3100) } returns dto

        val lista = repo.listar(Datos.servicio(3100)).getOrThrow()

        assertEquals(3, lista.total)
        assertEquals(null, lista.principal)
        assertTrue(lista.puedeMarcar)
        assertEquals(2, lista.ocultas)
        assertFalse(lista.deLaApi)
        val ana = lista.pasajeros[0]
        assertEquals(null, ana.nota)
        assertTrue(ana.subio)
        assertEquals(10L, ana.necesidades.single().pasajeroId)
        assertTrue(lista.pasajeros[1].deLaApi)
        assertEquals(TipoPasajero.NINO, lista.pasajeros[1].tipo)
        assertEquals(TipoNecesidad.IDIOMA, lista.sinPasajero.single().tipo)
    }

    @Test
    fun losServiciosDeEjemploNoLlamanAlBackendYUn404TambienDaLaDeEjemplo() = runBlocking {
        val ejemplo = Datos.servicio(3100).copy(id = "demo-1")
        assertTrue(repo.listar(ejemplo).getOrThrow().ejemplo)
        coVerify(exactly = 0) { api.pasajeros(any()) }
        assertTrue(repo.agregar("demo-1", "Ana", TipoPasajero.ADULTO, null).isFailure)
        assertTrue(repo.marcarAsistencia("demo-1", 1, true).isFailure)

        coEvery { api.pasajeros(3100) } throws errorHttp(404, "NOT_FOUND")
        assertTrue(repo.listar(Datos.servicio(3100)).getOrThrow().ejemplo)
    }

    @Test
    fun agregarYActualizarLimpianLosTextos() = runBlocking {
        coEvery { api.agregarPasajero(3100, PasajeroSolicitudDto("Ana", "ADULTO", null)) } returns PasajeroDto(10, "Ana", "ADULTO")
        coEvery { api.actualizarPasajero(10, PasajeroSolicitudDto("Ana", "NINO", "Coche")) } returns PasajeroDto(10, "Ana", "NINO", "Coche")

        assertEquals(10L, repo.agregar("3100-G", " Ana ", TipoPasajero.ADULTO, "  ").getOrThrow().id)
        assertEquals("Coche", repo.actualizar(10, "Ana", TipoPasajero.NINO, " Coche ").getOrThrow().nota)
    }

    @Test
    fun marcarDevuelveLaListaNuevaYLosErroresTraenSuCodigo() = runBlocking {
        coEvery { api.marcarAsistencia(3100, 10, AsistenciaSolicitudDto(true)) } returns dto
        assertEquals(1, repo.marcarAsistencia("3100", 10, true).getOrThrow().subieron)

        coEvery { api.agregarPasajero(any(), any()) } throws errorHttp(409, "SIN_CUPO")
        val error = repo.agregar("3100", "Otro", TipoPasajero.ADULTO, null).exceptionOrNull() as BloqueoApiException
        assertEquals("SIN_CUPO", error.codigoApi)
    }

    @Test
    fun eliminarToleraQueYaNoExista() = runBlocking {
        coEvery { api.eliminarPasajero(10) } throws errorHttp(404, "NOT_FOUND")
        assertTrue(repo.eliminar(10).isSuccess)
        coEvery { api.eliminarPasajero(11) } throws IOException("sin red")
        assertTrue(repo.eliminar(11).isFailure)
    }

    @Test
    fun resumenIgnoraReservasVacias() = runBlocking {
        coEvery { api.resumenPasajeros() } returns listOf(
            ResumenPasajerosDto(" RES-1 ", 2), ResumenPasajerosDto("", 3), ResumenPasajerosDto("RES-2", 0)
        )
        assertEquals(mapOf("RES-1" to 2), repo.resumen().getOrThrow())
    }

    @Test(expected = CancellationException::class)
    fun laCancelacionNoSeTransformaEnError() {
        coEvery { api.pasajeros(any()) } throws CancellationException("salió")
        runBlocking { repo.listar(Datos.servicio(3100)) }
    }
}
