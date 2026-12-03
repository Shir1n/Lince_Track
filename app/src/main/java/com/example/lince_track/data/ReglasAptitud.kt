package com.example.lince_track.data

import com.example.lince_track.data.remote.dto.GuiaDto
import com.example.lince_track.data.remote.dto.TransportistaDto

/**
 * Lo que la API de Southbound dice de la persona de la cuenta: los idiomas que habla (guía) y los asientos de sus
 * vehículos (transportista).
 */
data class PerfilApi(
    val idiomas: Set<String> = emptySet(),
    val capacidades: List<Int> = emptyList(),
    val evaluacion: Double? = null
) {
    companion object {
        fun de(dto: GuiaDto) = PerfilApi(
            idiomas = dto.idiomas.map { it.codigo.trim().uppercase() }.filter { it.isNotEmpty() }.toSet(),
            evaluacion = dto.evaluacionPromedio.takeIf { it > 0 }
        )

        fun de(dto: TransportistaDto) = PerfilApi(
            capacidades = dto.vehiculos.map { it.capacidad }.filter { it > 0 },
            evaluacion = dto.evaluacionPromedio.takeIf { it > 0 }
        )
    }
}

/** Por qué a esta persona le puede costar atender el servicio. Es un aviso: igual lo puede tomar. */
sealed interface AvisoAptitud {
    /** El servicio guiado pide un idioma que el guía no tiene registrado en Southbound. */
    data class IdiomaFaltante(val idioma: String) : AvisoAptitud

    /** El grupo no cabe en el vehículo más grande del transportista. */
    data class VehiculoChico(val pasajeros: Int, val capacidad: Int) : AvisoAptitud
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
