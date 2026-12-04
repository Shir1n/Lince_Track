package com.example.lince_track.data

import com.example.lince_track.data.remote.LinceApi
import com.example.lince_track.data.remote.LinceApiClient
import com.example.lince_track.data.remote.dto.PaginaDto
import com.example.lince_track.util.LinceLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Idiomas y vehículos de la persona de la cuenta según la API (`/guias/{id}` o `/transportistas/{id}`), para avisar
 * cuando un servicio no le calza (ver ReglasAptitud). Se lee una vez por cuenta; si falla, no hay avisos.
 */
class PerfilApiRepository(
    private val api: () -> LinceApi = { LinceApiClient.api },
    private val hayClave: () -> Boolean = { LinceApiClient.estaConfigurada }
) {
    private val _perfil = MutableStateFlow<PerfilApi?>(null)
    val perfil: StateFlow<PerfilApi?> = _perfil.asStateFlow()

    private val mutex = Mutex()
    private var cargadoPara: Pair<Rol, Long>? = null

    /** Lee el perfil de [usuario] si cambió la cuenta; sin cuenta, sin id o sin clave de la API, lo deja vacío. */
    suspend fun cargar(usuario: PerfilUsuario?) = mutex.withLock {
        val clave = claveDe(usuario)
        if (clave == null || !hayClave()) {
            cargadoPara = null
            _perfil.value = null
            return@withLock
        }
        if (clave == cargadoPara) return@withLock
        _perfil.value = null
        try {
            _perfil.value = when (clave.first) {
                Rol.GUIA -> PerfilApi.de(api().guia(clave.second).data)
                else -> PerfilApi.de(api().transportista(clave.second).data)
            }
            cargadoPara = clave
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LinceLogger.w("PERFIL_API", "No se pudo leer el perfil de la API: ${e.message}")
        }
    }

    private val _equipo = MutableStateFlow<Map<Pair<Rol, Long>, PerfilApi>>(emptyMap())

    /** Perfil de cada guía (Rol.GUIA, id) y transportista (Rol.CONDUCTOR, id) de la oficina, para Coordinación. */
    val equipo: StateFlow<Map<Pair<Rol, Long>, PerfilApi>> = _equipo.asStateFlow()

    private val mutexEquipo = Mutex()
    private var equipoCargado = false

    /** Lee una vez todo el equipo de la oficina (dos listas paginadas). Si falla, lo reintenta la próxima vez. */
    suspend fun cargarEquipo(oficina: String = EquipoSouthboundRepository.OFICINA) = mutexEquipo.withLock {
        if (equipoCargado || !hayClave()) return@withLock
        try {
            val guias = todasLasPaginas { api().guias(oficina = oficina, page = it, pageSize = PAGINA) }
            val transportistas = todasLasPaginas { api().transportistas(oficina = oficina, page = it, pageSize = PAGINA) }
            _equipo.value = guias.associate { (Rol.GUIA to it.id) to PerfilApi.de(it) } +
                transportistas.associate { (Rol.CONDUCTOR to it.id) to PerfilApi.de(it) }
            equipoCargado = true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LinceLogger.w("PERFIL_API", "No se pudo leer el equipo de la API: ${e.message}")
        }
    }

    private val personas = mutableMapOf<Pair<Rol, Long>, PerfilApi>()
    private val mutexPersonas = Mutex()

    /**
     * Perfil de otra persona del equipo (la del mismo tour), por su id en la API. Usa lo ya cargado si está; si no,
     * lo pide una vez. Sin clave de la API o si falla, null.
     */
    suspend fun persona(rol: Rol, id: Long): PerfilApi? = mutexPersonas.withLock {
        val clave = rol to id
        personas[clave]?.let { return@withLock it }
        if (!hayClave()) return@withLock null
        try {
            val perfil = if (rol == Rol.GUIA) PerfilApi.de(api().guia(id).data) else PerfilApi.de(api().transportista(id).data)
            personas[clave] = perfil
            perfil
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LinceLogger.w("PERFIL_API", "No se pudo leer el perfil de la otra persona del tour: ${e.message}")
            null
        }
    }

    private suspend fun <T> todasLasPaginas(pedir: suspend (Int) -> PaginaDto<T>): List<T> {
        val todos = mutableListOf<T>()
        var pagina = 1
        do {
            val respuesta = pedir(pagina)
            todos += respuesta.data
            pagina++
        } while (pagina <= respuesta.meta.totalPages && pagina <= MAX_PAGINAS)
        return todos
    }

    private fun claveDe(usuario: PerfilUsuario?): Pair<Rol, Long>? = when (usuario?.rol) {
        Rol.GUIA -> usuario.guiaId?.let { Rol.GUIA to it }
        Rol.CONDUCTOR -> usuario.transportistaId?.let { Rol.CONDUCTOR to it }
        else -> null
    }

    companion object {
        private const val PAGINA = 100
        private const val MAX_PAGINAS = 10

        /** La que usa la app: una sola para todas las pantallas. */
        val compartido: PerfilApiRepository by lazy { PerfilApiRepository() }
    }
}
