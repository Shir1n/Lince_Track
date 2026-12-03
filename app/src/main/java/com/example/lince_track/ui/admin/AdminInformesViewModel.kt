package com.example.lince_track.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.lince_track.R
import com.example.lince_track.data.InformeAporte
import com.example.lince_track.data.InformeRepository
import com.example.lince_track.data.ResultadoViaje
import com.example.lince_track.data.Rol
import com.example.lince_track.util.UiText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

enum class PestanaAdminInformes { POR_PERSONA, POR_VIAJE }

data class PersonaInformesResumen(
    val clave: String,
    val nombre: String,
    val rol: Rol,
    val informes: List<InformeAporte>
) {
    val total: Int get() = informes.size
    val conIncidentes: Int get() = informes.count { it.resultado == ResultadoViaje.CON_INCIDENTES }
    val conObservaciones: Int get() = informes.count { it.resultado == ResultadoViaje.CON_OBSERVACIONES }
}

data class ViajeInformesGrupo(
    val referenciaReserva: String,
    val servicioIdPrincipal: Long,
    val conductor: InformeAporte?,
    val guia: InformeAporte?
) {
    val aportes: List<InformeAporte> get() = listOfNotNull(conductor, guia)
    val tieneIncidentes: Boolean get() = aportes.any { it.resultado == ResultadoViaje.CON_INCIDENTES }
    val tieneObservaciones: Boolean get() = aportes.any { it.resultado == ResultadoViaje.CON_OBSERVACIONES }
}

data class EstadoAdminInformes(
    val cargando: Boolean = false,
    val todos: List<InformeAporte> = emptyList(),
    val error: UiText? = null,
    val pestana: PestanaAdminInformes = PestanaAdminInformes.POR_PERSONA,
    val filtroRol: Rol? = null,
    val filtroResultado: ResultadoViaje? = null,
    val busqueda: String = "",
    val personaSeleccionadaClave: String? = null
) {
    val totalSinNovedades: Int get() = todos.count { it.resultado == ResultadoViaje.SIN_NOVEDADES }
    val totalObservaciones: Int get() = todos.count { it.resultado == ResultadoViaje.CON_OBSERVACIONES }
    val totalIncidentes: Int get() = todos.count { it.resultado == ResultadoViaje.CON_INCIDENTES }

    val personasFiltradas: List<PersonaInformesResumen>
        get() = agruparPorPersona(todos, filtroRol, busqueda)

    val personaSeleccionada: PersonaInformesResumen?
        get() = personaSeleccionadaClave?.let { clave ->
            agruparPorPersona(todos, null, "").find { it.clave == clave }
        }

    val viajesFiltrados: List<ViajeInformesGrupo>
        get() = agruparPorViaje(todos, filtroResultado, busqueda)

    companion object {
        fun agruparPorPersona(
            informes: List<InformeAporte>,
            filtroRol: Rol?,
            busqueda: String
        ): List<PersonaInformesResumen> {
            val q = busqueda.trim().lowercase()
            return informes
                .filter { filtroRol == null || it.rol == filtroRol }
                .groupBy { "${it.rol.name}|${it.autorNombre.trim().ifBlank { it.rol.name }}" }
                .map { (clave, lista) ->
                    val primero = lista.first()
                    val nombre = primero.autorNombre.trim().ifBlank {
                        if (primero.rol == Rol.GUIA) "Guía" else "Conductor"
                    }
                    PersonaInformesResumen(clave = clave, nombre = nombre, rol = primero.rol, informes = lista)
                }
                .filter { q.isEmpty() || it.nombre.lowercase().contains(q) }
                .sortedWith(
                    compareByDescending<PersonaInformesResumen> { it.conIncidentes }
                        .thenByDescending { it.total }
                        .thenBy { it.nombre.lowercase() }
                )
        }

        fun agruparPorViaje(
            informes: List<InformeAporte>,
            filtroResultado: ResultadoViaje?,
            busqueda: String
        ): List<ViajeInformesGrupo> {
            val q = busqueda.trim().lowercase()
            return informes
                .groupBy { it.referenciaReserva }
                .map { (ref, lista) ->
                    val conductor = lista.firstOrNull { it.rol == Rol.CONDUCTOR }
                    val guia = lista.firstOrNull { it.rol == Rol.GUIA }
                    ViajeInformesGrupo(
                        referenciaReserva = ref,
                        servicioIdPrincipal = (conductor ?: guia ?: lista.first()).servicioId,
                        conductor = conductor,
                        guia = guia
                    )
                }
                .filter { grupo ->
                    filtroResultado == null || grupo.aportes.any { it.resultado == filtroResultado }
                }
                .filter { grupo ->
                    q.isEmpty() ||
                        grupo.referenciaReserva.lowercase().contains(q) ||
                        grupo.aportes.any { it.autorNombre.lowercase().contains(q) }
                }
        }
    }
}

class AdminInformesViewModel(
    private val cargarTodos: suspend () -> Result<List<InformeAporte>> = { InformeRepository().listarTodos() }
) : ViewModel() {

    private val _estado = MutableStateFlow(EstadoAdminInformes())
    val estado: StateFlow<EstadoAdminInformes> = _estado.asStateFlow()

    private var cargado = false

    fun cargar(forzar: Boolean = false) {
        if (cargado && !forzar) return
        cargado = true
        _estado.update { it.copy(cargando = true, error = null) }
        viewModelScope.launch {
            cargarTodos()
                .onSuccess { lista ->
                    _estado.update { it.copy(cargando = false, todos = lista, error = null) }
                }
                .onFailure { e ->
                    val texto = if (e is IOException) {
                        UiText.StringResource(R.string.api_sin_conexion)
                    } else {
                        UiText.StringResource(R.string.informe_error_cargar)
                    }
                    _estado.update { it.copy(cargando = false, error = texto) }
                }
        }
    }

    fun seleccionarPestana(pestana: PestanaAdminInformes) {
        _estado.update { it.copy(pestana = pestana, personaSeleccionadaClave = null) }
    }

    fun filtrarRol(rol: Rol?) {
        _estado.update { it.copy(filtroRol = rol) }
    }

    fun filtrarResultado(resultado: ResultadoViaje?) {
        _estado.update { it.copy(filtroResultado = resultado) }
    }

    fun actualizarBusqueda(texto: String) {
        _estado.update { it.copy(busqueda = texto) }
    }

    fun abrirPersona(clave: String?) {
        _estado.update { it.copy(personaSeleccionadaClave = clave) }
    }
}
