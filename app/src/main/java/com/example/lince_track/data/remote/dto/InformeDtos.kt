package com.example.lince_track.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class InformeSolicitudDto(
    val resultado: String,
    val etiquetas: List<String> = emptyList(),
    val sucesos: String,
    val observaciones: String? = null,
    val autorNombre: String? = null
)

@Serializable
data class InformeDto(
    val id: Long,
    val referenciaReserva: String,
    val servicioId: Long,
    val rol: String,
    val autorNombre: String = "",
    val resultado: String,
    val etiquetas: List<String> = emptyList(),
    val sucesos: String = "",
    val observaciones: String? = null,
    val creadoEn: String = "",
    val actualizadoEn: String = ""
)

@Serializable
data class InformesServicioDto(
    val referenciaReserva: String = "",
    val puedeRedactar: Boolean = false,
    val conductor: InformeDto? = null,
    val guia: InformeDto? = null
)

@Serializable
data class ResumenInformeDto(
    val referenciaReserva: String,
    val total: Int,
    val tieneConductor: Boolean = false,
    val tieneGuia: Boolean = false
)
