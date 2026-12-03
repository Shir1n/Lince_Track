package com.example.lince_track.data

import com.example.lince_track.data.remote.BloqueoApi
import com.example.lince_track.data.remote.BloqueoApiClient
import com.example.lince_track.data.remote.aBloqueoApiException
import com.example.lince_track.data.remote.dto.AsistenciaSolicitudDto
import com.example.lince_track.data.remote.dto.ListaPasajerosDto
import com.example.lince_track.data.remote.dto.PasajeroDto
import com.example.lince_track.data.remote.dto.PasajeroSolicitudDto
import kotlinx.coroutines.CancellationException

/**
 * Lista de pasajeros de cada reserva, guardada en el backend propio mientras la API de Southbound no la traiga (solo
 * trae cuántos son y el nombre del principal). Coordinación la carga; el conductor y el guía la ven y marcan quién
 * subió. Nunca se escriben nombres ni notas en LinceLogger.
 *
 * Recibe la API por el constructor para probarlo con MockK.
 */
class PasajeroRepository(
    private val api: BloqueoApi = BloqueoApiClient.api
) {

    suspend fun listar(servicio: Servicio): Result<ListaPasajeros> {
        // Los servicios de ejemplo (sin clave de la API) no existen en el backend.
        val id = ReglasBolsa.idApi(servicio.id) ?: return Result.success(ReglasPasajeros.deEjemplo(servicio))
        return llamar(
            alNoExistir = { Result.success(ReglasPasajeros.deEjemplo(servicio)) }
        ) { api.pasajeros(id).aDominio() }
    }

    suspend fun agregar(servicioId: String, nombre: String, tipo: TipoPasajero, nota: String?): Result<PasajeroReserva> {
        val id = ReglasBolsa.idApi(servicioId)
            ?: return Result.failure(IllegalArgumentException("Servicio de ejemplo: no se puede registrar."))
        return llamar { api.agregarPasajero(id, solicitud(nombre, tipo, nota)).aDominio() }
    }

    suspend fun actualizar(id: Long, nombre: String, tipo: TipoPasajero, nota: String?): Result<PasajeroReserva> =
        llamar { api.actualizarPasajero(id, solicitud(nombre, tipo, nota)).aDominio() }

    /** Si ya no existe (otra persona lo borró o venció), el resultado es el mismo. */
    suspend fun eliminar(id: Long): Result<Unit> = llamar(alNoExistir = { Result.success(Unit) }) {
        api.eliminarPasajero(id)
    }

    suspend fun marcarAsistencia(servicioId: String, pasajeroId: Long, subio: Boolean): Result<ListaPasajeros> {
        val id = ReglasBolsa.idApi(servicioId)
            ?: return Result.failure(IllegalArgumentException("Servicio de ejemplo: no se puede marcar."))
        return llamar { api.marcarAsistencia(id, pasajeroId, AsistenciaSolicitudDto(subio)).aDominio() }
    }

    /** Solo administrador: por referencia de reserva (sin "#"), cuántos pasajeros hay cargados. */
    suspend fun resumen(): Result<Map<String, Int>> = llamar {
        api.resumenPasajeros()
            .filter { it.referenciaReserva.isNotBlank() && it.cargados > 0 }
            .associate { it.referenciaReserva.trim() to it.cargados }
    }

    private suspend fun <T> llamar(
        alNoExistir: (() -> Result<T>)? = null,
        bloque: suspend () -> T
    ): Result<T> = try {
        Result.success(bloque())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        val error = e.aBloqueoApiException()
        if (error.codigoHttp == 404 && alNoExistir != null) alNoExistir() else Result.failure(error)
    }

    private fun solicitud(nombre: String, tipo: TipoPasajero, nota: String?) =
        PasajeroSolicitudDto(nombre.trim(), tipo.name, nota?.trim()?.takeIf { it.isNotEmpty() })

    companion object {
        const val ORIGEN_API = "API"
    }
}

private fun PasajeroDto.aDominio() = PasajeroReserva(
    id = id,
    nombre = nombre,
    tipo = TipoPasajero.desde(tipo),
    nota = nota?.takeIf { it.isNotBlank() },
    deLaApi = origen == PasajeroRepository.ORIGEN_API,
    subio = subio,
    necesidades = necesidades.map { it.aDominio() }
)

private fun ListaPasajerosDto.aDominio() = ListaPasajeros(
    adultos = adultos,
    ninos = ninos,
    total = total,
    principal = principal?.takeIf { it.isNotBlank() },
    pasajeros = pasajeros.map { it.aDominio() },
    sinPasajero = sinPasajero.map { it.aDominio() },
    deLaApi = fuente == PasajeroRepository.ORIGEN_API,
    puedeMarcar = puedeMarcar,
    ocultas = ocultas.coerceAtLeast(0)
)
