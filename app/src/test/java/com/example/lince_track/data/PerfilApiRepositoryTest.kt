package com.example.lince_track.data

import com.example.lince_track.data.remote.LinceApi
import com.example.lince_track.data.remote.dto.GuiaDto
import com.example.lince_track.data.remote.dto.IdiomaDto
import com.example.lince_track.data.remote.dto.RespuestaDto
import com.example.lince_track.data.remote.dto.TransportistaDto
import com.example.lince_track.data.remote.dto.VehiculoDto
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.IOException

class PerfilApiRepositoryTest {

    private val api = mockk<LinceApi>()
    private var hayClave = true
    private val repo = PerfilApiRepository(api = { api }, hayClave = { hayClave })

    private val alfredo = PerfilUsuario(Rol.GUIA, nombre = "Alfredo", guiaId = 35)
    private val patricio = PerfilUsuario(Rol.CONDUCTOR, nombre = "Patricio", transportistaId = 43)

    @Test
    fun leeUnaVezElPerfilDeLaCuentaYLoCambiaAlCambiarDeCuenta() = runBlocking {
        coEvery { api.guia(35) } returns RespuestaDto(GuiaDto(35, idiomas = listOf(IdiomaDto("ES"), IdiomaDto("DE"))))
        coEvery { api.transportista(43) } returns RespuestaDto(TransportistaDto(43, vehiculos = listOf(VehiculoDto(9, capacidad = 3))))

        repo.cargar(alfredo)
        repo.cargar(alfredo)
        assertEquals(setOf("ES", "DE"), repo.perfil.value!!.idiomas)
        coVerify(exactly = 1) { api.guia(35) }

        repo.cargar(patricio)
        assertEquals(listOf(3), repo.perfil.value!!.capacidades)
    }

    @Test
    fun sinClaveSinIdOSiFallaNoHayPerfil() = runBlocking {
        repo.cargar(PerfilUsuario(Rol.ADMINISTRADOR))
        assertNull(repo.perfil.value)
        repo.cargar(PerfilUsuario(Rol.GUIA))
        assertNull(repo.perfil.value)

        coEvery { api.transportista(43) } throws IOException("sin red")
        repo.cargar(patricio)
        assertNull(repo.perfil.value)

        hayClave = false
        repo.cargar(alfredo)
        assertNull(repo.perfil.value)
        coVerify(exactly = 0) { api.guia(any()) }
    }

    @Test
    fun siFalloLoReintentaLaProximaVez() = runBlocking {
        coEvery { api.transportista(43) } throws IOException("sin red") andThen
            RespuestaDto(TransportistaDto(43, vehiculos = listOf(VehiculoDto(9, capacidad = 3))))
        repo.cargar(patricio)
        repo.cargar(patricio)
        assertEquals(listOf(3), repo.perfil.value!!.capacidades)
    }
}
