package com.example.lince_track.data

enum class ResultadoViaje {
    SIN_NOVEDADES,
    CON_OBSERVACIONES,
    CON_INCIDENTES;

    companion object {
        fun desde(valor: String?): ResultadoViaje =
            entries.find { it.name.equals(valor?.trim(), ignoreCase = true) } ?: SIN_NOVEDADES
    }
}

enum class EtiquetaInforme {
    RETRASO_TRAFICO,
    CLIMA_ADVERSO,
    CAMBIO_RUTA,
    ASISTENCIA_PASAJERO,
    OBJETO_OLVIDADO,
    VEHICULO_MECANICA;

    companion object {
        fun desde(valor: String?): EtiquetaInforme? =
            entries.find { it.name.equals(valor?.trim(), ignoreCase = true) }
    }
}

data class InformeAporte(
    val id: Long,
    val referenciaReserva: String,
    val servicioId: Long,
    val rol: Rol,
    val autorNombre: String,
    val resultado: ResultadoViaje,
    val etiquetas: List<EtiquetaInforme>,
    val sucesos: String,
    val observaciones: String?,
    val creadoEn: String,
    val actualizadoEn: String
)

data class InformesViaje(
    val referenciaReserva: String,
    val puedeRedactar: Boolean,
    val conductor: InformeAporte?,
    val guia: InformeAporte?
) {
    val cantidadAportes: Int
        get() = (if (conductor != null) 1 else 0) + (if (guia != null) 1 else 0)

    fun aporteDe(rol: Rol): InformeAporte? = when (rol) {
        Rol.CONDUCTOR -> conductor
        Rol.GUIA -> guia
        Rol.ADMINISTRADOR -> null
    }
}

data class ResumenInformeReserva(
    val referenciaReserva: String,
    val total: Int,
    val tieneConductor: Boolean,
    val tieneGuia: Boolean
)

/** Reglas puras para el informe final post-viaje (usadas en ViewModel, UI y tests). */
object ReglasInforme {

    const val MAX_SUCESOS = 1000
    const val MAX_OBSERVACIONES = 500

    fun validarSucesos(texto: String): Boolean {
        val limpio = texto.trim()
        return limpio.isNotEmpty() && limpio.length <= MAX_SUCESOS
    }

    fun validarObservaciones(texto: String): Boolean = texto.trim().length <= MAX_OBSERVACIONES

    /**
     * Indica si la tarjeta del informe debe mostrarse en el detalle del servicio:
     * - Administrador: siempre (para revisar si ya hay informes).
     * - Conductor / Guía: solo después de completar el check-out.
     */
    fun debeMostrarTarjeta(rol: Rol, checkin: CheckinServicio?): Boolean = when (rol) {
        Rol.ADMINISTRADOR -> true
        Rol.CONDUCTOR, Rol.GUIA -> checkin?.finalizado == true
    }

    /** Datos vacíos de respaldo para servicios de ejemplo (sin API). */
    fun vacio(servicio: Servicio, puedeRedactar: Boolean = false): InformesViaje = InformesViaje(
        referenciaReserva = NecesidadRepository.referenciaDe(servicio),
        puedeRedactar = puedeRedactar,
        conductor = null,
        guia = null
    )
}
