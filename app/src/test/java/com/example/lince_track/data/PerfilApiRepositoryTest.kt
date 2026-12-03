package com.example.lince_track.data

import com.example.lince_track.data.remote.LinceApi
import com.example.lince_track.data.remote.dto.GuiaDto
import com.example.lince_track.data.remote.dto.IdiomaDto
import com.example.lince_track.data.remote.dto.PaginaDto
import com.example.lince_track.data.remote.dto.PaginacionMetaDto
import com.example.lince_track.data.remote.dto.RespuestaDto
import com.example.lince_track.data.remote.dto.TransportistaDto
import com.example.lince_track.data.remote.dto.VehiculoDto
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    @Test
    fun coordinacionLeeUnaVezTodoElEquipoDeLaOficina() = runBlocking {
        coEvery { api.guias(oficina = "PUX", page = 1, pageSize = 100) } returns
            PaginaDto(listOf(GuiaDto(35, idiomas = listOf(IdiomaDto("ES")))), PaginacionMetaDto(totalPages = 2))
        coEvery { api.guias(oficina = "PUX", page = 2, pageSize = 100) } returns
            PaginaDto(listOf(GuiaDto(33, idiomas = listOf(IdiomaDto("EN")))), PaginacionMetaDto(totalPages = 2))
        coEvery { api.transportistas(oficina = "PUX", page = 1, pageSize = 100) } returns
            PaginaDto(listOf(TransportistaDto(43, vehiculos = listOf(VehiculoDto(9, capacidad = 3)))), PaginacionMetaDto(totalPages = 1))

        repo.cargarEquipo()
        repo.cargarEquipo()

        assertEquals(setOf("EN"), repo.equipo.value[Rol.GUIA to 33L]!!.idiomas)
        assertEquals(listOf(3), repo.equipo.value[Rol.CONDUCTOR to 43L]!!.capacidades)
        coVerify(exactly = 1) { api.transportistas(oficina = "PUX", page = 1, pageSize = 100) }
    }

    @Test
    fun siElEquipoFallaQuedaVacioYSeReintenta() = runBlocking {
        coEvery { api.guias(any(), any(), any(), any()) } throws IOException("sin red")
        repo.cargarEquipo()
        assertTrue(repo.equipo.value.isEmpty())
        repo.cargarEquipo()
        coVerify(exactly = 2) { api.guias(any(), any(), any(), any()) }
    }
}
