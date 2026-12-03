package com.example.lince_track.data

import com.example.lince_track.data.remote.dto.GuiaDto
import com.example.lince_track.data.remote.dto.TransportistaDto
import java.time.LocalDate

/**
 * Lo que la API de Southbound dice de la persona de la cuenta: los idiomas que habla (guía) y los asientos de sus
 * vehículos (transportista).
 */
data class PerfilApi(
    val idiomas: Set<String> = emptySet(),
    val capacidades: List<Int> = emptyList(),
    val evaluacion: Double? = null,
    /** false si Southbound la marca inactiva. */
    val activo: Boolean = true,
    /** Servicios que ha hecho según la API; solo viene al pedir a la persona por su id. */
    val totalServicios: Int? = null,
    /** Vehículos del transportista según la API. */
    val vehiculos: List<VehiculoServicio> = emptyList(),
    /** Desde cuándo trabaja con Southbound. */
    val fechaIngreso: LocalDate? = null
) {
    /** El vehículo más grande: el que define cuántos pasajeros puede llevar. */
    val vehiculoPrincipal: VehiculoServicio? get() = vehiculos.maxByOrNull { it.capacidad }

    companion object {
        fun de(dto: GuiaDto) = PerfilApi(
            idiomas = dto.idiomas.map { it.codigo.trim().uppercase() }.filter { it.isNotEmpty() }.toSet(),
            evaluacion = dto.evaluacionPromedio.takeIf { it > 0 },
            activo = dto.activo,
            totalServicios = dto.totalServicios,
            fechaIngreso = fecha(dto.fechaIngreso)
        )

        fun de(dto: TransportistaDto) = PerfilApi(
            capacidades = dto.vehiculos.map { it.capacidad }.filter { it > 0 },
            vehiculos = dto.vehiculos.map { VehiculoServicio(it.patente, it.tipo, it.capacidad) },
            evaluacion = dto.evaluacionPromedio.takeIf { it > 0 },
            activo = dto.activo,
            totalServicios = dto.totalServicios,
            fechaIngreso = fecha(dto.fechaIngreso)
        )

        private fun fecha(texto: String): LocalDate? = runCatching { LocalDate.parse(texto.trim()) }.getOrNull()
    }
}

/** Por qué a esta persona le puede costar atender el servicio. Es un aviso: igual lo puede tomar. */
sealed interface AvisoAptitud {
    /** El servicio guiado pide un idioma que el guía no tiene registrado en Southbound. */
    data class IdiomaFaltante(val idioma: String) : AvisoAptitud

    /** El grupo no cabe en el vehículo más grande del transportista. */
    data class VehiculoChico(val pasajeros: Int, val capacidad: Int) : AvisoAptitud

    /** Southbound la tiene inactiva: solo se avisa a Coordinación al elegir un reemplazo. */
    data object Inactiva : AvisoAptitud
}

object ReglasAptitud {

    /**
     * Avisos para quien mira el servicio con su [rol] y su [perfil] de la API. Sin perfil, sin datos (un guía sin
     * idiomas, un transportista sin vehículos) o con el servicio cancelado o rechazado, no avisa nada.
     */
    fun avisos(servicio: Servicio, rol: Rol?, perfil: PerfilApi?): List<AvisoAptitud> {
        if (perfil == null || servicio.cancelado || servicio.estado == EstadoServicio.RECHAZADO) return emptyList()
        return when (rol) {
            Rol.GUIA -> listOfNotNull(idioma(servicio, perfil))
            Rol.CONDUCTOR -> listOfNotNull(vehiculo(servicio, perfil))
            else -> emptyList()
        }
    }

    /** El rol que atiende la línea: los guiados son del guía; el resto, del conductor. */
    fun rolDe(servicio: Servicio): Rol = if (servicio.esGuiado) Rol.GUIA else Rol.CONDUCTOR

    /**
     * Avisos sobre quien trae asignado el servicio en la API, para Coordinación. Si se reasignó, no se sabe quién es
     * en la API y no avisa. Si el servicio trae vehículo, el cupo lo revisa ReglasVehiculo: aquí no se repite.
     */
    fun delAsignado(servicio: Servicio, equipo: Map<Pair<Rol, Long>, PerfilApi>): List<AvisoAptitud> {
        val id = servicio.responsableId ?: return emptyList()
        if (servicio.reasignado) return emptyList()
        val rol = rolDe(servicio)
        return avisos(servicio, rol, equipo[rol to id])
            .filterNot { it is AvisoAptitud.VehiculoChico && servicio.vehiculo != null }
    }

    /** Candidatos para un reemplazo: primero quienes no tienen avisos, luego la mejor evaluación y el nombre. */
    fun ordenarCandidatos(
        servicio: Servicio,
        candidatos: List<PersonaDisponible>,
        equipo: Map<Pair<Rol, Long>, PerfilApi>
    ): List<PersonaDisponible> =
        candidatos.sortedWith(
            compareBy<PersonaDisponible> { perfilDe(it, equipo)?.activo == false }
                .thenBy { avisosDe(servicio, it, equipo).isNotEmpty() }
                .thenByDescending { perfilDe(it, equipo)?.evaluacion ?: 0.0 }
                .thenBy { it.nombre }
        )

    fun perfilDe(persona: PersonaDisponible, equipo: Map<Pair<Rol, Long>, PerfilApi>): PerfilApi? =
        persona.idApi?.let { equipo[persona.rol to it] }

    fun avisosDe(servicio: Servicio, persona: PersonaDisponible, equipo: Map<Pair<Rol, Long>, PerfilApi>): List<AvisoAptitud> {
        val perfil = perfilDe(persona, equipo)
        val inactiva = if (perfil?.activo == false) listOf(AvisoAptitud.Inactiva) else emptyList()
        return inactiva + avisos(servicio, persona.rol, perfil)
    }

    private fun idioma(servicio: Servicio, perfil: PerfilApi): AvisoAptitud? {
        val codigo = servicio.idiomaCodigo
        if (codigo.isEmpty() || perfil.idiomas.isEmpty() || codigo in perfil.idiomas) return null
        return AvisoAptitud.IdiomaFaltante(servicio.idiomaTour.ifBlank { codigo })
    }

    private fun vehiculo(servicio: Servicio, perfil: PerfilApi): AvisoAptitud? {
        val mayor = perfil.capacidades.maxOrNull() ?: return null
        return if (servicio.pasajeros > mayor) AvisoAptitud.VehiculoChico(servicio.pasajeros, mayor) else null
    }
}
