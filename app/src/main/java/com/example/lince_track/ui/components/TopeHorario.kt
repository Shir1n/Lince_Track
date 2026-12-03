package com.example.lince_track.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.lince_track.R
import com.example.lince_track.data.Servicio

/** Colores de la tarjeta de un servicio: roja si tiene tope de horario. */
@Composable
fun coloresTarjeta(servicio: Servicio): CardColors {
    val base = MaterialTheme.colorScheme.surface
    val fondo = if (servicio.topeCon != null) {
        MaterialTheme.colorScheme.error.copy(alpha = 0.14f).compositeOver(base)
    } else {
        base
    }
    return CardDefaults.cardColors(containerColor = fondo)
}

@Composable
fun bordeTope(servicio: Servicio): BorderStroke? =
    servicio.topeCon?.let { BorderStroke(1.5.dp, MaterialTheme.colorScheme.error) }

/** Por qué no se puede tomar: con qué servicio choca y a qué hora es ese. */
@Composable
fun AvisoTope(otro: Servicio, modifier: Modifier = Modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier.testTag("aviso_tope")) {
        Icon(
            imageVector = Icons.Outlined.EventBusy,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = stringResource(R.string.tope_horario, tituloVisible(otro.titulo), horarioVisible(otro)),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.error
        )
    }
}
