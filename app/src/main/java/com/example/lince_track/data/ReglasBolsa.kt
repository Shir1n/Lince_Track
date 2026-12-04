package com.example.lince_track.data

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** Estado de un cupo en la bolsa, calculado por el backend (`GET /api/cupos`). */
enum class EstadoCupo {
    /** Cualquiera de ese rol lo puede tomar. */
    LIBRE,
    /** Solo lo acepta quien lo tiene asignado, hasta [CupoBolsa.plazo]. */
    RESERVADO,
    /** Alguien lo aceptó. */
    TOMADO,
    /** Cancelado o ya partió sin nadie. */
    CERRADO;

    companion object {
        fun desde(codigo: String): EstadoCupo? = entries.firstOrNull { it.name == codigo.trim() }
    }
}

/**
 * Un cupo de la bolsa: cada servicio tiene uno de conductor y uno de guía.
 *
 * @property cupoId el id del servicio, o con sufijo ("3272-G") si es el cupo del otro rol de una línea sola
 * @property uid quien lo tomó (null si nadie, o si lo confirmó la API y su cuenta no está vinculada)
 * @property asignadoIdApi transportistaId o guiaId de quien lo tiene asignado por la API
 * @property asignadoUid cuenta del reemplazo de Coordinación, si lo hay
 * @property plazo hasta cuándo es solo de quien lo tiene asignado
 */
data class CupoBolsa(
    val cupoId: String,
    val rol: Rol,
    val estado: EstadoCupo,
    val uid: String? = null,
    val nombre: String = "",
    val asignadoIdApi: Long? = null,
    val asignadoUid: String? = null,
    val plazo: Instant? = null
)

/** Lo que ve un conductor o guía: lo suyo (asignado, aceptado o rechazado) y lo que puede tomar de la bolsa. */
data class VistaBolsa(val mios: List<Servicio>, val disponibles: List<Servicio>)

/**
 * Reglas de la bolsa de servicios, sin Android ni Firebase (las mismas de ReglasCupo en el backend).
 *
 * Un tour con traslado propio son dos líneas de la API (la del conductor y la del guía): cada una es el cupo de su
 * rol. Una línea sola (un transfer sin guía, o un guiado sin transporte) lleva también el cupo del otro rol, que en
 * la app es un [Servicio] más con id "<id>-G" o "<id>-C" y [Servicio.cupoExtra] en true.
 *
 * Quien tiene un servicio asignado lo ve reservado hasta el plazo; si no lo acepta a tiempo o lo rechaza, pasa a
 * [VistaBolsa.disponibles] de todos los de ese rol, y el primero que lo acepta se lo queda.
 */
object ReglasBolsa {

    const val SUFIJO_GUIA = "-G"
    const val SUFIJO_CONDUCTOR = "-C"
    private val ZONA = ZoneId.of("America/Santiago")

    /** Id del servicio en la API ("3272-G" → 3272); null si no es numérico (datos de ejemplo antiguos). */
    fun idApi(cupoId: String): Long? =
        cupoId.removeSuffix(SUFIJO_GUIA).removeSuffix(SUFIJO_CONDUCTOR).toLongOrNull()

    /** El rol del cupo que representa el servicio en la app. */
    fun rolDe(servicio: Servicio): Rol = if (servicio.esGuiado) Rol.GUIA else Rol.CONDUCTOR

    /**
     * Agrega a cada línea sin compañera el cupo del otro rol: un transfer solo pasa a tener también cupo de guía, y
     * un guiado solo, cupo de conductor. El cupo nuevo parte sin nadie asignado.
     */
    fun expandir(lineas: List<Servicio>): List<Servicio> {
        val extras = lineas
            .filter { it.id.toLongOrNull() != null && ReglasCompanero.buscar(it, lineas) == null }
            .map { cupoExtra(it) }
        return lineas + extras
    }

    private fun cupoExtra(linea: Servicio): Servicio {
        val base = linea.copy(
            estado = if (linea.cancelado) EstadoServicio.RECHAZADO else EstadoServicio.PENDIENTE,
            statusPL = null,
            responsableId = null,
            reasignado = false,
            telefonoResponsable = "",
            telefonoCompanero = "",
            uidResponsable = null,
            idApiResponsable = null,
            uidCompanero = null,
            idApiCompanero = null,
            cupoExtra = true
        )
        return if (linea.esGuiado) {
            // Un guiado solo: el cupo de conductor no trae vehículo.
            base.copy(id = linea.id + SUFIJO_CONDUCTOR, tipo = TIPO_CONDUCTOR_EXTRA, conductor = ReglasCompanero.SIN_ASIGNAR)
        } else {
            base.copy(id = linea.id + SUFIJO_GUIA, tipo = "GUIDED_SERVICE", guia = ReglasCompanero.SIN_ASIGNAR, vehiculo = null)
        }
    }

    /** Tipo del cupo de conductor que se agrega a un guiado solo (no viene de la API). */
    const val TIPO_CONDUCTOR_EXTRA = "EXCURSION"

