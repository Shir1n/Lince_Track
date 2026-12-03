package com.example.lince_track.ui.tutorial

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import com.example.lince_track.data.Rol
import kotlinx.coroutines.flow.first

private val Context.tutorialDataStore by preferencesDataStore(name = "tutorial_prefs")

private fun clave(rol: Rol?): String = when (rol) {
    Rol.ADMINISTRADOR -> "administrador"
    Rol.GUIA -> "guia"
    else -> "conductor"
}

private fun claveVisto(rol: Rol?, pantalla: TutorialPantalla) =
    booleanPreferencesKey("tutorial_visto_${clave(rol)}_${pantalla.clave}")

/** Clave anterior, de cuando había un solo recorrido por rol. */
private fun claveVistoAnterior(rol: Rol?) =
    booleanPreferencesKey("tutorial_visto_${clave(rol)}")

/**
 * La primera vez que cada rol entra a una pantalla se muestra su recorrido.
 * Si la persona ya había visto el recorrido principal con la versión anterior, no se le repite.
 */
suspend fun Context.debeMostrarTutorial(rol: Rol?, pantalla: TutorialPantalla): Boolean {
    val preferencias = tutorialDataStore.data.first()
    val visto = preferencias[claveVisto(rol, pantalla)]
    if (visto != null) return visto != true

    val vistoAnterior = preferencias[claveVistoAnterior(rol)] == true
    return !(vistoAnterior && pantalla == TutorialPantalla.principal(rol))
}

suspend fun Context.marcarTutorialVisto(rol: Rol?, pantalla: TutorialPantalla) {
    tutorialDataStore.edit { preferencias ->
        preferencias[claveVisto(rol, pantalla)] = true
    }
}

/** Permite que los tutoriales automáticos vuelvan a mostrarse al entrar a cada pantalla. */
suspend fun Context.reiniciarTutoriales(rol: Rol?) {
    tutorialDataStore.edit { preferencias ->
        TutorialPantalla.entries.forEach { pantalla ->
            preferencias.remove(claveVisto(rol, pantalla))
        }
        preferencias.remove(claveVistoAnterior(rol))
    }
}
