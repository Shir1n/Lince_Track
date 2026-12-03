package com.example.lince_track.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ReglasVehiculoTest {

    private fun servicio(pasajeros: Int, vehiculo: VehiculoServicio?) =
        Datos.servicio(3100).copy(pasajeros = pasajeros, vehiculo = vehiculo)

    @Test
    fun avisaCuantosPasajerosNoCaben() {
        assertEquals(2, ReglasVehiculo.sobrecupo(servicio(14, VehiculoServicio("LK-VF-84", "VAN", 12))))
        assertEquals(0, ReglasVehiculo.sobrecupo(servicio(12, VehiculoServicio("LK-VF-84", "VAN", 12))))
    }

    @Test
    fun sinVehiculoOSinCapacidadNoAvisa() {
        assertEquals(0, ReglasVehiculo.sobrecupo(servicio(30, null)))
        assertEquals(0, ReglasVehiculo.sobrecupo(servicio(30, VehiculoServicio("", "VAN", 0))))
    }

    @Test
    fun losTiposSeLeenSinImportarMayusculasYLoNuevoQuedaComoOtro() {
        assertEquals(TipoVehiculo.MINIBUS, TipoVehiculo.desde(" minibus "))
        assertEquals(TipoVehiculo.OTRO, TipoVehiculo.desde("HELICOPTERO"))
        assertEquals(TipoVehiculo.OTRO, TipoVehiculo.desde("OTRO"))
    }

    @Test
    fun elEstadoDeLaReservaSeLeeDeLaApi() {
        assertEquals(EstadoReserva.EN_SOLICITUD, EstadoReserva.desde(" rq "))
        assertEquals(EstadoReserva.LISTA_DE_ESPERA, EstadoReserva.desde("WL"))
        assertEquals(EstadoReserva.CANCELADA, EstadoReserva.desde("XX"))
        assertEquals(EstadoReserva.CONFIRMADA, EstadoReserva.desde("CF"))
        assertEquals(EstadoReserva.CONFIRMADA, EstadoReserva.desde(""))
    }
}
