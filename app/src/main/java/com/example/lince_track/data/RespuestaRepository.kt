package com.example.lince_track.data

import com.example.lince_track.util.LinceLogger
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/**
 * Respuestas a los servicios (aceptar/rechazar), guardadas en Firestore porque la API
 * de Southbound es de solo lectura. Cada persona tiene una por servicio.
 */
object RespuestaRepository {

    private const val TAG = "RESPUESTAS"
    private const val COLECCION = "respuestas"
    private const val COLECCION_ESTADOS = "estadosServicio"

    /** Firestore real; los tests lo reemplazan por uno simulado con MockK. */
    internal val firestoreReemplazable = Reemplazable { FirebaseFirestore.getInstance() }
    private val firestore get() = firestoreReemplazable.valor

    /**
     * Respuestas de la más antigua a la más reciente. Con [uid] trae solo las de esa persona; con
     * null, todas (solo el administrador tiene permiso). Incluye al instante las que aún no
     * llegan al servidor (por ejemplo, sin conexión).
     */
    fun observar(uid: String?): Flow<List<RespuestaServicio>> = callbackFlow {
        val coleccion = firestore.collection(COLECCION)
        val consulta = if (uid != null) coleccion.whereEqualTo("uid", uid) else coleccion
        val registro = consulta
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    LinceLogger.e(TAG, "No se pudieron leer las respuestas (${error.code})", error)
                    return@addSnapshotListener
                }
                val respuestas = snapshot?.documents.orEmpty().mapNotNull { documento ->
                    val servicioId = documento.getString("servicioId")
                    val estado = when (documento.getString("estado")) {
                        "aceptado" -> EstadoServicio.ACEPTADO
                        "rechazado" -> EstadoServicio.RECHAZADO
                        else -> null
                    }
                    if (servicioId != null && estado != null) {
                        RespuestaServicio(
                            servicioId = servicioId,
                            estado = estado,
                            motivo = MotivoRechazo.desde(documento.getString("motivo")),
                            observaciones = documento.getString("observaciones").orEmpty(),
                            respondidoEn = documento.getTimestamp("respondidoEn")?.toDate()?.time,
                            uid = documento.getString("uid")
                        )
                    } else {
                        null
                    }
                }
                trySend(respuestas.sortedBy { it.respondidoEn ?: Long.MAX_VALUE })
            }
        awaitClose { registro.remove() }
    }

    /**
     * Estado publicado de cada servicio desde la fecha [desde] (AAAA-MM-DD): id del servicio →
     * estado, nombre y teléfono. Es lo que ve la otra persona del tour; no incluye motivo ni observaciones.
     */
    fun observarEstados(desde: String): Flow<Map<String, RespuestaServicio>> = callbackFlow {
        val registro = firestore.collection(COLECCION_ESTADOS)
            .whereGreaterThanOrEqualTo("fecha", desde)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    LinceLogger.e(TAG, "No se pudieron leer los estados (${error.code})", error)
                    return@addSnapshotListener
                }
                val estados = snapshot?.documents.orEmpty().mapNotNull { documento ->
                    val estado = when (documento.getString("estado")) {
                        "aceptado" -> EstadoServicio.ACEPTADO
                        "rechazado" -> EstadoServicio.RECHAZADO
                        else -> null
                    }
                    estado?.let {
                        RespuestaServicio(
                            servicioId = documento.id,
                            estado = it,
                            nombre = documento.getString("nombre"),
                            uid = documento.getString("uid"),
                            telefono = documento.getString("telefono"),
                            idApi = (documento.get("idApi") as? Number)?.toLong()
                        )
                    }
                }
                trySend(estados.associateBy { it.servicioId })
            }
        awaitClose { registro.remove() }
    }

    /**
     * Guarda la respuesta y publica el estado para la otra persona del tour, ambos o ninguno.
     * @return true si el servidor la confirmó; false si sigue en cola por falta de conexión.
     */
    suspend fun guardar(
        uid: String,
        rol: Rol,
        nombre: String,
        telefono: String,
        servicioId: String,
        fecha: String,
        estado: EstadoServicio,
        motivo: MotivoRechazo? = null,
        observaciones: String = "",
        idApi: Long? = null
    ): Boolean {
        val codigoEstado = if (estado == EstadoServicio.RECHAZADO) "rechazado" else "aceptado"
        val datos = buildMap<String, Any> {
            put("uid", uid)
            put("servicioId", servicioId)
            put("rol", rol.id)
            put("estado", codigoEstado)
            put("respondidoEn", FieldValue.serverTimestamp())
            if (motivo != null) {
                put("motivo", motivo.codigo)
                put("observaciones", observaciones)
            }
        }
        val estadoCompartido = buildMap<String, Any> {
            put("uid", uid)
            put("servicioId", servicioId)
            put("rol", rol.id)
            put("nombre", nombre)
            put("telefono", telefono)
            put("estado", codigoEstado)
            put("fecha", fecha)
            put("actualizadoEn", FieldValue.serverTimestamp())
            // Para que la otra persona del tour vea su perfil de Southbound (evaluación, idiomas o vehículo).
            if (idApi != null) put("idApi", idApi)
        }
        return firestore.batch()
            .set(firestore.collection(COLECCION).document("${uid}_$servicioId"), datos)
            .set(firestore.collection(COLECCION_ESTADOS).document(servicioId), estadoCompartido)
            .commit()
            .confirmada()
    }
}
