package com.example.lince_track.data

/** Adulto o niño, como separa la API en `pax`. */
enum class TipoPasajero {
    ADULTO, NINO;

    companion object {
        /** Un código desconocido se muestra como adulto en vez de fallar. */
        fun desde(codigo: String): TipoPasajero = if (codigo.trim() == NINO.name) NINO else ADULTO
    }
}

/** Un pasajero de la reserva con sus necesidades especiales y si subió en este tramo. */
data class PasajeroReserva(
    val id: Long,
    val nombre: String,
    val tipo: TipoPasajero,
    val nota: String? = null,
    /** Vino de la API de Southbound: no se edita a mano (salvo la nota). */
    val deLaApi: Boolean = false,
    val subio: Boolean = false,
    val necesidades: List<NecesidadPasajero> = emptyList()
)

/**
 * Pasajeros de la reserva de un servicio. [adultos], [ninos] y [total] son lo que dice la API; [pasajeros], lo
 * cargado (por Coordinación o, en el futuro, desde la API).
 */
data class ListaPasajeros(
    val adultos: Int = 0,
    val ninos: Int = 0,
    val total: Int = 0,
    /** Pasajero principal según la API: se sugiere al cargar el primero. */
    val principal: String? = null,
    val pasajeros: List<PasajeroReserva> = emptyList(),
    /** Necesidades registradas antes de que existiera la lista. */
    val sinPasajero: List<NecesidadPasajero> = emptyList(),
    val deLaApi: Boolean = false,
    /** Hoy es el día del servicio: se puede marcar quién subió. */
    val puedeMarcar: Boolean = false,
    /** Servicio de ejemplo (sin clave de la API): solo nombres, sin backend. */
    val ejemplo: Boolean = false,
    /** Necesidades que atiende el guía y el backend no le envía al conductor (solo cuántas). */
    val ocultas: Int = 0
) {
    val subieron: Int get() = pasajeros.count { it.subio }
    val esperados: Int get() = maxOf(total, pasajeros.size)
}

/** Cupos de la reserva y la lista de los servicios de ejemplo. Sin Android, para probarla sola. */
object ReglasPasajeros {

    const val MAX_NOMBRE = 80
    const val MAX_NOTA = 200

    /** Lo mismo que valida el backend: si adultos y niños suman el total, se respeta cada uno; sin total, no hay límite. */
    fun hayCupo(lista: ListaPasajeros, tipo: TipoPasajero, sinContar: Long? = null): Boolean {
        if (lista.deLaApi || lista.ejemplo) return false
        if (lista.total <= 0) return true
        val cargados = lista.pasajeros.filter { it.id != sinContar }
        if (cargados.size >= lista.total) return false
        if (lista.adultos + lista.ninos != lista.total) return true
        val maximo = if (tipo == TipoPasajero.NINO) lista.ninos else lista.adultos
        return cargados.count { it.tipo == tipo } < maximo
    }

    /** Cuántos faltan por cargar de cada tipo (si la API no separa adultos y niños, todo cuenta como adulto). */
    fun faltan(lista: ListaPasajeros): Pair<Int, Int> {
        if (lista.total <= 0) return 0 to 0
        if (lista.adultos + lista.ninos != lista.total) return maxOf(0, lista.total - lista.pasajeros.size) to 0
        val adultos = lista.pasajeros.count { it.tipo == TipoPasajero.ADULTO }
        val ninos = lista.pasajeros.count { it.tipo == TipoPasajero.NINO }
        return maxOf(0, lista.adultos - adultos) to maxOf(0, lista.ninos - ninos)
    }

    /** El tipo que conviene proponer al agregar: adulto si falta alguno, si no niño. */
    fun tipoSugerido(lista: ListaPasajeros): TipoPasajero =
        if (hayCupo(lista, TipoPasajero.ADULTO)) TipoPasajero.ADULTO else TipoPasajero.NINO

    /** Nombre que se propone para el primero: el principal de la reserva, si aún no está cargado. */
    fun nombreSugerido(lista: ListaPasajeros): String {
        val principal = lista.principal?.trim().orEmpty()
        if (principal.isEmpty() || lista.pasajeros.any { it.nombre.equals(principal, ignoreCase = true) }) return ""
        return principal
    }

    /** Servicios de ejemplo: los nombres que trae el servicio, solo para leer. */
    fun deEjemplo(servicio: Servicio): ListaPasajeros = ListaPasajeros(
        adultos = servicio.pasajeros,
        total = servicio.pasajeros,
        principal = servicio.nombresPasajeros.firstOrNull(),
        pasajeros = servicio.nombresPasajeros.filter { it.isNotBlank() }.mapIndexed { i, nombre ->
            PasajeroReserva(id = -(i + 1L), nombre = nombre, tipo = TipoPasajero.ADULTO)
        },
        ejemplo = true
    )
}
