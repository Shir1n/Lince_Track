package com.example.lince_track.data

import java.time.LocalDate
import java.time.LocalTime
import java.time.Month
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

enum class EstadoServicio {
    PENDIENTE,
    ACEPTADO,
    RECHAZADO
}

data class Servicio(
    val id: String,
    val titulo: String,
    val origen: String,
    val destino: String,
    val fecha: LocalDate,
    val horaInicio: LocalTime,
    val horaFin: LocalTime,
    val pasajeros: Int,
    val nombresPasajeros: List<String>,
    val idiomaTour: String,
    val liderGrupo: String,
    val fonoLider: String,
    val notasGrupo: String,
    val guia: String,
    val conductor: String,
    val tarifa: Int,
    val estado: EstadoServicio,
    val reserva: String,
    /** TRANSFER, GUIDED_SERVICE o EXCURSION (vacío en datos antiguos). */
    val tipo: String = "",
    /** StatusPL de la API: CF, RQ, DL, CX o null si no hay staff asignado. */
    val statusPL: String? = null,
    /** true si horaFin fue estimada (la API solo entrega la hora de pickup). */
    val horaFinEstimada: Boolean = false,
    /** true si la descripción dice "día completo": no se muestra hora de término, porque la API no la trae. */
    val diaCompleto: Boolean = false,
    /** Código del idioma que pide la API (ES, EN, PT, DE, FR); vacío si no lo exige. */
    val idiomaCodigo: String = "",
    /** Pasajeros adultos y niños según la API (`pax`); su suma es [pasajeros]. */
    val adultos: Int = 0,
    val ninos: Int = 0,
    /** Estado de la reserva en Southbound: CF, RQ, WL o XX (vacío si no viene). */
    val estadoReserva: String = "",
    /** Cuándo Southbound cambió la asignación por última vez (hora de Chile); null si no lo informa. */
    val actualizadoApi: java.time.LocalDateTime? = null,
    /** El servicio ya aceptado que choca con este horario: no se puede tomar ni confirmar (ver ReglasTope). */
    val topeCon: Servicio? = null,
    /** Vehículo asignado; la API lo trae solo en TRANSFER y EXCURSION. */
    val vehiculo: VehiculoServicio? = null,
    /** true si la API lo marca cancelado (XX): ya no se puede reasignar. */
    val cancelado: Boolean = false,
    /** Id en la API de quien trae asignado: transportista o guía según el tipo. */
    val responsableId: Long? = null,
    /** true si el administrador eligió a otra persona (ver ReglasAsignacion). */
    val reasignado: Boolean = false,
    /** Teléfono que publicó quien aceptó este servicio (vacío si no hay). */
    val telefonoResponsable: String = "",
    /** Teléfono de la otra persona del tour, una vez que aceptó (vacío si no hay). */
    val telefonoCompanero: String = "",
    /** Cuenta e id en la API de quien aceptó este servicio, según lo que publicó (null si no hay). */
    val uidResponsable: String? = null,
    val idApiResponsable: Long? = null,
    /** Cuenta e id en la API de la otra persona del tour, una vez que aceptó: para ver su perfil. */
    val uidCompanero: String? = null,
    val idApiCompanero: Long? = null,
    /** Agencia (cliente de Southbound) que vendió el servicio; vacío si la API no la trae. */
    val agencia: String = "",
    val agenciaPais: String = "",
    val agenciaId: Long? = null,
    /**
     * true si es el cupo del otro rol de una línea sola de la API (el guía de un transfer, por ejemplo): su id lleva
     * el sufijo "-G" o "-C" (ver ReglasBolsa).
     */
    val cupoExtra: Boolean = false,
    /** true si está libre en la bolsa: cualquiera de ese rol lo puede tomar. */
    val enBolsa: Boolean = false,
    /** Hasta cuándo es solo de esta persona, que lo tiene asignado (null si no hay plazo). */
    val plazoAceptar: java.time.Instant? = null
)

/** Id del servicio en la API de Southbound y en el backend propio (sin el sufijo de un cupo extra). */
val Servicio.idApi: Long?
    get() = ReglasBolsa.idApi(id)

data class VehiculoServicio(
    val patente: String,
    /** SEDAN, VAN, MINIBUS o BUS. */
    val tipo: String,
    val capacidad: Int
)

private val LOCALE_CHILE = Locale.forLanguageTag("es-CL")
private val fechaFormatterEs = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", LOCALE_CHILE)
private val fechaCortaFormatterEs = DateTimeFormatter.ofPattern("d 'de' MMMM", LOCALE_CHILE)
private val fechaFormatterEn = DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.ENGLISH)
private val fechaCortaFormatterEn = DateTimeFormatter.ofPattern("MMMM d", Locale.ENGLISH)

/** Quién atiende el servicio: los guiados llevan solo guía; el resto, solo transportista. */
val Servicio.responsable: String
    get() = if (esGuiado) guia else conductor

val Servicio.esGuiado: Boolean
    get() = tipo == "GUIDED_SERVICE"

/** Hora en 12 horas con AM o PM ("8:30 AM", "1:30 PM", "12:00 AM" a medianoche), para no confundir la mañana con la tarde. */
fun formatHora(hora: LocalTime): String {
    val hora12 = if (hora.hour % 12 == 0) 12 else hora.hour % 12
    return "%d:%02d %s".format(hora12, hora.minute, if (hora.hour < 12) "AM" else "PM")
}

fun formatFecha(fecha: LocalDate, locale: Locale = LOCALE_CHILE): String =
    fecha.format(if (locale.language == "en") fechaFormatterEn else fechaFormatterEs)

fun formatFechaCorta(fecha: LocalDate, locale: Locale = LOCALE_CHILE): String =
    fecha.format(if (locale.language == "en") fechaCortaFormatterEn else fechaCortaFormatterEs)

/** Nombre del mes con mayúscula inicial, por ejemplo "Noviembre" o "November". */
fun formatNombreMes(mes: Month, locale: Locale = LOCALE_CHILE): String =
    mes.getDisplayName(TextStyle.FULL, locale).replaceFirstChar { it.titlecase(locale) }

fun formatPrecioCLP(monto: Int): String =
    "$" + monto.toString().reversed().chunked(3).joinToString(".").reversed()
