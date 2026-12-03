package com.example.lince_track.data.remote.dto

import kotlinx.serialization.Serializable

/** Un cupo de la bolsa, tal como lo entrega el backend (`GET /api/cupos`). */
@Serializable
data class CupoDto(
    val cupoId: String,
    val servicioId: Long,
    /** "conductor" o "guia". */
    val rol: String,
    /** LIBRE, RESERVADO, TOMADO o CERRADO (se toleran valores nuevos: el cupo se ignora). */
    val estado: String,
    val uid: String? = null,
    val nombre: String? = null,
    val asignadoIdApi: Long? = null,
    val asignadoUid: String? = null,
    /** Instante ISO-8601 (UTC). */
    val plazo: String? = null
)

/** Aceptar o rechazar un cupo. */
@Serializable
data class CupoSolicitudDto(
    val servicioId: Long,
    val rol: String
)
