package com.example.lince_track.data

import com.example.lince_track.data.remote.BloqueoApi
import com.example.lince_track.data.remote.BloqueoApiClient
import com.example.lince_track.data.remote.aBloqueoApiException
import com.example.lince_track.data.remote.dto.NecesidadDto
import com.example.lince_track.data.remote.dto.NecesidadSolicitudDto
import kotlinx.coroutines.CancellationException
import java.time.LocalDate

/**
 * Qué atención especial necesita un pasajero. Los códigos son los del backend. ALERGIA es alimentaria; SALUD, lo que
 * puede ser una emergencia (medicamentos, picaduras, diabetes). Al conductor de un tour con guía el backend no le envía
 * ALERGIA, ALIMENTACION ni IDIOMA: los atiende el guía.
 */
enum class TipoNecesidad {
    MOVILIDAD_REDUCIDA, SALUD, ALERGIA, ALIMENTACION, IDIOMA, OTRO;

    companion object {
        /** Un código desconocido (si el backend agrega uno) se muestra como OTRO en vez de fallar. */
        fun desde(codigo: String): TipoNecesidad = entries.firstOrNull { it.name == codigo.trim() } ?: OTRO
    }
}

/** Pasajero con atención especial en la reserva de un servicio. */
data class NecesidadPasajero(
    val id: Long,
    val pasajero: String,
    val tipo: TipoNecesidad,
    val detalle: String,
    /** Último día en que se muestra; null si el backend no lo envió. */
    val venceEl: LocalDate?,
    /** Pasajero de la lista al que pertenece; null si se registró sin lista. */
    val pasajeroId: Long? = null
)

/** Reserva con pasajeros que necesitan atención especial, sin el detalle (para marcar servicios en listas). */
data class ResumenNecesidad(val cantidad: Int, val tipos: List<TipoNecesidad>)

/**
 * Necesidades especiales de los pasajeros (movilidad reducida, alergias, idioma...), guardadas en el backend propio
 * porque la API de Southbound no trae la lista de pasajeros. Coordinación las registra; el conductor y el guía las ven
 * mientras atienden el servicio. Pueden ser datos de salud: nunca se escriben en LinceLogger.
 *
 * Recibe la API por el constructor para probarlo con MockK.
 */
class NecesidadRepository(
    private val api: BloqueoApi = BloqueoApiClient.api
) {

    suspend fun listar(servicioId: String): Result<List<NecesidadPasajero>> {
        // Los servicios de ejemplo (sin clave de la API) no existen en el backend.
        val id = ReglasBolsa.idApi(servicioId) ?: return Result.success(emptyList())
        return try {
            Result.success(api.necesidades(id).map { it.aDominio() })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val error = e.aBloqueoApiException()
            // 404: el backend no encuentra el servicio en la API (p. ej., datos de ejemplo): no hay necesidades.
            if (error.codigoHttp == 404) Result.success(emptyList()) else Result.failure(error)
        }
    }

    suspend fun registrar(
        servicioId: String,
        pasajero: String,
        tipo: TipoNecesidad,
        detalle: String,
        pasajeroId: Long? = null
    ): Result<NecesidadPasajero> {
        val id = ReglasBolsa.idApi(servicioId)
            ?: return Result.failure(IllegalArgumentException("Servicio de ejemplo: no se puede registrar."))
        return try {
            Result.success(
                api.registrarNecesidad(id, NecesidadSolicitudDto(pasajero.trim(), tipo.name, detalle.trim(), pasajeroId)).aDominio()
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e.aBloqueoApiException())
        }
    }

    suspend fun eliminar(id: Long): Result<Unit> = try {
        api.eliminarNecesidad(id)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        val error = e.aBloqueoApiException()
        // Si ya no existe (otra persona la borró o venció), el resultado es el mismo.
        if (error.codigoHttp == 404) Result.success(Unit) else Result.failure(error)
    }

    /** Solo administrador: por referencia de reserva (sin "#"), las que tienen necesidades vigentes. */
    suspend fun resumen(): Result<Map<String, ResumenNecesidad>> = try {
        Result.success(
            api.resumenNecesidades()
                .filter { it.referenciaReserva.isNotBlank() && it.cantidad > 0 }
                .associate { r ->
                    r.referenciaReserva.trim() to ResumenNecesidad(r.cantidad, r.tipos.map(TipoNecesidad::desde).distinct())
                }
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e.aBloqueoApiException())
    }

    companion object {
        const val MAX_PASAJERO = 80
        const val MAX_DETALLE = 200

        /** Referencia de la reserva de un servicio, como la guarda el backend (Servicio.reserva viene con "#"). */
        fun referenciaDe(servicio: Servicio): String = servicio.reserva.removePrefix("#").trim()
    }
}

internal fun NecesidadDto.aDominio() = NecesidadPasajero(
    id = id,
    pasajero = pasajero,
    tipo = TipoNecesidad.desde(tipo),
    detalle = detalle,
    venceEl = venceEl?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
    pasajeroId = pasajeroId
)
