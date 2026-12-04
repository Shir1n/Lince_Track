package com.example.lince_track.data

import androidx.annotation.StringRes
import com.example.lince_track.R
import com.example.lince_track.data.remote.BloqueoApiException
import com.example.lince_track.data.remote.LinceApiClient
import com.example.lince_track.data.remote.aLinceApiException
import com.example.lince_track.data.servicios.ApiServiciosDataSource
import com.example.lince_track.data.servicios.FakeServiciosDataSource
import com.example.lince_track.data.servicios.FiltroServicios
import com.example.lince_track.data.servicios.ServicioMapper
import com.example.lince_track.data.servicios.ServiciosDataSource
import com.example.lince_track.util.ErrorTraducible
import com.example.lince_track.util.LinceLogger
import com.example.lince_track.util.UiText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant

/**
 * Fuente de datos única de servicios para las pantallas.
 *
 * - Los servicios vienen de la API de Southbound (solo lectura). Si no hay clave en
 *   local.properties (LINCE_API_KEY), se usan datos de ejemplo con la misma forma.
 * - Solo se cargan con sesión iniciada y según el perfil del usuario (AuthRepository);
 *   al cerrar sesión se borra todo.
 * - Aceptar/rechazar se guarda en Firestore (la API no permite escribir); ver RespuestaRepository.
 */
object ServicioRepository {

    private const val CUENTA_SIN_VINCULAR =
        "Tu cuenta aún no está vinculada. Contacta al administrador."
    private const val RESPUESTA_EN_COLA =
        "Sin conexión: se enviará al recuperar la señal."
    private const val SIN_SESION = Int.MAX_VALUE
    /** Primera carga, respuestas, estados, asignaciones e incidencias. */
    private const val FUENTES_INICIALES = 5

