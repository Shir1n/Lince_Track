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

    private val equipo = mapOf(
        (Rol.GUIA to 35L) to PerfilApi(idiomas = setOf("ES", "DE"), evaluacion = 4.82),
        (Rol.GUIA to 33L) to PerfilApi(idiomas = setOf("ES", "EN"), evaluacion = 4.51),
        (Rol.CONDUCTOR to 43L) to PerfilApi(capacidades = listOf(3))
    )

    @Test
    fun coordinacionVeSiQuienLoTieneNoHablaElIdioma() {
        assertEquals(
            listOf(AvisoAptitud.IdiomaFaltante("Inglés")),
            ReglasAptitud.delAsignado(guiadoEnIngles.copy(responsableId = 35), equipo)
        )
        assertTrue(ReglasAptitud.delAsignado(guiadoEnIngles.copy(responsableId = 33), equipo).isEmpty())
        assertTrue(ReglasAptitud.delAsignado(guiadoEnIngles.copy(responsableId = 35, reasignado = true), equipo).isEmpty())
        assertTrue(ReglasAptitud.delAsignado(guiadoEnIngles.copy(responsableId = null), equipo).isEmpty())
    }

    @Test
    fun conVehiculoEnElServicioElCupoNoSeRepite() {
        val sinVehiculo = tourDeSeis.copy(responsableId = 43, vehiculo = null)
        assertEquals(listOf(AvisoAptitud.VehiculoChico(6, 3)), ReglasAptitud.delAsignado(sinVehiculo, equipo))
        val conVehiculo = sinVehiculo.copy(vehiculo = VehiculoServicio("ZZ-1051", "SEDAN", 3))
        assertTrue(ReglasAptitud.delAsignado(conVehiculo, equipo).isEmpty())
    }

    @Test
    fun losReemplazosQueCumplenVanPrimeroYLuegoLaMejorEvaluacion() {
        val alfredo = PersonaDisponible("u35", "Alfredo", Rol.GUIA, 35)
        val ana = PersonaDisponible("u33", "Ana", Rol.GUIA, 33)
        val nuevo = PersonaDisponible("u99", "Bruno", Rol.GUIA, 99)
        val orden = ReglasAptitud.ordenarCandidatos(guiadoEnIngles, listOf(alfredo, nuevo, ana), equipo)
        assertEquals(listOf("Ana", "Bruno", "Alfredo"), orden.map { it.nombre })
        assertEquals(4.82, ReglasAptitud.perfilDe(alfredo, equipo)!!.evaluacion!!, 0.0)
        assertNull(ReglasAptitud.perfilDe(alfredo.copy(idApi = null), equipo))
    }

    @Test
    fun quienEstaInactivoEnSouthboundQuedaAlFinalConSuAviso() {
        val activo = PersonaDisponible("u33", "Ana", Rol.GUIA, 33)
        val inactivo = PersonaDisponible("u40", "Aaron", Rol.GUIA, 40)
        val conInactivo = equipo + ((Rol.GUIA to 40L) to PerfilApi(idiomas = setOf("EN"), evaluacion = 5.0, activo = false))
        assertEquals(listOf("Ana", "Aaron"), ReglasAptitud.ordenarCandidatos(guiadoEnIngles, listOf(inactivo, activo), conInactivo).map { it.nombre })
        assertEquals(listOf(AvisoAptitud.Inactiva), ReglasAptitud.avisosDe(guiadoEnIngles, inactivo, conInactivo))
        assertEquals(false, PerfilApi.de(GuiaDto(40, activo = false, totalServicios = 12)).activo)
        assertEquals(12, PerfilApi.de(TransportistaDto(43, totalServicios = 12)).totalServicios)
    }

    @Test
    fun `lee la fecha de ingreso y tolera una invalida`() {
        assertEquals(java.time.LocalDate.of(2024, 7, 23), PerfilApi.de(TransportistaDto(43, fechaIngreso = "2024-07-23")).fechaIngreso)
        assertNull(PerfilApi.de(GuiaDto(35, fechaIngreso = "")).fechaIngreso)
        assertNull(PerfilApi.de(GuiaDto(35, fechaIngreso = "23/07/2024")).fechaIngreso)
    }
}
