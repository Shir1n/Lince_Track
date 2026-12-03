package com.example.lince_track.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lince_track.R
import com.example.lince_track.data.CheckinServicio
import com.example.lince_track.data.EstadoServicio
import com.example.lince_track.data.ReglasCheckin
import com.example.lince_track.data.ReglasContador
import com.example.lince_track.data.Servicio
import com.example.lince_track.data.formatFechaCorta
import com.example.lince_track.data.formatHora
import com.example.lince_track.ui.historial.VerTerminadosBoton
import com.example.lince_track.ui.tutorial.TutorialTarget
import java.time.LocalDate

private val FORMA_CIFRA = RoundedCornerShape(12.dp)

/**
 * Resumen del inicio del conductor y del guía: cuántos servicios hay aceptados, pendientes y rechazados de hoy en
 * adelante. Al tocar un número se ve cuáles son.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResumenServiciosCard(
    servicios: List<Servicio>,
    checkins: Map<String, CheckinServicio>,
    hoy: LocalDate,
    tutorialTerminados: String,
    onVerTerminados: () -> Unit,
    onServiceClick: (String) -> Unit
) {
    var abierto by rememberSaveable { mutableStateOf<EstadoServicio?>(null) }
    val contador = remember(servicios, checkins, hoy) { ReglasContador.contar(servicios, checkins, hoy) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Text(
            text = stringResource(R.string.kpi_resumen),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 16.dp, top = 12.dp)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                EstadoServicio.ACEPTADO to contador.aceptados,
                EstadoServicio.PENDIENTE to contador.pendientes,
                EstadoServicio.RECHAZADO to contador.rechazados
            ).forEach { (estado, valor) ->
                Cifra(
                    valor = valor,
                    etiqueta = stringResource(etiqueta(estado)),
                    colorValor = color(estado),
                    // El contorno del color del número indica que se puede tocar.
                    modifier = Modifier
                        .weight(1f)
                        .testTag("resumen_${estado.name}")
                        .clip(FORMA_CIFRA)
                        .border(1.5.dp, color(estado), FORMA_CIFRA)
                        .clickable(role = Role.Button) { abierto = estado }
                        .padding(vertical = 8.dp, horizontal = 4.dp)
                )
            }
        }
        TutorialTarget(tutorialTerminados) {
            VerTerminadosBoton(ReglasCheckin.terminados(servicios, checkins).size, onVerTerminados)
        }
    }

    abierto?.let { estado ->
        val lista = remember(servicios, checkins, hoy, estado) {
            ReglasContador.listar(servicios, checkins, hoy, estado)
        }
        // El panel se dibuja en otra ventana, que vuelve a la letra del celular y no informa bien el espacio de los
        // botones de Android: ambos se leen aquí, en la ventana de la app, y se le entregan.
        val densidad = LocalDensity.current
        val bajoBotones = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        ModalBottomSheet(
            onDismissRequest = { abierto = null },
            containerColor = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground,
            contentWindowInsets = { WindowInsets(0, 0, 0, 0) }
        ) {
            CompositionLocalProvider(LocalDensity provides densidad) {
                ListaDelResumen(
                    titulo = stringResource(R.string.resumen_lista_titulo, stringResource(etiqueta(estado)), lista.size),
                    servicios = lista,
                    colorServicio = color(estado),
                    onClick = { id ->
                        abierto = null
                        onServiceClick(id)
                    },
                    modifier = Modifier.padding(bottom = bajoBotones)
                )
            }
        }
    }
}

@Composable
private fun ListaDelResumen(
    titulo: String,
    servicios: List<Servicio>,
    colorServicio: Color,
    onClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val locale = LocalConfiguration.current.locales[0]
    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Text(text = titulo, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        if (servicios.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.resumen_lista_vacia),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        items(servicios, key = { it.id }) { servicio ->
            Card(
                onClick = { onClick(servicio.id) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = tituloVisible(servicio.titulo),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        // El mismo color del número que se tocó.
                        color = colorServicio
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${formatFechaCorta(servicio.fecha, locale)} • ${formatHora(servicio.horaInicio)} • ${servicio.origen}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

private fun etiqueta(estado: EstadoServicio): Int = when (estado) {
    EstadoServicio.ACEPTADO -> R.string.kpi_aceptados
    EstadoServicio.PENDIENTE -> R.string.kpi_pendientes
    EstadoServicio.RECHAZADO -> R.string.kpi_rechazados
}

@Composable
private fun color(estado: EstadoServicio): Color = when (estado) {
    EstadoServicio.ACEPTADO -> MaterialTheme.colorScheme.secondary
    EstadoServicio.PENDIENTE -> MaterialTheme.colorScheme.tertiary
    EstadoServicio.RECHAZADO -> MaterialTheme.colorScheme.error
}

@Composable
private fun Cifra(valor: Int, etiqueta: String, colorValor: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = "$valor", fontSize = 28.sp, fontWeight = FontWeight.Black, color = colorValor)
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = etiqueta,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
