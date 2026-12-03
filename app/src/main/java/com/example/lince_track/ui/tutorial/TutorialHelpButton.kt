package com.example.lince_track.ui.tutorial

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import com.example.lince_track.R
import com.example.lince_track.data.AuthRepository
import com.example.lince_track.ui.theme.BarraSuperior

/** Acceso al recorrido de la pantalla actual, disponible desde su barra superior. */
@Composable
fun TutorialHelpButton(pantalla: TutorialPantalla) {
    val rol by AuthRepository.rolActual.collectAsState()
    val rolActual = rol ?: return

    IconButton(onClick = { TutorialController.iniciar(rolActual, pantalla) }) {
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
            contentDescription = stringResource(R.string.tutorial_abrir_pantalla),
            tint = BarraSuperior.contenido
        )
    }
}
