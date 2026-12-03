package com.example.lince_track.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.lince_track.R
import com.example.lince_track.data.EstadoServicio
import com.example.lince_track.data.Servicio
import com.example.lince_track.data.formatFechaCorta
import com.example.lince_track.data.formatHora
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Cuántos disponibles se muestran antes de "Ver todos". */
private const val DISPONIBLES_VISIBLES = 5

/**
 * Bolsa de la oficina en el inicio del conductor y del guía: lo asignado de los próximos días que espera respuesta
 * (con su plazo) y lo que cualquiera de su rol puede tomar.
 *
 * @param servicios lo de la persona; los de [hoy] ya aparecen en la lista del día y no se repiten
 */
@Composable
fun BolsaSeccion(
    servicios: List<Servicio>,
    disponibles: List<Servicio>,
    hoy: LocalDate,
    procesandoIds: Set<String>,
    onAceptar: (Servicio) -> Unit,
    onRechazar: (Servicio) -> Unit,
    onTomar: (Servicio) -> Unit,
    onClick: (String) -> Unit
) {
    val porResponder = remember(servicios, hoy) {
        servicios.filter { it.estado == EstadoServicio.PENDIENTE && it.fecha.isAfter(hoy) }
            .sortedWith(compareBy({ it.fecha }, { it.horaInicio }))
    }
    var verTodos by rememberSaveable { mutableStateOf(false) }

    if (porResponder.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TituloSeccion(stringResource(R.string.bolsa_por_responder, porResponder.size))
            porResponder.forEach { servicio ->
                TarjetaBolsa(servicio, procesando = servicio.id in procesandoIds, onClick = { onClick(servicio.id) }) {
                    TextButton(onClick = { onRechazar(servicio) }) {
                        Text(
                            stringResource(R.string.accion_rechazar),
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (servicio.topeCon == null) Button(
                        onClick = { onAceptar(servicio) },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                    ) {
                        Text(stringResource(R.string.accion_confirmar), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (disponibles.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("bolsa_disponibles")) {
            TituloSeccion(stringResource(R.string.bolsa_disponibles, disponibles.size))
            Text(
                text = stringResource(R.string.bolsa_disponibles_ayuda),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val visibles = if (verTodos) disponibles else disponibles.take(DISPONIBLES_VISIBLES)
            visibles.forEach { servicio ->
                TarjetaBolsa(servicio, procesando = servicio.id in procesandoIds, onClick = { onClick(servicio.id) }) {
                    if (servicio.topeCon == null) Button(
                        onClick = { onTomar(servicio) },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Text(stringResource(R.string.bolsa_tomar), fontWeight = FontWeight.Bold)
                    }
                }
            }
            if (disponibles.size > DISPONIBLES_VISIBLES) {
                TextButton(onClick = { verTodos = !verTodos }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text(
                        if (verTodos) stringResource(R.string.bolsa_ver_menos)
                        else stringResource(R.string.bolsa_ver_todos, disponibles.size)
                    )
                }
            }
        }
    }
}

@Composable
private fun TituloSeccion(texto: String) {
    Text(
        text = texto,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface
    )
}

@Composable
private fun TarjetaBolsa(
    servicio: Servicio,
    procesando: Boolean,
    onClick: () -> Unit,
    acciones: @Composable () -> Unit
) {
    val locale = LocalConfiguration.current.locales[0]
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = coloresTarjeta(servicio),
        border = bordeTope(servicio),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = tituloVisible(servicio.titulo),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "${formatFechaCorta(servicio.fecha, locale)} · ${horarioVisible(servicio)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.bolsa_pasajeros_origen, servicio.pasajeros, servicio.origen),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            servicio.plazoAceptar?.let { PlazoAceptarChip(it) }
            servicio.topeCon?.let { AvisoTope(it) }
            AvisosAptitud(servicio, espacioArriba = 0.dp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (procesando) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                } else {
                    acciones()
                }
            }
        }
    }
}

/** "Acepta antes de las 14:30" (o con la fecha, si el plazo vence otro día). Si no acepta, pasa a la bolsa. */
@Composable
fun PlazoAceptarChip(plazo: Instant, zona: ZoneId = ZoneId.of("America/Santiago")) {
    val locale = LocalConfiguration.current.locales[0]
    val momento = plazo.atZone(zona)
    val texto = if (momento.toLocalDate() == LocalDate.now(zona)) {
        stringResource(R.string.bolsa_plazo_hoy, formatHora(momento.toLocalTime()))
    } else {
        stringResource(R.string.bolsa_plazo_dia, formatFechaCorta(momento.toLocalDate(), locale), formatHora(momento.toLocalTime()))
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .background(MaterialTheme.colorScheme.tertiaryContainer, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.Timer,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = texto,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onTertiaryContainer
        )
    }
}
