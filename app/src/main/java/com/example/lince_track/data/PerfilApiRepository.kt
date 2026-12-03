package com.example.lince_track.data

import com.example.lince_track.data.remote.LinceApi
import com.example.lince_track.data.remote.LinceApiClient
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

    private fun claveDe(usuario: PerfilUsuario?): Pair<Rol, Long>? = when (usuario?.rol) {
        Rol.GUIA -> usuario.guiaId?.let { Rol.GUIA to it }
        Rol.CONDUCTOR -> usuario.transportistaId?.let { Rol.CONDUCTOR to it }
        else -> null
    }

    companion object {
        /** La que usa la app: una sola para todas las pantallas. */
        val compartido: PerfilApiRepository by lazy { PerfilApiRepository() }
    }
}
