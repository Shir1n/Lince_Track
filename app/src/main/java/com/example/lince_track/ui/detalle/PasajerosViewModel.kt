package com.example.lince_track.ui.detalle

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.lince_track.R
import com.example.lince_track.data.ListaPasajeros
import com.example.lince_track.data.NecesidadPasajero
import com.example.lince_track.data.NecesidadRepository
import com.example.lince_track.data.PasajeroRepository
import com.example.lince_track.data.PasajeroReserva
import com.example.lince_track.data.ReglasPasajeros
import com.example.lince_track.data.Servicio
import com.example.lince_track.data.TipoNecesidad
import com.example.lince_track.data.TipoPasajero
import com.example.lince_track.data.remote.BloqueoApiException
import com.example.lince_track.util.UiText
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

/** Lo que muestra la tarjeta "Lista de pasajeros" del detalle de un servicio. */
data class EstadoPasajeros(
    val cargando: Boolean = false,
    val lista: ListaPasajeros? = null,
    /** Error al cargar la lista (con "Reintentar"). */
    val error: UiText? = null,
    val guardando: Boolean = false,
    /** Error del formulario abierto (dato faltante o rechazo del backend): el formulario sigue abierto. */
    val errorFormulario: UiText? = null,
    /** Aviso breve tras guardar, borrar o si falla marcar la asistencia. */
    val mensaje: UiText? = null,
    /** Sube en cada guardado exitoso: la pantalla lo usa para cerrar el formulario. */
    val guardadas: Int = 0,
    /** Pasajeros cuya asistencia se está enviando. */
    val marcando: Set<Long> = emptySet()
)

/**
 * Pasajeros de la reserva del servicio abierto, con sus necesidades especiales y quién subió. Coordinación los carga;
 * el conductor y el guía marcan la asistencia el día del servicio. Las dependencias llegan por el constructor, con la
 * app real por defecto, para que los tests pasen lambdas.
 */
