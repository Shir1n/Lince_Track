package com.example.lince_track.data

/** Tipos de vehículo de la API de Southbound (`vehiculo.tipo`); un código nuevo queda como OTRO. */
enum class TipoVehiculo {
    SEDAN, VAN, MINIBUS, BUS, OTRO;

    companion object {
        fun desde(codigo: String): TipoVehiculo =
            entries.firstOrNull { it != OTRO && it.name == codigo.trim().uppercase() } ?: OTRO
    }
}

/** Estado de la reserva en Southbound (`reserva.estado`); un código nuevo o vacío cuenta como confirmada. */
enum class EstadoReserva {
    CONFIRMADA, EN_SOLICITUD, LISTA_DE_ESPERA, CANCELADA;

    companion object {
        fun desde(codigo: String): EstadoReserva = when (codigo.trim().uppercase()) {
            "RQ" -> EN_SOLICITUD
            "WL" -> LISTA_DE_ESPERA
            "XX" -> CANCELADA
            else -> CONFIRMADA
        }
    }
}

/** Si el grupo cabe en el vehículo que trae la API. */
object ReglasVehiculo {

    /** Pasajeros que no caben; 0 si caben o si no se sabe (sin vehículo o sin capacidad). */
    fun sobrecupo(servicio: Servicio): Int {
        val capacidad = servicio.vehiculo?.capacidad?.takeIf { it > 0 } ?: return 0
        return (servicio.pasajeros - capacidad).coerceAtLeast(0)
    }
}
