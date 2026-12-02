package com.example.lince_track.ui.detalle

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.lince_track.R
import com.example.lince_track.data.NecesidadPasajero
import com.example.lince_track.data.NecesidadRepository
import com.example.lince_track.data.TipoNecesidad
import com.example.lince_track.data.remote.BloqueoApiException
import com.example.lince_track.util.UiText
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

/** Lo que muestra la tarjeta "Atención especial" del detalle de un servicio. */
data class EstadoNecesidades(
    val cargando: Boolean = false,
    val necesidades: List<NecesidadPasajero> = emptyList(),
    /** Error al cargar la lista (con "Reintentar"). */
    val error: UiText? = null,
    val guardando: Boolean = false,
    /** Error del formulario de Coordinación (dato faltante o rechazo del backend): el formulario sigue abierto. */
    val errorFormulario: UiText? = null,
    /** Aviso breve tras guardar o borrar. */
    val mensaje: UiText? = null,
    /** Sube en cada registro exitoso: la pantalla lo usa para cerrar el formulario. */
    val guardadas: Int = 0
)

/**
 * Necesidades especiales de los pasajeros del servicio abierto. Las dependencias llegan por el constructor, con la
 * app real por defecto, para que los tests pasen lambdas.
 */
class NecesidadesViewModel(
    private val cargarNecesidades: suspend (String) -> Result<List<NecesidadPasajero>> =
        { id -> NecesidadRepository().listar(id) },
    private val guardarNecesidad: suspend (String, String, TipoNecesidad, String) -> Result<NecesidadPasajero> =
        { id, pasajero, tipo, detalle -> NecesidadRepository().registrar(id, pasajero, tipo, detalle) },
    private val borrarNecesidad: suspend (Long) -> Result<Unit> = { id -> NecesidadRepository().eliminar(id) }
) : ViewModel() {

    private val _estado = MutableStateFlow(EstadoNecesidades())
    val estado: StateFlow<EstadoNecesidades> = _estado.asStateFlow()

    private var servicioActual: String? = null
    private var carga: Job? = null

    /** Carga las del servicio. Si ya se cargó o se está cargando ese mismo servicio, no las vuelve a pedir. */
    fun cargar(servicioId: String) {
        val actual = _estado.value
        if (servicioId == servicioActual && (actual.cargando || actual.error == null)) return
        pedir(servicioId)
    }

    fun reintentar() {
        servicioActual?.let { pedir(it) }
    }

    private fun pedir(servicioId: String) {
        servicioActual = servicioId
        carga?.cancel()
        _estado.value = EstadoNecesidades(cargando = true)
        carga = viewModelScope.launch {
            cargarNecesidades(servicioId)
                .onSuccess { lista -> _estado.update { it.copy(cargando = false, necesidades = lista) } }
                .onFailure { e -> _estado.update { it.copy(cargando = false, error = textoError(e)) } }
        }
    }

    /** Solo Coordinación. Valida en la app lo mismo que el backend antes de enviar. */
    fun registrar(pasajero: String, tipo: TipoNecesidad?, detalle: String) {
        val servicioId = servicioActual ?: return
        if (_estado.value.guardando) return
        val falta = when {
            pasajero.isBlank() -> R.string.necesidad_falta_pasajero
            tipo == null -> R.string.necesidad_falta_tipo
            detalle.isBlank() -> R.string.necesidad_falta_detalle
            pasajero.trim().length > NecesidadRepository.MAX_PASAJERO -> R.string.necesidad_pasajero_largo
            detalle.trim().length > NecesidadRepository.MAX_DETALLE -> R.string.necesidad_detalle_largo
            else -> null
        }
        if (falta != null || tipo == null) {
            _estado.update { it.copy(errorFormulario = UiText.StringResource(falta ?: R.string.necesidad_falta_tipo)) }
            return
        }
        _estado.update { it.copy(guardando = true, errorFormulario = null) }
        viewModelScope.launch {
            guardarNecesidad(servicioId, pasajero, tipo, detalle)
                .onSuccess { nueva ->
                    _estado.update {
                        it.copy(
                            guardando = false,
                            necesidades = it.necesidades + nueva,
                            mensaje = UiText.StringResource(R.string.necesidad_guardada),
                            guardadas = it.guardadas + 1
                        )
                    }
                }
                .onFailure { e -> _estado.update { it.copy(guardando = false, errorFormulario = textoError(e)) } }
        }
    }

    /** Solo Coordinación. */
    fun eliminar(id: Long) {
        viewModelScope.launch {
            borrarNecesidad(id)
                .onSuccess {
                    _estado.update { e ->
                        e.copy(
                            necesidades = e.necesidades.filterNot { it.id == id },
                            mensaje = UiText.StringResource(R.string.necesidad_eliminada)
                        )
                    }
                }
                .onFailure { e -> _estado.update { it.copy(mensaje = textoError(e)) } }
        }
    }

    fun limpiarErrorFormulario() = _estado.update { it.copy(errorFormulario = null) }

    fun limpiarMensaje() = _estado.update { it.copy(mensaje = null) }

    /** El error en el idioma de la app, con el requestId del backend si vino (para buscarlo en sus registros). */
    private fun textoError(error: Throwable): UiText {
        val e = error as? BloqueoApiException
        val texto = when {
            e?.codigoHttp == 403 -> UiText.StringResource(R.string.necesidad_sin_permiso)
            e?.codigoApi == "SERVICIO_PASADO" -> UiText.StringResource(R.string.necesidad_servicio_pasado)
            e?.codigoApi == "SIN_RESERVA" -> UiText.StringResource(R.string.necesidad_sin_reserva)
            e?.cause is IOException -> UiText.StringResource(R.string.error_sin_conexion_servidor)
            else -> UiText.StringResource(R.string.necesidad_error)
        }
        val requestId = e?.requestId
        return if (requestId.isNullOrBlank()) texto else UiText.StringResource(R.string.error_con_id, texto, requestId)
    }
}
