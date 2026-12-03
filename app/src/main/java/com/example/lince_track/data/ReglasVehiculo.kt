package com.example.lince_track.data

/** Tipos de vehículo de la API de Southbound (`vehiculo.tipo`); un código nuevo queda como OTRO. */
enum class TipoVehiculo {
    SEDAN, VAN, MINIBUS, BUS, OTRO;

    companion object {
        fun desde(codigo: String): TipoVehiculo =
            entries.firstOrNull { it != OTRO && it.name == codigo.trim().uppercase() } ?: OTRO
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
