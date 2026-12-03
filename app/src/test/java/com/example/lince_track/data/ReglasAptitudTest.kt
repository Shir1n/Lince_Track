package com.example.lince_track.data

import com.example.lince_track.data.remote.dto.GuiaDto
import com.example.lince_track.data.remote.dto.IdiomaDto
import com.example.lince_track.data.remote.dto.TransportistaDto
import com.example.lince_track.data.remote.dto.VehiculoDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReglasAptitudTest {

    private val guiadoEnIngles = Datos.servicio(3616).copy(
        tipo = "GUIDED_SERVICE", idiomaCodigo = "EN", idiomaTour = "Inglés", pasajeros = 12
    )
    private val tourDeSeis = Datos.servicio(3622).copy(tipo = "EXCURSION", pasajeros = 6)

    @Test
    fun avisaAlGuiaSiNoHablaElIdiomaQuePide() {
        val alfredo = PerfilApi(idiomas = setOf("ES", "DE"))
        assertEquals(
            listOf(AvisoAptitud.IdiomaFaltante("Inglés")),
            ReglasAptitud.avisos(guiadoEnIngles, Rol.GUIA, alfredo)
        )
        assertTrue(ReglasAptitud.avisos(guiadoEnIngles, Rol.GUIA, PerfilApi(idiomas = setOf("ES", "EN"))).isEmpty())
    }

    @Test
    fun avisaAlConductorSiElGrupoNoCabeEnSuVehiculoMasGrande() {
        val patricio = PerfilApi(capacidades = listOf(3))
        assertEquals(listOf(AvisoAptitud.VehiculoChico(6, 3)), ReglasAptitud.avisos(tourDeSeis, Rol.CONDUCTOR, patricio))
        assertTrue(ReglasAptitud.avisos(tourDeSeis, Rol.CONDUCTOR, PerfilApi(capacidades = listOf(3, 12))).isEmpty())
    }

    @Test
    fun sinDatosOConElServicioCerradoNoAvisa() {
        assertTrue(ReglasAptitud.avisos(guiadoEnIngles, Rol.GUIA, null).isEmpty())
        assertTrue(ReglasAptitud.avisos(guiadoEnIngles, Rol.GUIA, PerfilApi()).isEmpty())
        assertTrue(ReglasAptitud.avisos(tourDeSeis, Rol.CONDUCTOR, PerfilApi()).isEmpty())
        assertTrue(ReglasAptitud.avisos(guiadoEnIngles.copy(idiomaCodigo = ""), Rol.GUIA, PerfilApi(setOf("ES"))).isEmpty())
        assertTrue(ReglasAptitud.avisos(tourDeSeis.copy(cancelado = true), Rol.CONDUCTOR, PerfilApi(capacidades = listOf(3))).isEmpty())
        assertTrue(
            ReglasAptitud.avisos(tourDeSeis.copy(estado = EstadoServicio.RECHAZADO), Rol.CONDUCTOR, PerfilApi(capacidades = listOf(3)))
                .isEmpty()
        )
        assertTrue(ReglasAptitud.avisos(guiadoEnIngles, Rol.ADMINISTRADOR, PerfilApi(setOf("ES"))).isEmpty())
    }

    @Test
    fun elPerfilSeArmaDesdeLaApi() {
        val guia = PerfilApi.de(GuiaDto(35, idiomas = listOf(IdiomaDto(" es ", "Español"), IdiomaDto("DE", "Alemán"), IdiomaDto("", "")), evaluacionPromedio = 4.82))
        assertEquals(setOf("ES", "DE"), guia.idiomas)
        assertEquals(4.82, guia.evaluacion!!, 0.0)
        val transportista = PerfilApi.de(TransportistaDto(43, vehiculos = listOf(VehiculoDto(1, capacidad = 3), VehiculoDto(2, capacidad = 0))))
        assertEquals(listOf(3), transportista.capacidades)
        assertNull(transportista.evaluacion)
    }
}
