package com.example.lince_track.data.remote

import com.example.lince_track.data.remote.dto.BloqueoDto
import com.example.lince_track.data.remote.dto.BloqueoSolicitudDto
import com.example.lince_track.data.remote.dto.CupoDto
import com.example.lince_track.data.remote.dto.CupoSolicitudDto
import com.example.lince_track.data.remote.dto.GeocercaDto
import com.example.lince_track.data.remote.dto.HitoDto
import com.example.lince_track.data.remote.dto.HitoSolicitudDto
import com.example.lince_track.data.remote.dto.NecesidadDto
import com.example.lince_track.data.remote.dto.NecesidadSolicitudDto
import com.example.lince_track.data.remote.dto.AsistenciaSolicitudDto
import com.example.lince_track.data.remote.dto.ListaPasajerosDto
import com.example.lince_track.data.remote.dto.PasajeroDto
import com.example.lince_track.data.remote.dto.PasajeroSolicitudDto
import com.example.lince_track.data.remote.dto.ResumenPasajerosDto
import com.example.lince_track.data.remote.dto.ResumenNecesidadesDto
import com.example.lince_track.data.remote.dto.ParametrosDto
import com.example.lince_track.data.remote.dto.ResumenHitosDto
import kotlinx.serialization.json.JsonElement
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Endpoints del backend propio de Lince: bloqueos de disponibilidad, parámetros, geocercas, hitos y necesidades
 * especiales de los pasajeros.
 */
interface BloqueoApi {

    @GET("api/bloqueos")
    suspend fun listar(): List<BloqueoDto>

    @POST("api/bloqueos")
    suspend fun crear(@Body solicitud: BloqueoSolicitudDto): BloqueoDto

    @DELETE("api/bloqueos/{id}")
    suspend fun eliminar(@Path("id") id: Long)

    @GET("api/parametros")
    suspend fun obtenerParametros(): ParametrosDto

    @GET("api/geocercas")
    suspend fun geocercas(): List<GeocercaDto>

    /** Check-in o check-out: responde 201, o 200 si la clave de idempotencia ya existía. */
    @POST("api/hitos")
    suspend fun registrarHito(@Body solicitud: HitoSolicitudDto): HitoDto

    /** Último hito informado en el servicio (solo administrador); 404 si nadie ha informado. */
    @GET("api/hitos/ultima-posicion")
    suspend fun ultimaPosicion(@Query("servicioId") servicioId: Long): HitoDto

    /** Lo que el backend guarda de la persona del token (Ley 21.719: acceso y portabilidad). */
    @GET("api/privacidad/mis-datos")
    suspend fun misDatos(): JsonElement

    /** Solo el administrador, al aprobar una solicitud de eliminación. */
    @DELETE("api/privacidad/{uid}")
    suspend fun borrarDatos(@Path("uid") uid: String): JsonElement

    /**
     * Puntualidad por persona (solo administrador). Fechas AAAA-MM-DD, ambas incluidas; sin fechas, los últimos 30 días.
     */
    @GET("api/hitos/resumen")
    suspend fun resumenHitos(
        @Query("desde") desde: String? = null,
        @Query("hasta") hasta: String? = null
    ): ResumenHitosDto

    /** Necesidades especiales vigentes de la reserva del servicio (administrador, o quien atiende el servicio). */
    @GET("api/servicios/{servicioId}/necesidades")
    suspend fun necesidades(@Path("servicioId") servicioId: Long): List<NecesidadDto>

    /** Solo el administrador. */
    @POST("api/servicios/{servicioId}/necesidades")
    suspend fun registrarNecesidad(
        @Path("servicioId") servicioId: Long,
        @Body solicitud: NecesidadSolicitudDto
    ): NecesidadDto

    /** Solo el administrador. */
    @DELETE("api/necesidades/{id}")
    suspend fun eliminarNecesidad(@Path("id") id: Long)

    /** Solo el administrador: qué reservas tienen necesidades vigentes, sin el detalle. */
    @GET("api/necesidades/resumen")
    suspend fun resumenNecesidades(): List<ResumenNecesidadesDto>

    /** Cupos de la bolsa de la oficina entre dos fechas (AAAA-MM-DD, ambas incluidas, a lo más 45 días). */
    @GET("api/cupos")
    suspend fun cupos(@Query("desde") desde: String, @Query("hasta") hasta: String): List<CupoDto>

    /** 409 CUPO_TOMADO, CUPO_RESERVADO, YA_RECHAZADO o SERVICIO_CERRADO si no se puede. */
    @POST("api/cupos/aceptar")
    suspend fun aceptarCupo(@Body solicitud: CupoSolicitudDto): CupoDto

    @POST("api/cupos/rechazar")
    suspend fun rechazarCupo(@Body solicitud: CupoSolicitudDto): CupoDto

    /** Pasajeros de la reserva del servicio, con sus necesidades y si subieron (administrador o quien lo atiende). */
    @GET("api/servicios/{servicioId}/pasajeros")
    suspend fun pasajeros(@Path("servicioId") servicioId: Long): ListaPasajerosDto

    /** Solo el administrador. 409 SIN_CUPO si ya están todos los de la reserva. */
    @POST("api/servicios/{servicioId}/pasajeros")
    suspend fun agregarPasajero(
        @Path("servicioId") servicioId: Long,
        @Body solicitud: PasajeroSolicitudDto
    ): PasajeroDto

    /** Solo el administrador. */
    @PUT("api/pasajeros/{id}")
    suspend fun actualizarPasajero(@Path("id") id: Long, @Body solicitud: PasajeroSolicitudDto): PasajeroDto

    /** Solo el administrador; borra también sus necesidades. */
    @DELETE("api/pasajeros/{id}")
    suspend fun eliminarPasajero(@Path("id") id: Long)

    /** El día del servicio: quien lo atiende o el administrador marca si el pasajero subió. */
    @PUT("api/servicios/{servicioId}/pasajeros/{pasajeroId}/asistencia")
    suspend fun marcarAsistencia(
        @Path("servicioId") servicioId: Long,
        @Path("pasajeroId") pasajeroId: Long,
        @Body solicitud: AsistenciaSolicitudDto
    ): ListaPasajerosDto

    /** Solo el administrador: cuántos pasajeros hay cargados por reserva, sin nombres. */
    @GET("api/pasajeros/resumen")
    suspend fun resumenPasajeros(): List<ResumenPasajerosDto>

    /** Informe final post-viaje consolidado de la reserva (conductor y guía). */
    @GET("api/servicios/{servicioId}/informes")
    suspend fun informes(@Path("servicioId") servicioId: Long): com.example.lince_track.data.remote.dto.InformesServicioDto

    /** Crea o actualiza el aporte del rol autenticado (requiere check-out previo; 409 CHECKOUT_PENDIENTE si falta). */
    @PUT("api/servicios/{servicioId}/informes")
    suspend fun guardarInforme(
        @Path("servicioId") servicioId: Long,
        @Body solicitud: com.example.lince_track.data.remote.dto.InformeSolicitudDto
    ): com.example.lince_track.data.remote.dto.InformesServicioDto

    /** Solo el administrador: todos los informes post-viaje ordenados del más reciente al más antiguo. */
    @GET("api/informes")
    suspend fun listarInformes(): List<com.example.lince_track.data.remote.dto.InformeDto>

    /** Solo el administrador: cuántos informes hay cargados por reserva, sin los textos. */
    @GET("api/informes/resumen")
    suspend fun resumenInformes(): List<com.example.lince_track.data.remote.dto.ResumenInformeDto>
}