class PasajerosViewModel(
    private val cargarLista: suspend (Servicio) -> Result<ListaPasajeros> = { PasajeroRepository().listar(it) },
    private val agregarPasajero: suspend (String, String, TipoPasajero, String?) -> Result<PasajeroReserva> =
        { servicioId, nombre, tipo, nota -> PasajeroRepository().agregar(servicioId, nombre, tipo, nota) },
    private val actualizarPasajero: suspend (Long, String, TipoPasajero, String?) -> Result<PasajeroReserva> =
        { id, nombre, tipo, nota -> PasajeroRepository().actualizar(id, nombre, tipo, nota) },
    private val borrarPasajero: suspend (Long) -> Result<Unit> = { PasajeroRepository().eliminar(it) },
    private val enviarAsistencia: suspend (String, Long, Boolean) -> Result<ListaPasajeros> =
        { servicioId, pasajeroId, subio -> PasajeroRepository().marcarAsistencia(servicioId, pasajeroId, subio) },
    private val guardarNecesidad: suspend (String, String, TipoNecesidad, String, Long?) -> Result<NecesidadPasajero> =
        { servicioId, pasajero, tipo, detalle, pasajeroId ->
            NecesidadRepository().registrar(servicioId, pasajero, tipo, detalle, pasajeroId)
        },
    private val borrarNecesidad: suspend (Long) -> Result<Unit> = { NecesidadRepository().eliminar(it) }
) : ViewModel() {

    private val _estado = MutableStateFlow(EstadoPasajeros())
    val estado: StateFlow<EstadoPasajeros> = _estado.asStateFlow()

    private var servicioActual: Servicio? = null
    private var carga: Job? = null

    /** Carga la del servicio. Si ya se cargó o se está cargando ese mismo servicio, no la vuelve a pedir. */
    fun cargar(servicio: Servicio) {
        val actual = _estado.value
        if (servicio.id == servicioActual?.id && (actual.cargando || actual.error == null)) return
        servicioActual = servicio
        _estado.value = EstadoPasajeros(cargando = true)
        pedir()
    }

    fun reintentar() {
        if (servicioActual == null) return
        _estado.update { it.copy(cargando = true, error = null) }
        pedir()
    }

    /** Vuelve a pedir la lista sin esconder la actual (tras guardar o borrar). */
    private fun pedir() {
        val servicio = servicioActual ?: return
        carga?.cancel()
        carga = viewModelScope.launch {
            cargarLista(servicio)
                .onSuccess { lista -> _estado.update { it.copy(cargando = false, lista = lista, error = null) } }
                .onFailure { e ->
                    _estado.update {
                        // Si ya había una lista, se conserva y solo se avisa.
                        if (it.lista == null) it.copy(cargando = false, error = textoError(e))
                        else it.copy(cargando = false, mensaje = textoError(e))
                    }
                }
        }
    }

    /** Solo Coordinación: agrega ([id] null) o cambia un pasajero. */
    fun guardarPasajero(id: Long?, nombre: String, tipo: TipoPasajero, nota: String) {
        val servicioId = servicioActual?.id ?: return
        if (_estado.value.guardando) return
        val falta = when {
            nombre.isBlank() -> R.string.pasajero_falta_nombre
            nombre.trim().length > ReglasPasajeros.MAX_NOMBRE -> R.string.pasajero_nombre_largo
            nota.trim().length > ReglasPasajeros.MAX_NOTA -> R.string.pasajero_nota_larga
            else -> null
        }
        if (falta != null) {
            _estado.update { it.copy(errorFormulario = UiText.StringResource(falta)) }
            return
        }
        val notaLimpia = nota.trim().ifEmpty { null }
        guardar(if (id == null) R.string.pasajero_agregado else R.string.pasajero_actualizado) {
            if (id == null) agregarPasajero(servicioId, nombre, tipo, notaLimpia).map { }
            else actualizarPasajero(id, nombre, tipo, notaLimpia).map { }
        }
    }

    /** Solo Coordinación: la necesidad queda asociada al pasajero. */
    fun registrarNecesidad(pasajero: PasajeroReserva, tipo: TipoNecesidad?, detalle: String) {
        val servicioId = servicioActual?.id ?: return
        if (_estado.value.guardando) return
        val falta = when {
            tipo == null -> R.string.necesidad_falta_tipo
            detalle.isBlank() -> R.string.necesidad_falta_detalle
            detalle.trim().length > NecesidadRepository.MAX_DETALLE -> R.string.necesidad_detalle_largo
            else -> null
        }
        if (falta != null || tipo == null) {
            _estado.update { it.copy(errorFormulario = UiText.StringResource(falta ?: R.string.necesidad_falta_tipo)) }
            return
        }
        guardar(R.string.necesidad_guardada) {
            guardarNecesidad(servicioId, pasajero.nombre, tipo, detalle, pasajero.id).map { }
        }
    }

    fun eliminarPasajero(id: Long) = borrar(R.string.pasajero_eliminado) { borrarPasajero(id) }

    fun eliminarNecesidad(id: Long) = borrar(R.string.necesidad_eliminada) { borrarNecesidad(id) }

    /** Quien atiende el servicio (o Coordinación) marca si el pasajero subió. Se ve al tiro y se revierte si falla. */
    fun marcarAsistencia(pasajeroId: Long, subio: Boolean) {
        val servicioId = servicioActual?.id ?: return
        val lista = _estado.value.lista ?: return
        if (!lista.puedeMarcar || pasajeroId in _estado.value.marcando) return
        _estado.update { it.copy(lista = conAsistencia(lista, pasajeroId, subio), marcando = it.marcando + pasajeroId) }
        viewModelScope.launch {
            enviarAsistencia(servicioId, pasajeroId, subio)
                .onSuccess { nueva -> _estado.update { it.copy(lista = nueva, marcando = it.marcando - pasajeroId) } }
                .onFailure { e ->
                    _estado.update {
                        it.copy(
                            lista = it.lista?.let { l -> conAsistencia(l, pasajeroId, !subio) },
                            marcando = it.marcando - pasajeroId,
                            mensaje = textoError(e)
                        )
                    }
                }
        }
    }

    fun limpiarErrorFormulario() = _estado.update { it.copy(errorFormulario = null) }

    fun limpiarMensaje() = _estado.update { it.copy(mensaje = null) }

    private fun guardar(exito: Int, accion: suspend () -> Result<Unit>) {
        _estado.update { it.copy(guardando = true, errorFormulario = null) }
        viewModelScope.launch {
            accion()
                .onSuccess {
                    _estado.update {
                        it.copy(
                            guardando = false,
                            mensaje = UiText.StringResource(exito),
                            guardadas = it.guardadas + 1
                        )
                    }
                    pedir()
                }
                .onFailure { e -> _estado.update { it.copy(guardando = false, errorFormulario = textoError(e)) } }
        }
    }

    private fun borrar(exito: Int, accion: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            accion()
                .onSuccess {
                    _estado.update { it.copy(mensaje = UiText.StringResource(exito)) }
                    pedir()
                }
                .onFailure { e -> _estado.update { it.copy(mensaje = textoError(e)) } }
        }
    }

    private fun conAsistencia(lista: ListaPasajeros, pasajeroId: Long, subio: Boolean) =
        lista.copy(pasajeros = lista.pasajeros.map { if (it.id == pasajeroId) it.copy(subio = subio) else it })

    /** El error en el idioma de la app, con el requestId del backend si vino (para buscarlo en sus registros). */
    private fun textoError(error: Throwable): UiText {
        val e = error as? BloqueoApiException
        val texto = when {
            e?.codigoHttp == 403 -> UiText.StringResource(R.string.pasajero_sin_permiso)
            e?.codigoApi == "SIN_CUPO" -> UiText.StringResource(R.string.pasajero_sin_cupo)
            e?.codigoApi == "LISTA_DE_LA_API" -> UiText.StringResource(R.string.pasajero_lista_api)
            e?.codigoApi == "FUERA_DE_FECHA" -> UiText.StringResource(R.string.pasajero_fuera_de_fecha)
            e?.codigoApi == "SERVICIO_PASADO" -> UiText.StringResource(R.string.pasajero_servicio_pasado)
            e?.codigoApi == "SIN_RESERVA" -> UiText.StringResource(R.string.necesidad_sin_reserva)
            e?.cause is IOException -> UiText.StringResource(R.string.error_sin_conexion_servidor)
            else -> UiText.StringResource(R.string.pasajero_error)
        }
        val requestId = e?.requestId
        return if (requestId.isNullOrBlank()) texto else UiText.StringResource(R.string.error_con_id, texto, requestId)
    }
}
