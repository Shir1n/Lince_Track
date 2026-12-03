package com.example.lince_track.ui.tutorial

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned

/**
 * Guarda dónde está dibujado cada elemento que el tutorial puede resaltar.
 * Las coordenadas son de la ventana, igual que las usa el overlay.
 */
object TutorialTargets {
    private val posiciones = mutableStateMapOf<String, Rect>()

    fun posicion(id: String): Rect? = posiciones[id]

    fun actualizar(id: String, rect: Rect) {
        posiciones[id] = rect
    }

    fun quitar(id: String) {
        posiciones.remove(id)
    }
}

/**
 * Registra un elemento para que el tutorial pueda resaltarlo con un hueco en el fondo oscuro.
 * Si [activo] es false no registra nada, pero mantiene el contenido tal cual.
 * Cuando el paso del tutorial apunta a este [id], desplaza la pantalla automáticamente si hace falta.
 */
@Composable
fun TutorialTarget(
    id: String,
    activo: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    if (!activo) {
        content()
        return
    }

    val pasoActivo = TutorialController.visible && TutorialController.pasoActual?.id == id
    val bringIntoViewRequester = remember { BringIntoViewRequester() }

    LaunchedEffect(pasoActivo, id) {
        if (pasoActivo) {
            bringIntoViewRequester.bringIntoView()
        }
    }

    DisposableEffect(id) {
        onDispose { TutorialTargets.quitar(id) }
    }

    Box(
        modifier = modifier
            .bringIntoViewRequester(bringIntoViewRequester)
            .onGloballyPositioned { coordenadas ->
                val rect = coordenadas.boundsInWindow()
                if (rect.width > 0f && rect.height > 0f) {
                    TutorialTargets.actualizar(id, rect)
                }
            }
    ) {
        content()
    }
}
