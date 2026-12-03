package com.example.lince_track.data

import java.time.LocalDate

data class ContadorServicios(val aceptados: Int, val pendientes: Int, val rechazados: Int)

/** Reglas del resumen del inicio del conductor y del guía. */
object ReglasContador {

    /**
     * Los servicios de la persona con ese estado, de hoy en adelante y en orden. Los días pasados no entran, y lo que
     * ya tiene check-out se ve aparte, en "servicios terminados".
     */
    fun listar(
        servicios: List<Servicio>,
        checkins: Map<String, CheckinServicio>,
        hoy: LocalDate,
        estado: EstadoServicio
    ): List<Servicio> =
        ReglasCheckin.porRealizar(servicios, checkins)
            .filter { it.estado == estado && !it.fecha.isBefore(hoy) }
            .sortedWith(compareBy({ it.fecha }, { it.horaInicio }))

    /** Cada número es el largo de la lista que se abre al tocarlo. */
    fun contar(
        servicios: List<Servicio>,
        checkins: Map<String, CheckinServicio>,
        hoy: LocalDate
    ) = ContadorServicios(
        aceptados = listar(servicios, checkins, hoy, EstadoServicio.ACEPTADO).size,
        pendientes = listar(servicios, checkins, hoy, EstadoServicio.PENDIENTE).size,
        rechazados = listar(servicios, checkins, hoy, EstadoServicio.RECHAZADO).size
    )
}
