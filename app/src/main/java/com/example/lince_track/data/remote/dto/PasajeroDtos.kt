package com.example.lince_track.data.remote.dto

import kotlinx.serialization.Serializable

/** Un pasajero de la reserva, tal como lo entrega el backend. */
@Serializable
data class PasajeroDto(
    val id: Long,
    val nombre: String = "",
    /** ADULTO o NINO (se toleran valores nuevos). */
    val tipo: String = "",
    val nota: String? = null,
    /** API (viene de Southbound) o COORDINACION (cargado a mano). */
    val origen: String = "",
    val subio: Boolean = false,
    val necesidades: List<NecesidadDto> = emptyList()
)

@Serializable
data class ListaPasajerosDto(
    /** API o COORDINACION. */
    val fuente: String = "",
    val adultos: Int = 0,
    val ninos: Int = 0,
    val total: Int = 0,
    val principal: String? = null,
    val pasajeros: List<PasajeroDto> = emptyList(),
    val sinPasajero: List<NecesidadDto> = emptyList(),
    val puedeMarcar: Boolean = false,
    val ocultas: Int = 0
)

@Serializable
data class PasajeroSolicitudDto(
    val nombre: String,
    val tipo: String,
    val nota: String? = null
)

@Serializable
data class AsistenciaSolicitudDto(val subio: Boolean)

@Serializable
data class ResumenPasajerosDto(
    val referenciaReserva: String,
    val cargados: Int = 0
)
