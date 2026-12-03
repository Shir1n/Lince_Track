package com.example.lince_track.ui.historial

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.lince_track.R
import com.example.lince_track.data.CheckinServicio
import com.example.lince_track.data.ReglasCheckin
import com.example.lince_track.data.Servicio
import com.example.lince_track.data.ServicioRepository
import com.example.lince_track.data.esGuiado
import com.example.lince_track.data.formatFechaCorta
import com.example.lince_track.ui.components.AvisoServiciosCard
import com.example.lince_track.ui.theme.BarraSuperior
import com.example.lince_track.ui.tutorial.TutorialPasos
import com.example.lince_track.ui.tutorial.TutorialHelpButton
import com.example.lince_track.ui.tutorial.TutorialPantalla
import com.example.lince_track.ui.tutorial.TutorialTarget
import com.example.lince_track.ui.components.tituloVisible
import com.example.lince_track.ui.components.nombreVisible

/**
 * Servicios con check-out registrado, del más reciente al más antiguo. Solo alcanza a lo que
 * carga la app: los últimos 7 días (ver FiltroServicios).
 */
@Composable
fun ServiciosTerminadosScreen(
    onBack: () -> Unit = {},
    onServiceClick: (String) -> Unit = {}
) {
    val servicios by ServicioRepository.servicios.collectAsState()
    val checkins by ServicioRepository.checkins.collectAsState()
    // En el idioma de la app (el error del repositorio viene como UiText).
    val error = ServicioRepository.errorTexto.collectAsState().value?.asString()
    val terminados = remember(servicios, checkins) { ReglasCheckin.terminados(servicios, checkins) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        TutorialTarget(TutorialPasos.TERMINADOS_TOP_BAR) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(51.dp)
                    .background(BarraSuperior.fondo)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.cd_volver),
                        tint = BarraSuperior.contenido
                    )
                }
                Text(
                    text = stringResource(R.string.terminados_titulo),
                    color = BarraSuperior.contenido,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.weight(1f))
                TutorialHelpButton(TutorialPantalla.TERMINADOS)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            error?.let {
                TutorialTarget(TutorialPasos.TERMINADOS_LISTA, activo = terminados.isEmpty()) {
                    AvisoServiciosCard(it)
                }
            }

            if (terminados.isEmpty() && error == null) {
                TutorialTarget(TutorialPasos.TERMINADOS_LISTA) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.terminados_vacio),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            terminados.forEachIndexed { indice, servicio ->
                checkins[servicio.id]?.let { checkin ->
                    TutorialTarget(TutorialPasos.TERMINADOS_LISTA, activo = indice == 0) {
                        TerminadoCard(servicio, checkin, onClick = { onServiceClick(servicio.id) })
                    }
                }
            }
        }
    }
}

/** Entrada a esta pantalla, dentro del resumen de hoy de conductores y guías. */
@Composable
fun VerTerminadosBoton(cantidad: Int, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.History,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(stringResource(R.string.terminados_ver_boton, cantidad), fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun TerminadoCard(servicio: Servicio, checkin: CheckinServicio, onClick: () -> Unit) {
    val companero = if (servicio.esGuiado) {
        stringResource(R.string.chip_conductor, nombreVisible(servicio.conductor))
    } else {
        stringResource(R.string.chip_guia, nombreVisible(servicio.guia))
    }

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = tituloVisible(servicio.titulo),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "${formatFechaCorta(servicio.fecha, androidx.compose.ui.platform.LocalConfiguration.current.locales[0])} • ${ReglasCheckin.horario(checkin)}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.secondary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "${servicio.origen} – ${servicio.destino}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.terminados_pasajeros_companero, servicio.pasajeros, companero),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.informe_titulo),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
