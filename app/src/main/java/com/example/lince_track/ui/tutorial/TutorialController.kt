package com.example.lince_track.ui.tutorial

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.lince_track.data.Rol

/**
 * Estado del recorrido guiado. Es un singleton para que cualquier pantalla pueda iniciarlo
 * y el overlay que vive en MainActivity lo dibuje encima de toda la app.
 */
object TutorialController {
    var pantalla by mutableStateOf<TutorialPantalla?>(null)
        private set

    var pasos by mutableStateOf<List<PasoTutorial>>(emptyList())
        private set

    var indice by mutableStateOf(0)
        private set

    var visible by mutableStateOf(false)
        private set

    val pasoActual: PasoTutorial?
        get() = pasos.getOrNull(indice)

    fun iniciar(rol: Rol?, pantalla: TutorialPantalla) {
        val nuevos = TutorialPasos.para(rol, pantalla)
        if (nuevos.isEmpty()) {
            terminar()
            return
        }
        this.pantalla = pantalla
        pasos = nuevos
        indice = 0
        visible = true
    }

    /** Compatibilidad: inicia el recorrido de la pantalla principal del rol. */
    fun iniciar(rol: Rol?) {
        iniciar(rol, TutorialPantalla.principal(rol))
    }

    fun siguiente() {
        if (indice < pasos.lastIndex) {
            indice++
        } else {
            terminar()
        }
    }

    fun anterior() {
        if (indice > 0) indice--
    }

    fun terminar() {
        visible = false
        pasos = emptyList()
        indice = 0
        pantalla = null
    }
}
