package com.example.lince_track.data

import com.example.lince_track.data.remote.BloqueoApi
import com.example.lince_track.data.remote.BloqueoApiClient
import com.example.lince_track.data.remote.BloqueoApiException
import com.example.lince_track.data.remote.aBloqueoApiException
import com.example.lince_track.data.remote.dto.CupoDto
import com.example.lince_track.data.remote.dto.CupoSolicitudDto
import kotlinx.coroutines.CancellationException
import java.time.Instant
import java.time.LocalDate

/**
 * Bolsa de servicios en el backend propio: qué cupos están libres, reservados o tomados, y aceptar o rechazar uno.
 * El backend decide el plazo y quién llegó primero; además publica lo tomado en Firestore (`cupos/{cupoId}`).
 *
 * Recibe la API por el constructor para probarlo con MockK.
 */
class CupoRepository(
    private val api: BloqueoApi = BloqueoApiClient.api
) {

    /** Cupos de la oficina entre dos fechas (a lo más 45 días), por id del cupo ("3272" o "3272-G"). */
    suspend fun listar(desde: LocalDate, hasta: LocalDate): Result<Map<String, CupoBolsa>> = try {
        Result.success(
            api.cupos(desde.toString(), hasta.toString())
                .mapNotNull { it.aDominio() }
                .associateBy { it.cupoId }
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e.aBloqueoApiException())
    }

    suspend fun aceptar(servicio: Servicio): Result<CupoBolsa?> = enviar(servicio, aceptar = true)

    suspend fun rechazar(servicio: Servicio): Result<CupoBolsa?> = enviar(servicio, aceptar = false)

    private suspend fun enviar(servicio: Servicio, aceptar: Boolean): Result<CupoBolsa?> {
        val id = servicio.idApi
            ?: return Result.failure(BloqueoApiException("Servicio de ejemplo: no está en la bolsa."))
        val solicitud = CupoSolicitudDto(id, claveRol(ReglasBolsa.rolDe(servicio)))
        return try {
            val cupo = if (aceptar) api.aceptarCupo(solicitud) else api.rechazarCupo(solicitud)
            Result.success(cupo.aDominio())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e.aBloqueoApiException())
        }
    }

    companion object {
        /** Códigos del backend que significan que otra persona se adelantó o que ya no se puede tomar. */
        val CODIGOS_NO_DISPONIBLE = setOf("CUPO_TOMADO", "CUPO_RESERVADO", "SERVICIO_CERRADO", "YA_RECHAZADO")

        fun claveRol(rol: Rol): String = if (rol == Rol.GUIA) "guia" else "conductor"

        fun rolDesde(clave: String): Rol? = when (clave.trim()) {
            "guia" -> Rol.GUIA
            "conductor" -> Rol.CONDUCTOR
            else -> null
        }
    }
}

/** null si el backend envía un rol o un estado que esta versión no conoce: ese cupo se ignora. */
internal fun CupoDto.aDominio(): CupoBolsa? {
    val rol = CupoRepository.rolDesde(rol) ?: return null
    val estado = EstadoCupo.desde(estado) ?: return null
    return CupoBolsa(
        cupoId = cupoId,
        rol = rol,
        estado = estado,
        uid = uid?.ifBlank { null },
        nombre = nombre.orEmpty(),
        asignadoIdApi = asignadoIdApi,
        asignadoUid = asignadoUid?.ifBlank { null },
        plazo = plazo?.let { runCatching { Instant.parse(it) }.getOrNull() }
    )
}