    /**
     * Separa los cupos del rol de la persona en lo suyo y lo disponible.
     *
     * @param cupos toda la oficina ya expandida ([expandir]), con las asignaciones y lo publicado aplicado
     * @param bolsa estado de cada cupo según el backend; un cupo que no viene (o una bolsa vacía) se resuelve como
     *   antes de la bolsa: es de quien trae la API o de quien recibió el reemplazo
     * @param publicados lo que publicó en `estadosServicio` quien aceptó o rechazó cada cupo (llega al instante)
     * @param respuestas las respuestas de la persona
     */
    fun separar(
        cupos: List<Servicio>,
        bolsa: Map<String, CupoBolsa>,
        publicados: Map<String, RespuestaServicio>,
        respuestas: Map<String, RespuestaServicio>,
        asignaciones: Map<String, AsignacionServicio>,
        perfil: PerfilUsuario,
        uid: String,
        ahora: Instant
    ): VistaBolsa {
        val rol = perfil.rol
        val miIdApi = if (rol == Rol.GUIA) perfil.guiaId else perfil.transportistaId
        val mios = mutableListOf<Servicio>()
        val disponibles = mutableListOf<Servicio>()

        for (servicio in cupos.filter { rolDe(it) == rol }) {
            val mia = respuestas[servicio.id]
            val publicado = publicados[servicio.id]
            val cupo = bolsa[servicio.id]
            val asignacion = asignaciones[servicio.id]
            val porApi = !servicio.cupoExtra && miIdApi != null && servicio.responsableId == miIdApi

            val tomadoPorOtro = (publicado?.estado == EstadoServicio.ACEPTADO && publicado.uid != null && publicado.uid != uid) ||
                (cupo?.estado == EstadoCupo.TOMADO && cupo.uid != null && cupo.uid != uid) ||
                (cupo?.estado == EstadoCupo.TOMADO && cupo.uid == null && cupo.asignadoIdApi != miIdApi) ||
                (asignacion != null && asignacion.uid != uid)

            when {
                // Lo rechazado queda en su historial, aunque después lo tome otra persona.
                mia?.estado == EstadoServicio.RECHAZADO -> mios += propio(servicio, mia, asignacion, uid, perfil, porApi)
                tomadoPorOtro -> Unit
                mia?.estado == EstadoServicio.ACEPTADO -> mios += propio(servicio, mia, asignacion, uid, perfil, porApi)
                cupo == null -> {
                    // Sin datos de la bolsa: como antes, lo suyo es lo que trae la API o lo que se le reasignó.
                    if (porApi || asignacion?.uid == uid) mios += propio(servicio, mia, asignacion, uid, perfil, porApi)
                }
                cupo.estado == EstadoCupo.CERRADO -> Unit
                cupo.estado == EstadoCupo.TOMADO -> {
                    // Confirmado en la API (CF) para esta persona.
                    if (cupo.uid == uid || (cupo.uid == null && cupo.asignadoIdApi == miIdApi)) {
                        mios += propio(servicio, mia, asignacion, uid, perfil, porApi)
                    }
                }
                else -> {
                    val paraMi = cupo.asignadoUid == uid || (cupo.asignadoUid == null && cupo.asignadoIdApi != null && cupo.asignadoIdApi == miIdApi)
                    val reservado = cupo.estado == EstadoCupo.RESERVADO && cupo.plazo != null && ahora.isBefore(cupo.plazo)
                    when {
                        reservado && paraMi -> mios += propio(servicio, mia, asignacion, uid, perfil, porApi)
                            .copy(estado = EstadoServicio.PENDIENTE, plazoAceptar = cupo.plazo)
                        reservado -> Unit
                        !yaPartio(servicio, ahora) && !servicio.cancelado -> disponibles += libre(servicio)
                    }
                }
            }
        }
        val orden = compareBy<Servicio>({ it.fecha }, { it.horaInicio })
        return VistaBolsa(mios.sortedWith(orden), disponibles.sortedWith(orden))
    }

    /** Lo suyo: el reemplazo, su respuesta y su nombre, igual que antes de la bolsa. */
    private fun propio(
        servicio: Servicio,
        mia: RespuestaServicio?,
        asignacion: AsignacionServicio?,
        uid: String,
        perfil: PerfilUsuario,
        porApi: Boolean
    ): Servicio {
        // Lo tomado de la bolsa no trae el estado de la API de otra persona (su CF o su DL).
        val base = if (porApi || asignacion?.uid == uid) servicio else servicio.copy(estado = EstadoServicio.PENDIENTE)
        val conReemplazo = ReglasAsignacion.aplicar(base, asignacion?.takeIf { it.uid == uid })
        return ReglasCompanero.conNombrePropio(ReglasRespuesta.aplicar(conReemplazo, mia), perfil)
    }

    /** Un cupo de la bolsa: sin el nombre de quien lo tenía asignado, por responder. */
    private fun libre(servicio: Servicio): Servicio {
        val sinResponsable = if (servicio.esGuiado) {
            servicio.copy(guia = ReglasCompanero.SIN_ASIGNAR)
        } else {
            servicio.copy(conductor = ReglasCompanero.SIN_ASIGNAR)
        }
        return sinResponsable.copy(estado = EstadoServicio.PENDIENTE, enBolsa = true, plazoAceptar = null)
    }

    private fun yaPartio(servicio: Servicio, ahora: Instant): Boolean =
        !ahora.isBefore(LocalDateTime.of(servicio.fecha, servicio.horaInicio).atZone(ZONA).toInstant())
}
