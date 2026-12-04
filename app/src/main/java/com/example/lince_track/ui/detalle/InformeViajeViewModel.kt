package com.example.lince_track.ui.detalle

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.lince_track.R
import com.example.lince_track.data.EtiquetaInforme
import com.example.lince_track.data.InformeRepository
import com.example.lince_track.data.InformesViaje
import com.example.lince_track.data.ReglasInforme
import com.example.lince_track.data.ResultadoViaje
import com.example.lince_track.data.Servicio
import com.example.lince_track.data.remote.BloqueoApiException
import com.example.lince_track.util.UiText
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

data class EstadoInformeViaje(
    val cargando: Boolean = false,
    val informes: InformesViaje? = null,
    val error: UiText? = null,
    val guardando: Boolean = false,
    val errorFormulario: UiText? = null,
    val mensaje: UiText? = null,
    val guardadas: Int = 0
)

/**
 * Estado y acciones de la tarjeta "Informe final del viaje" en el detalle de un servicio.
 * Recibe las llamadas del repositorio como lambdas para facilitar testing unitario con JUnit/MockK.
 */
class InformeViajeViewModel(
    private val cargarInformes: suspend (Servicio, Boolean) -> Result<InformesViaje> =
        { servicio, tieneCheckOut -> InformeRepository().obtener(servicio, tieneCheckOut) },
    private val enviarInforme: suspend (String, ResultadoViaje, List<EtiquetaInforme>, String, String?, String?) -> Result<InformesViaje> =
        { servicioId, resultado, etiquetas, sucesos, observaciones, autor ->
            InformeRepository().guardar(servicioId, resultado, etiquetas, sucesos, observaciones, autor)
        }
) : ViewModel() {

    private val _estado = MutableStateFlow(EstadoInformeViaje())
    val estado: StateFlow<EstadoInformeViaje> = _estado.asStateFlow()

    private var servicioActual: Servicio? = null
    private var checkOutActual: Boolean = false
    private var carga: Job? = null

    fun cargar(servicio: Servicio, tieneCheckOutLocal: Boolean) {
        val actual = _estado.value
        if (servicio.id == servicioActual?.id && checkOutActual == tieneCheckOutLocal &&
            (actual.cargando || actual.error == null)
        ) return
        servicioActual = servicio
        checkOutActual = tieneCheckOutLocal
        _estado.value = EstadoInformeViaje(cargando = true)
        pedir()
    }

    fun reintentar() {
        if (servicioActual == null) return
        _estado.update { it.copy(cargando = true, error = null) }
        pedir()
    }

    fun limpiarErrorFormulario() {
        _estado.update { it.copy(errorFormulario = null) }
    }

    fun limpiarMensaje() {
        _estado.update { it.copy(mensaje = null) }
    }

    fun guardar(
        resultado: ResultadoViaje,
        etiquetas: List<EtiquetaInforme>,
        sucesos: String,
        observaciones: String,
        autorNombre: String?
    ) {
        val servicio = servicioActual ?: return
        val sucesosLimpios = sucesos.trim()
        val obsLimpias = observaciones.trim()
        if (sucesosLimpios.isEmpty()) {
            _estado.update { it.copy(errorFormulario = UiText.StringResource(R.string.informe_error_sucesos_vacio)) }
            return
        }
        if (!ReglasInforme.validarSucesos(sucesosLimpios)) {
            _estado.update { it.copy(errorFormulario = UiText.StringResource(R.string.informe_error_sucesos_largo)) }
            return
        }
        if (!ReglasInforme.validarObservaciones(obsLimpias)) {
            _estado.update { it.copy(errorFormulario = UiText.StringResource(R.string.informe_error_obs_largo)) }
            return
        }
        if (_estado.value.guardando) return

        _estado.update { it.copy(guardando = true, errorFormulario = null) }
        viewModelScope.launch {
            enviarInforme(
                servicio.id,
                resultado,
                etiquetas,
                sucesosLimpios,
                obsLimpias.takeIf { it.isNotEmpty() },
                autorNombre
            ).onSuccess { actualizado ->
                _estado.update {
                    it.copy(
                        guardando = false,
                        informes = actualizado,
                        errorFormulario = null,
                        mensaje = UiText.StringResource(R.string.informe_guardado),
                        guardadas = it.guardadas + 1
                    )
                }
            }.onFailure { e ->
                _estado.update { it.copy(guardando = false, errorFormulario = textoError(e, alGuardar = true)) }
            }
        }
    }

    private fun pedir() {
        val servicio = servicioActual ?: return
        carga?.cancel()
        carga = viewModelScope.launch {
            cargarInformes(servicio, checkOutActual)
                .onSuccess { datos ->
                    _estado.update { it.copy(cargando = false, informes = datos, error = null) }
                }
                .onFailure { e ->
                    _estado.update {
                        if (it.informes == null) it.copy(cargando = false, error = textoError(e, alGuardar = false))
                        else it.copy(cargando = false, mensaje = textoError(e, alGuardar = false))
                    }
                }
        }
    }

    private fun textoError(error: Throwable, alGuardar: Boolean): UiText = when {
        error is IOException -> UiText.StringResource(R.string.api_sin_conexion)
        error is BloqueoApiException -> when (error.codigoApi) {
            "CHECKOUT_PENDIENTE" -> UiText.StringResource(R.string.informe_error_checkout)
            "INFORME_YA_ENVIADO" -> UiText.StringResource(R.string.informe_error_ya_enviado)
            else -> when (error.codigoHttp) {
                403 -> UiText.StringResource(R.string.informe_error_permiso)
                else -> UiText.StringResource(if (alGuardar) R.string.informe_error_guardar else R.string.informe_error_cargar)
            }
        }
        else -> UiText.StringResource(if (alGuardar) R.string.informe_error_guardar else R.string.informe_error_cargar)
    }
}
