package com.example.lince_track.data

import com.example.lince_track.data.remote.BloqueoApi
import com.example.lince_track.data.remote.BloqueoApiClient
import com.example.lince_track.data.remote.aBloqueoApiException
import com.example.lince_track.data.remote.dto.InformeDto
import com.example.lince_track.data.remote.dto.InformeSolicitudDto
import com.example.lince_track.data.remote.dto.InformesServicioDto
import kotlinx.coroutines.CancellationException

/**
 * Informes finales post-viaje guardados en el backend propio por reserva (conductor + guía).
 * Nunca se escriben relatos ni observaciones en LinceLogger.
 */
class InformeRepository(
    private val api: BloqueoApi = BloqueoApiClient.api
) {

    suspend fun obtener(servicio: Servicio, tieneCheckOutLocal: Boolean = false): Result<InformesViaje> {
        val id = ReglasBolsa.idApi(servicio.id)
            ?: return Result.success(ReglasInforme.vacio(servicio, puedeRedactar = tieneCheckOutLocal))
        return llamar(
            alNoExistir = { Result.success(ReglasInforme.vacio(servicio, puedeRedactar = tieneCheckOutLocal)) }
        ) { api.informes(id).aDominio() }
    }

    suspend fun guardar(
        servicioId: String,
        resultado: ResultadoViaje,
        etiquetas: List<EtiquetaInforme>,
        sucesos: String,
        observaciones: String?,
        autorNombre: String?
    ): Result<InformesViaje> {
        val id = ReglasBolsa.idApi(servicioId)
            ?: return Result.failure(IllegalArgumentException("Servicio de ejemplo: no se puede guardar en el servidor."))
        val solicitud = InformeSolicitudDto(
            resultado = resultado.name,
            etiquetas = etiquetas.distinct().map { it.name },
            sucesos = sucesos.trim(),
            observaciones = observaciones?.trim()?.takeIf { it.isNotEmpty() },
            autorNombre = autorNombre?.trim()?.takeIf { it.isNotEmpty() }
        )
        return llamar { api.guardarInforme(id, solicitud).aDominio() }
    }

    /** Solo administrador: todos los informes post-viaje ordenados del más reciente al más antiguo. */
    suspend fun listarTodos(): Result<List<InformeAporte>> = llamar {
        api.listarInformes().map { it.aDominio() }
    }

    /** Solo administrador: por referencia de reserva (sin "#"), resumen de informes cargados. */
    suspend fun resumen(): Result<Map<String, ResumenInformeReserva>> = llamar {
        api.resumenInformes()
            .filter { it.referenciaReserva.isNotBlank() && it.total > 0 }
            .associate {
                val ref = it.referenciaReserva.trim()
                ref to ResumenInformeReserva(
                    referenciaReserva = ref,
                    total = it.total,
                    tieneConductor = it.tieneConductor,
                    tieneGuia = it.tieneGuia
                )
            }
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
}

private fun InformeDto.aDominio() = InformeAporte(
    id = id,
    referenciaReserva = referenciaReserva,
    servicioId = servicioId,
    rol = if (rol.equals("GUIA", ignoreCase = true)) Rol.GUIA else Rol.CONDUCTOR,
    autorNombre = autorNombre,
    resultado = ResultadoViaje.desde(resultado),
    etiquetas = etiquetas.mapNotNull { EtiquetaInforme.desde(it) },
    sucesos = sucesos,
    observaciones = observaciones?.takeIf { it.isNotBlank() },
    creadoEn = creadoEn,
    actualizadoEn = actualizadoEn
)

private fun InformesServicioDto.aDominio() = InformesViaje(
    referenciaReserva = referenciaReserva,
    puedeRedactar = puedeRedactar,
    conductor = conductor?.aDominio(),
    guia = guia?.aDominio()
)
