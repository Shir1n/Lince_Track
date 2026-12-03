package com.example.lince_track.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.lince_track.R
import com.example.lince_track.data.Servicio
import com.example.lince_track.data.formatHora

/** "07:30 AM – 11:30 AM", o "07:30 AM · Día completo" si el tour ocupa el día. */
@Composable
fun horarioVisible(servicio: Servicio): String =
    if (servicio.diaCompleto) {
        "${formatHora(servicio.horaInicio)} · ${stringResource(R.string.horario_dia_completo)}"
    } else {
        "${formatHora(servicio.horaInicio)} – ${formatHora(servicio.horaFin)}"
    }

/** Lo que va junto al destino: la hora estimada de término o "Día completo". */
@Composable
fun terminoVisible(servicio: Servicio): String =
    if (servicio.diaCompleto) stringResource(R.string.horario_dia_completo) else formatHora(servicio.horaFin)
