package com.example.lince_track.data

import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Test

class ReglasContadorTest {

    private val hoy = LocalDate.of(2026, 12, 2)

    private fun servicio(id: String, fecha: LocalDate, estado: EstadoServicio) = Servicio(
        id = id,
        titulo = "Tour $id",
        fecha = fecha,
        horaInicio = LocalTime.of(8, 30),
        horaFin = LocalTime.of(12, 30),
        pasajeros = 2,
        origen = "Hotel",
        destino = "Saltos",
        nombresPasajeros = emptyList(),
        idiomaTour = "",
        liderGrupo = "",
        fonoLider = "",
        notasGrupo = "",
        guia = "Guía",
        conductor = "Conductor",
        tarifa = 0,
        estado = estado,
        reserva = "#1"
    )

    private val servicios = listOf(
        servicio("1", hoy, EstadoServicio.ACEPTADO),
        servicio("2", hoy, EstadoServicio.PENDIENTE),
        servicio("3", hoy.plusDays(1), EstadoServicio.ACEPTADO),
        servicio("4", hoy.plusDays(3), EstadoServicio.PENDIENTE),
        servicio("5", hoy.plusDays(5), EstadoServicio.RECHAZADO),
        servicio("6", hoy.minusDays(1), EstadoServicio.RECHAZADO)
    )

    @Test
    fun cuentaDeHoyEnAdelante() {
        assertEquals(
            ContadorServicios(aceptados = 2, pendientes = 2, rechazados = 1),
            ReglasContador.contar(servicios, emptyMap(), hoy)
        )
    }

    @Test
    fun listaLosDeEseEstadoEnOrdenDeFecha() {
        val aceptados = ReglasContador.listar(servicios.reversed(), emptyMap(), hoy, EstadoServicio.ACEPTADO)
        assertEquals(listOf("1", "3"), aceptados.map { it.id })
    }

    @Test
    fun loQueTieneCheckOutSaleDeLosAceptados() {
        val terminado = CheckinServicio(
            servicioId = "1",
            uid = "u",
            checkInEn = 1_000L,
            checkOutEn = 2_000L,
            distanciaM = 20,
            gpsReal = true
        )
        assertEquals(
            ContadorServicios(aceptados = 1, pendientes = 2, rechazados = 1),
            ReglasContador.contar(servicios, mapOf("1" to terminado), hoy)
        )
    }
}
