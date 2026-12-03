package com.example.lince_track.data.remote.dto

import kotlinx.serialization.Serializable

/** Necesidad especial de un pasajero, tal como la entrega el backend. */
@Serializable
data class NecesidadDto(
    val id: Long,
    val pasajero: String = "",
    /** MOVILIDAD_REDUCIDA, ALERGIA, ALIMENTACION, IDIOMA u OTRO (se toleran valores nuevos). */
    val tipo: String = "",
    val detalle: String = "",
    /** Último día en que se muestra (AAAA-MM-DD); después el backend la borra. */
    val venceEl: String? = null,
    /** Pasajero de la lista al que pertenece; null en las registradas antes de la lista. */
    val pasajeroId: Long? = null
)

/** Lo que envía Coordinación al registrar una necesidad. */
@Serializable
data class NecesidadSolicitudDto(
    val pasajero: String,
    val tipo: String,
    val detalle: String,
    val pasajeroId: Long? = null
)

/** Reserva con necesidades vigentes, sin el detalle (para marcar servicios en el Panel). */
@Serializable
data class ResumenNecesidadesDto(
    val referenciaReserva: String,
    val cantidad: Int = 0,
    val tipos: List<String> = emptyList()
)