    /** Un error inesperado en una carga o escucha se registra en vez de cerrar la app. */
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO +
            CoroutineExceptionHandler { _, e -> LinceLogger.e("SERVICIOS", "Error inesperado", e) }
    )

    /** La API de Southbound o los datos de ejemplo; los tests la reemplazan por una simulada. */
    internal val fuenteReemplazable = Reemplazable<ServiciosDataSource> { fuenteReal }
    private val fuenteReal: ServiciosDataSource by lazy {
        if (LinceApiClient.estaConfigurada) {
            ApiServiciosDataSource(LinceApiClient.api)
        } else {
            FakeServiciosDataSource()
        }
    }
    private val fuente get() = fuenteReemplazable.valor

    /** Servicios tal como llegan de la fuente (ya convertidos al modelo de la app). */
    private val serviciosFuente = MutableStateFlow<List<Servicio>>(emptyList())

    /**
     * Toda la oficina, para encontrar a la otra persona de cada tour y lo que se le reasignó al
     * usuario: el filtro por persona no trae esos servicios. Vacía para el administrador.
     */
    private val serviciosOficina = MutableStateFlow<List<Servicio>>(emptyList())

    private val _asignaciones = MutableStateFlow<Map<String, AsignacionServicio>>(emptyMap())
    /** Reemplazos elegidos por el administrador: id del servicio → reemplazo. */
    val asignaciones: StateFlow<Map<String, AsignacionServicio>> = _asignaciones.asStateFlow()
    private var escuchaAsignaciones: Job? = null

    private val _incidencias = MutableStateFlow<List<IncidenciaServicio>>(emptyList())
    /** Incidencias del usuario o, para el administrador, las de todos. */
    val incidencias: StateFlow<List<IncidenciaServicio>> = _incidencias.asStateFlow()
    private var escuchaIncidencias: Job? = null

    private val rechazaron = MutableStateFlow<Map<String, Set<String>>>(emptyMap())

    /** Lo que publicó cada persona sobre sus servicios: id del servicio → estado y nombre. */
    private val estadosCompartidos = MutableStateFlow<Map<String, RespuestaServicio>>(emptyMap())
    private var escuchaEstados: Job? = null

    private val _respuestas = MutableStateFlow<Map<String, RespuestaServicio>>(emptyMap())
    /**
     * Respuestas guardadas en Firestore: id del servicio → respuesta.
     * Las del usuario o, para el administrador, las de todos.
     */
    val respuestas: StateFlow<Map<String, RespuestaServicio>> = _respuestas.asStateFlow()
    private var escuchaRespuestas: Job? = null

    private val _historialRespuestas = MutableStateFlow<List<RespuestaServicio>>(emptyList())
    /** Todas las respuestas, también las de quien ya fue reemplazado. */
    val historialRespuestas: StateFlow<List<RespuestaServicio>> = _historialRespuestas.asStateFlow()

    private val _checkins = MutableStateFlow<Map<String, CheckinServicio>>(emptyMap())
    /**
     * Check-ins guardados en Firestore: id del servicio → check-in.
     * Los del usuario o, para el administrador, los de todos.
     */
    val checkins: StateFlow<Map<String, CheckinServicio>> =
        combine(_checkins, _asignaciones, ReglasAsignacion::checkinsVigentes)
            .stateIn(scope, SharingStarted.Eagerly, emptyMap())
    private var escuchaCheckins: Job? = null

    /** La bolsa del backend propio; los tests la reemplazan por una simulada. */
    internal val cuposReemplazable = Reemplazable { cuposReal }
    private val cuposReal: CupoRepository by lazy { CupoRepository() }
    private val cupos get() = cuposReemplazable.valor

    /** Sin clave de la API (datos de ejemplo) los servicios no existen en el backend: no hay bolsa. */
    internal val bolsaPorDefecto: () -> Boolean = { LinceApiClient.estaConfigurada }
    internal var bolsaHabilitada: () -> Boolean = bolsaPorDefecto

    /** Estado de cada cupo según el backend: id del cupo → cupo. Vacío para el administrador. */
    private val cuposBolsa = MutableStateFlow<Map<String, CupoBolsa>>(emptyMap())

    /** Avanza cada minuto, para que un plazo vencido libere el cupo sin esperar otra carga. */
    private val reloj = MutableStateFlow(Instant.now())
    private const val MINUTO_MS = 60_000L
    private const val MINUTOS_ENTRE_CARGAS_BOLSA = 5

    private val vista: StateFlow<VistaBolsa> =
        combine(
            combine(serviciosFuente, serviciosOficina, ::Pair),
            combine(_asignaciones, _respuestas, estadosCompartidos, ::Triple),
            AuthRepository.perfilActual,
            cuposBolsa,
            reloj
        ) { (propios, oficina), (asignaciones, respuestas, estados), perfil, bolsa, ahora ->
            ReglasAsignacion.armarVista(
                propios, oficina, asignaciones, respuestas, estados, perfil, AuthRepository.usuarioActual?.uid, bolsa, ahora
            )
        }.stateIn(scope, SharingStarted.Eagerly, VistaBolsa(emptyList(), emptyList()))

    /** Lo de la persona: asignado (mientras corre el plazo), aceptado, tomado de la bolsa o rechazado. */
    val servicios: StateFlow<List<Servicio>> =
        vista.map { it.mios }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    /** Lo que la persona puede tomar de la bolsa de la oficina (el primero que acepta se lo queda). */
    val disponibles: StateFlow<List<Servicio>> =
        vista.map { it.disponibles }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    /** Lo que falta por llegar tras iniciar sesión: la primera carga y cada escucha. */
    private val fuentesPendientes = MutableStateFlow(SIN_SESION)
    private var cargaInicialHecha = false

    /** true cuando llegó todo lo inicial: desde aquí, un cambio en [servicios] es una novedad. */
    val datosListos: StateFlow<Boolean> =
        fuentesPendientes.map { it == 0 }.stateIn(scope, SharingStarted.Eagerly, false)

    private val _cargando = MutableStateFlow(false)
    val cargando: StateFlow<Boolean> = _cargando.asStateFlow()

    private val errorCarga = MutableStateFlow<String?>(null)
    private val errorCargaTexto = MutableStateFlow<UiText?>(null)
    /** Último error (de carga o de la cuenta), listo para mostrar en pantalla (null si no hay). */
    val error: StateFlow<String?> =
        combine(errorCarga, AuthRepository.errorPerfil) { carga, perfil -> perfil ?: carga }
            .stateIn(scope, SharingStarted.Eagerly, null)

    /** El mismo error, para mostrarlo en el idioma de la app. */
    val errorTexto: StateFlow<UiText?> =
        combine(errorCargaTexto, AuthRepository.errorPerfilTexto) { carga, perfil -> perfil ?: carga }
            .stateIn(scope, SharingStarted.Eagerly, null)

    /** Qué pedir a la fuente; null si no hay nada que cargar para el usuario actual. */
    private var filtroActual: FiltroServicios? = null
    private var cargaEnCurso: Job? = null

    init {
        scope.launch {
            AuthRepository.perfilActual.collect { aplicarPerfil(it) }
        }
        scope.launch {
            var minutos = 0
            while (true) {
                delay(MINUTO_MS)
                reloj.value = Instant.now()
                // El backend avisa los plazos vencidos al consultar la bolsa: se consulta de vez en cuando.
                if (++minutos % MINUTOS_ENTRE_CARGAS_BOLSA == 0) filtroActual?.let { cargarBolsa(it) }
            }
        }
    }

    /** Descarta los datos del usuario anterior y carga los del nuevo. */
    private suspend fun aplicarPerfil(perfil: PerfilUsuario?) {
        fuentesPendientes.value = SIN_SESION
        // Se espera a que termine para que una carga antigua no escriba sobre los datos nuevos.
        cargaEnCurso?.cancelAndJoin()
        escuchaRespuestas?.cancelAndJoin()
        escuchaCheckins?.cancelAndJoin()
        escuchaEstados?.cancelAndJoin()
        escuchaAsignaciones?.cancelAndJoin()
        escuchaIncidencias?.cancelAndJoin()
        serviciosFuente.value = emptyList()
        serviciosOficina.value = emptyList()
        _respuestas.value = emptyMap()
        _historialRespuestas.value = emptyList()
        rechazaron.value = emptyMap()
        _checkins.value = emptyMap()
        estadosCompartidos.value = emptyMap()
        _asignaciones.value = emptyMap()
        _incidencias.value = emptyList()
        cuposBolsa.value = emptyMap()
        errorCarga.value = null
        errorCargaTexto.value = null
        cargaInicialHecha = false
        filtroActual = perfil?.let { FiltroServicios.paraPerfil(it) }

        val uid = AuthRepository.usuarioActual?.uid
        if (perfil != null && uid != null) {
            val soloDe = if (perfil.rol == Rol.ADMINISTRADOR) null else uid
            if (filtroActual != null) fuentesPendientes.value = FUENTES_INICIALES
            escuchaRespuestas = scope.launch {
                RespuestaRepository.observar(soloDe).marcandoPrimera().collect { lista ->
                    // Si un servicio tiene más de una respuesta, queda la más reciente.
                    _respuestas.value = lista.associateBy { it.servicioId }
                    _historialRespuestas.value = lista
                    rechazaron.value = ReglasAsignacion.rechazos(lista)
                }
            }
            escuchaCheckins = scope.launch {
                CheckinRepository.observar(soloDe).collect { _checkins.value = it }
            }
            filtroActual?.let { filtro ->
                val desde = filtro.desde.toString()
                escuchaEstados = scope.launch {
                    RespuestaRepository.observarEstados(desde).marcandoPrimera().collect { estadosCompartidos.value = it }
                }
                escuchaAsignaciones = scope.launch {
                    AsignacionRepository.observar(desde).marcandoPrimera().collect { _asignaciones.value = it }
                }
                escuchaIncidencias = scope.launch {
                    IncidenciaRepository.observar(soloDe, desde).marcandoPrimera().collect { _incidencias.value = it }
                }
            }
        }

        if (perfil != null && filtroActual == null) {
            errorCarga.value = CUENTA_SIN_VINCULAR
            errorCargaTexto.value = UiText.StringResource(R.string.error_cuenta_sin_vincular)
            LinceLogger.w("SERVICIOS", "Cuenta de ${perfil.rol.etiqueta} sin id de la API")
        }
        refrescar()
    }

    /** Vuelve a pedir los servicios. Si ya hay una carga en curso, no lanza otra. */
    fun refrescar(): Job? {
        cargaEnCurso?.takeIf { it.isActive }?.let { return it }
        val filtro = filtroActual ?: return null
        return scope.launch {
            _cargando.value = true
            try {
                val dtos = fuente.obtener(filtro)
                val convertidos = dtos.mapNotNull { ServicioMapper.aDominio(it) }
                serviciosFuente.value = convertidos
                serviciosOficina.value = cargarOficina(filtro)
                cargarBolsa(filtro)
                errorCarga.value = null
                errorCargaTexto.value = null
                if (!cargaInicialHecha) {
                    cargaInicialHecha = true
                    fuentesPendientes.update { it - 1 }
                }
                LinceLogger.i(
                    tag = "SERVICIOS",
                    message = "${convertidos.size} servicios cargados desde ${fuente.nombre}",
                    details = "rango=${filtro.desde}..${filtro.hasta} oficina=${filtro.oficina ?: "todas"}" +
                        if (dtos.size != convertidos.size) " | descartados=${dtos.size - convertidos.size}" else ""
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                val error = e.aLinceApiException()
                errorCarga.value = error.message
                errorCargaTexto.value = error.texto
                LinceLogger.e("SERVICIOS", "No se pudieron cargar los servicios (${fuente.nombre})", error)
            } finally {
                _cargando.value = false
            }
        }.also { cargaEnCurso = it }
    }

    /** Si falla, la lista propia sigue sirviendo, así que solo se registra el error. */
    private suspend fun cargarOficina(filtro: FiltroServicios): List<Servicio> {
        if (filtro.guiaId == null && filtro.transportistaId == null) return emptyList()
        return try {
            fuente.obtener(filtro.copy(guiaId = null, transportistaId = null))
                .mapNotNull { ServicioMapper.aDominio(it) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            LinceLogger.e("SERVICIOS", "No se pudieron cargar los servicios de la oficina", e.aLinceApiException())
            serviciosOficina.value
        }
    }

    /** Si falla (sin conexión), se mantiene la última bolsa conocida y se ve lo asignado como siempre. */
    private suspend fun cargarBolsa(filtro: FiltroServicios) {
        if (!usaBolsa()) return
        cupos.listar(filtro.desde, filtro.hasta)
            .onSuccess { cuposBolsa.value = it }
            .onFailure { LinceLogger.w("SERVICIOS", "No se pudo cargar la bolsa: ${it.message}") }
    }

    private fun usaBolsa(): Boolean {
        val perfil = AuthRepository.perfilActual.value ?: return false
        return perfil.rol != Rol.ADMINISTRADOR && filtroActual != null && bolsaHabilitada()
    }

    /** Descuenta esta escucha de [fuentesPendientes] cuando llega su primer resultado. */
    private fun <T> Flow<T>.marcandoPrimera(): Flow<T> {
        var primera = true
        return onEach {
            if (primera) {
                primera = false
                fuentesPendientes.update { it - 1 }
            }
        }
    }

    /** @return en caso de éxito, un aviso para mostrar al usuario (null si no hay nada que avisar). */
    suspend fun reportarIncidencia(id: String, tipo: TipoIncidencia, detalle: String, ubicacion: Ubicacion?): Result<String?> {
        val uid = AuthRepository.usuarioActual?.uid
        val perfil = AuthRepository.perfilActual.value
        if (uid == null || perfil == null || perfil.rol == Rol.ADMINISTRADOR) {
            return falla(R.string.error_sesion_no_lista, "Tu sesión no está lista. Intenta nuevamente.")
        }
        val servicio = buscarPorId(id)
            ?: return falla(R.string.error_asignacion_no_encontrada, "Asignación no encontrada")
        if (!ReglasIncidencia.puedeReportar(servicio, checkins.value[id])) {
            return falla(R.string.error_no_admite_incidencias, "Este servicio ya no admite incidencias")
        }
        val texto = detalle.trim()
        if (!ReglasIncidencia.detalleValido(tipo, texto)) {
            return falla(R.string.error_describe_incidencia, "Describe lo que pasó")
        }
        return try {
            val confirmada = IncidenciaRepository.reportar(uid, perfil.rol, perfil.nombre.orEmpty(), servicio, tipo, texto, ubicacion)
            Result.success(if (confirmada) null else RESPUESTA_EN_COLA)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LinceLogger.e("SERVICIOS", "No se pudo guardar la incidencia", e)
            falla(R.string.error_enviar_incidencia, "No se pudo enviar la incidencia. Intenta nuevamente.")
        }
    }

    /** @return en caso de éxito, un aviso para mostrar al usuario (null si no hay nada que avisar). */
    suspend fun resolverIncidencia(incidencia: IncidenciaServicio, respuesta: String = ""): Result<String?> {
        val texto = respuesta.trim()
        if (!ReglasIncidencia.respuestaValida(texto, obligatoria = false)) {
            return falla(R.string.error_mensaje_largo, "El mensaje es demasiado largo")
        }
        return gestionarIncidencia("No se pudo marcar como resuelta. Intenta nuevamente.", R.string.error_marcar_resuelta) { uid ->
            IncidenciaRepository.resolver(incidencia.id, uid, texto)
        }
    }

    /** @return en caso de éxito, un aviso para mostrar al usuario (null si no hay nada que avisar). */
    suspend fun responderIncidencia(incidencia: IncidenciaServicio, respuesta: String): Result<String?> {
        val texto = respuesta.trim()
        if (!ReglasIncidencia.respuestaValida(texto, obligatoria = true)) {
            return falla(R.string.error_escribe_respuesta, "Escribe una respuesta")
        }
        return gestionarIncidencia("No se pudo enviar la respuesta. Intenta nuevamente.", R.string.error_enviar_respuesta) { uid ->
            IncidenciaRepository.responder(incidencia.id, uid, texto)
        }
    }

    private suspend fun gestionarIncidencia(
        mensajeError: String,
        @StringRes textoError: Int,
        guardar: suspend (uid: String) -> Boolean
    ): Result<String?> {
        val uid = AuthRepository.usuarioActual?.uid
        if (uid == null || AuthRepository.perfilActual.value?.rol != Rol.ADMINISTRADOR) {
            return falla(R.string.error_solo_admin_incidencias, "Solo el administrador gestiona incidencias")
        }
        return try {
            Result.success(if (guardar(uid)) null else RESPUESTA_EN_COLA)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LinceLogger.e("SERVICIOS", "No se pudo gestionar la incidencia", e)
            falla(textoError, mensajeError)
        }
    }

    /** Teléfonos de las cuentas: uid → teléfono. Vacío si no se pudieron leer. */
    suspend fun telefonosDelPersonal(): Map<String, String> = try {
        AsignacionRepository.personal()
            .filter { it.telefono.isNotBlank() }
            .associate { it.uid to it.telefono }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        LinceLogger.e("SERVICIOS", "No se pudieron leer los teléfonos", e)
        emptyMap()
    }

    /** Cuentas a las que se les puede reasignar el servicio. */
    suspend fun candidatosPara(servicio: Servicio): Result<List<PersonaDisponible>> = try {
        Result.success(
            ReglasAsignacion.candidatos(
                servicio,
                AsignacionRepository.personal(),
                _asignaciones.value[servicio.id],
                rechazaron.value[servicio.id].orEmpty()
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        LinceLogger.e("SERVICIOS", "No se pudo leer el personal", e)
        falla(R.string.error_cargar_personal, "No se pudo cargar el personal. Intenta nuevamente.")
    }

    /** @return en caso de éxito, un aviso para mostrar al usuario (null si no hay nada que avisar). */
    suspend fun reasignar(servicio: Servicio, persona: PersonaDisponible): Result<String?> {
        val uid = AuthRepository.usuarioActual?.uid
        if (uid == null || AuthRepository.perfilActual.value?.rol != Rol.ADMINISTRADOR) {
            return falla(R.string.error_solo_admin_reasignar, "Solo el administrador puede reasignar")
        }
        val checkin = checkins.value[servicio.id]
        val conIncidencia = _incidencias.value.any { it.servicioId == servicio.id && !it.resuelta }
        val permitido = ReglasAsignacion.puedeReasignar(servicio, checkin) ||
            (conIncidencia && ReglasAsignacion.puedeReemplazar(servicio, checkin))
        if (!permitido) {
            return falla(R.string.error_no_reasignable, "Este servicio ya no se puede reasignar")
        }
        return try {
            Result.success(if (AsignacionRepository.reasignar(servicio, persona, uid)) null else RESPUESTA_EN_COLA)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LinceLogger.e("SERVICIOS", "No se pudo reasignar el servicio", e)
            falla(R.string.error_reasignar, "No se pudo reasignar. Intenta nuevamente.")
        }
    }

    fun buscarPorId(id: String): Servicio? =
        servicios.value.find { it.id == id } ?: disponibles.value.find { it.id == id }

    /** Aviso devuelto al aceptar, rechazar, etc., en el idioma de la app. */
    fun textoAviso(aviso: String): UiText =
        if (aviso == RESPUESTA_EN_COLA) UiText.StringResource(R.string.aviso_en_cola) else UiText.DynamicString(aviso)

    /** Falla con el mensaje en español (registro y tests) y su texto traducible para la pantalla. */
    private fun <T> falla(@StringRes texto: Int, mensaje: String): Result<T> =
        Result.failure(ErrorTraducible(UiText.StringResource(texto), mensaje))

    /** @return en caso de éxito, un aviso para mostrar al usuario (null si no hay nada que avisar). */
    suspend fun aceptar(id: String): Result<String?> =
        responder(id, EstadoServicio.ACEPTADO, desde = setOf(EstadoServicio.PENDIENTE))

    /** @return en caso de éxito, un aviso para mostrar al usuario (null si no hay nada que avisar). */
    suspend fun rechazar(id: String, motivo: MotivoRechazo, observaciones: String): Result<String?> {
        val texto = observaciones.trim()
        if (!ReglasRespuesta.motivoValido(motivo, texto)) {
            return falla(R.string.error_motivo_rechazo, "Indica el motivo del rechazo")
        }
        return responder(
            id,
            EstadoServicio.RECHAZADO,
            desde = setOf(EstadoServicio.PENDIENTE, EstadoServicio.ACEPTADO),
            motivo = motivo,
            observaciones = texto
        )
    }

    /** @return en caso de éxito, un aviso para mostrar al usuario (null si no hay nada que avisar). */
    suspend fun registrarCheckIn(
        id: String,
        lat: Double,
        lon: Double,
        distanciaM: Int,
        gpsReal: Boolean
    ): Result<String?> = registrarEtapaRuta(id, esCheckIn = true) { uid, rol ->
        CheckinRepository.registrarCheckIn(uid, rol, id, lat, lon, distanciaM, gpsReal)
    }

    /** @return en caso de éxito, un aviso para mostrar al usuario (null si no hay nada que avisar). */
    suspend fun registrarCheckOut(id: String, lat: Double, lon: Double): Result<String?> =
        registrarEtapaRuta(id, esCheckIn = false) { uid, _ ->
            CheckinRepository.registrarCheckOut(uid, id, lat, lon)
        }

    private suspend fun registrarEtapaRuta(
        id: String,
        esCheckIn: Boolean,
        guardar: suspend (uid: String, rol: Rol) -> Boolean
    ): Result<String?> {
        val uid = AuthRepository.usuarioActual?.uid
        val perfil = AuthRepository.perfilActual.value
        if (uid == null || perfil == null) {
            return falla(R.string.error_sesion_no_lista, "Tu sesión no está lista. Intenta nuevamente.")
        }
        if (perfil.rol == Rol.ADMINISTRADOR) {
            return falla(R.string.error_admin_checkin, "El administrador no registra check-in")
        }
        val servicio = buscarPorId(id)
            ?: return falla(R.string.error_asignacion_no_encontrada, "Asignación no encontrada")
        if (servicio.estado != EstadoServicio.ACEPTADO) {
            return falla(R.string.error_solo_aceptados, "Solo se registra en servicios aceptados")
        }
        val checkin = _checkins.value[id]
        if (esCheckIn && checkin != null) {
            return falla(R.string.error_checkin_registrado, "El check-in ya está registrado")
        }
        if (!esCheckIn && (checkin == null || checkin.finalizado)) {
            return falla(R.string.error_sin_checkin_pendiente, "No hay un check-in pendiente de cerrar")
        }
        return try {
            Result.success(if (guardar(uid, perfil.rol)) null else RESPUESTA_EN_COLA)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LinceLogger.e("SERVICIOS", "No se pudo guardar el check-in", e)
            falla(R.string.error_guardar_registro, "No se pudo guardar el registro. Intenta nuevamente.")
        }
    }

    private suspend fun responder(
        id: String,
        nuevoEstado: EstadoServicio,
        desde: Set<EstadoServicio>,
        motivo: MotivoRechazo? = null,
        observaciones: String = ""
    ): Result<String?> {
        val uid = AuthRepository.usuarioActual?.uid
        val perfil = AuthRepository.perfilActual.value
        if (uid == null || perfil == null) {
            return falla(R.string.error_sesion_no_lista, "Tu sesión no está lista. Intenta nuevamente.")
        }
        if (perfil.rol == Rol.ADMINISTRADOR) {
            return falla(R.string.error_admin_responde, "El administrador no responde servicios")
        }
        val actual = buscarPorId(id)
            ?: return falla(R.string.error_asignacion_no_encontrada, "Asignación no encontrada")
        if (_checkins.value[id]?.finalizado == true) {
            return falla(R.string.error_servicio_terminado, "Este servicio ya terminó")
        }
        if (actual.estado !in desde) {
            return falla(R.string.error_ya_respondida, "Esta asignación ya fue respondida")
        }
        if (nuevoEstado == EstadoServicio.ACEPTADO && actual.topeCon != null) {
            return falla(R.string.error_tope_horario, "Tope de horario con otro servicio que ya aceptaste")
        }
        if (usaBolsa() && actual.idApi != null) {
            responderEnBolsa(actual, nuevoEstado)?.let { return Result.failure(it) }
        }
        return try {
            val idApi = if (perfil.rol == Rol.GUIA) perfil.guiaId else perfil.transportistaId
            val confirmada = RespuestaRepository.guardar(
                uid, perfil.rol, perfil.nombre.orEmpty(), perfil.telefono.orEmpty(), id, actual.fecha.toString(),
                nuevoEstado, motivo, observaciones, idApi
            )
            Result.success(if (confirmada) null else RESPUESTA_EN_COLA)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LinceLogger.e("SERVICIOS", "No se pudo guardar la respuesta", e)
            falla(R.string.error_guardar_respuesta, "No se pudo guardar tu respuesta. Intenta nuevamente.")
        }
    }

    /**
     * El backend decide quién se queda con el cupo: se le pregunta antes de guardar en Firestore.
     * @return el error para mostrar, o null si se puede seguir.
     */
    private suspend fun responderEnBolsa(servicio: Servicio, nuevoEstado: EstadoServicio): Throwable? {
        val aceptar = nuevoEstado == EstadoServicio.ACEPTADO
        val resultado = if (aceptar) cupos.aceptar(servicio) else cupos.rechazar(servicio)
        resultado.getOrNull()?.let { cupo -> cuposBolsa.update { it + (cupo.cupoId to cupo) } }
        val error = resultado.exceptionOrNull() as? BloqueoApiException ?: return resultado.exceptionOrNull()
        val sinConexion = error.codigoHttp == null || error.codigoHttp >= 500
        return when {
            // Rechazar se guarda igual: el cupo se libera solo cuando vence el plazo.
            !aceptar && (sinConexion || error.codigoApi == "YA_RECHAZADO") -> null
            aceptar && sinConexion -> {
                LinceLogger.w("SERVICIOS", "Sin conexión con el backend al aceptar ${servicio.id}")
                ErrorTraducible(UiText.StringResource(R.string.error_bolsa_sin_conexion), "Sin conexión: no se pudo tomar el servicio.")
            }
            else -> {
                // Otra persona se adelantó o venció el plazo: se recarga la bolsa para que desaparezca.
                if (error.codigoApi in CupoRepository.CODIGOS_NO_DISPONIBLE) filtroActual?.let { cargarBolsa(it) }
                error
            }
        }
    }
}
