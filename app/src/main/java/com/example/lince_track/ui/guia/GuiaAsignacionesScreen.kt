 package com.example.lince_track.ui.guia

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lince_track.R
import com.example.lince_track.data.EstadoServicio
import com.example.lince_track.data.ReglasCheckin
import com.example.lince_track.data.Servicio
import com.example.lince_track.data.ServicioRepository
import com.example.lince_track.data.formatFechaCorta
import com.example.lince_track.data.formatHora
import com.example.lince_track.data.servicios.ServicioMapper
import com.example.lince_track.ui.components.AvisoServiciosCard
import com.example.lince_track.ui.components.BolsaSeccion
import com.example.lince_track.ui.components.PlazoAceptarChip
import com.example.lince_track.ui.components.EstadoServicioBadge
import com.example.lince_track.ui.components.RejectServicioDialog
import com.example.lince_track.ui.historial.VerTerminadosBoton
import kotlinx.coroutines.launch
import java.time.LocalDate
import com.example.lince_track.ui.theme.BarraSuperior
import com.example.lince_track.util.textoUi
import com.example.lince_track.ui.components.tituloVisible
import com.example.lince_track.ui.components.nombreVisible
import com.example.lince_track.ui.tutorial.TutorialPasos
import com.example.lince_track.ui.tutorial.TutorialTarget

/**
 * Lista de excursiones/traslados asignados al guía logueado.
 *
 * Basada en ServiciosScreen: muestra los servicios del día. ServicioRepository ya
 * entrega solo los del guía con sesión iniciada (por su guiaId).
 */
@Composable
fun GuiaAsignacionesScreen(
    onVerTerminados: () -> Unit = {},
    onServiceClick: (String) -> Unit = {},
    onRouteClick: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val servicios by ServicioRepository.servicios.collectAsState()
    val disponibles by ServicioRepository.disponibles.collectAsState()
    // En el idioma de la app (el error del repositorio viene como UiText).
    val error = ServicioRepository.errorTexto.collectAsState().value?.asString()
    val hoy = LocalDate.now()
    val checkins by ServicioRepository.checkins.collectAsState()
    val serviciosHoy = remember(servicios, checkins, hoy) {
        ReglasCheckin.porRealizar(servicios, checkins).filter { it.fecha == hoy }.sortedBy { it.horaInicio }
    }

    val scope = rememberCoroutineScope()
    var procesandoIds by remember { mutableStateOf(setOf<String>()) }
    var rechazoPendiente by remember { mutableStateOf<Servicio?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    fun operar(servicio: Servicio, @StringRes exito: Int? = null, op: suspend (String) -> Result<String?>) {
        if (servicio.id in procesandoIds) return
        scope.launch {
            procesandoIds = procesandoIds + servicio.id
            val resultado = op(servicio.id)
            procesandoIds = procesandoIds - servicio.id
            resultado.onSuccess { aviso ->
                when {
                    aviso != null -> snackbarHostState.showSnackbar(ServicioRepository.textoAviso(aviso).asString(context))
                    exito != null -> snackbarHostState.showSnackbar(context.getString(exito))
                }
            }.onFailure { e ->
                snackbarHostState.showSnackbar(e.textoUi(R.string.error_operacion).asString(context))
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            TutorialTarget(TutorialPasos.GUIA_TOP_BAR) { TopBar() }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                TutorialTarget(TutorialPasos.GUIA_RESUMEN) {
                    SummaryKpiCard(
                        serviciosHoy,
                        ReglasCheckin.terminados(servicios, checkins).size,
                        onVerTerminados
                    )
                }

                TutorialTarget(TutorialPasos.GUIA_HOY, activo = serviciosHoy.isEmpty() && error != null) {
                    Text(
                        text = stringResource(
                            R.string.guia_asignaciones_titulo,
                            formatFechaCorta(
                                hoy,
                                androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
                            )
                        ),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                error?.let { AvisoServiciosCard(it) }

                if (serviciosHoy.isEmpty() && error == null) {
                    TutorialTarget(TutorialPasos.GUIA_HOY) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CalendarMonth,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = stringResource(R.string.guia_asignaciones_vacio),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    // El tutorial resalta las acciones de la primera asignación pendiente, que es
                    // donde realmente aparecen los botones de confirmar y rechazar.
                    val indicePendiente = serviciosHoy.indexOfFirst { it.estado == EstadoServicio.PENDIENTE }
                    serviciosHoy.forEachIndexed { indice, servicio ->
                        TutorialTarget(TutorialPasos.GUIA_HOY, activo = indice == 0) {
                            ServicioCard(
                                servicio = servicio,
                                procesando = servicio.id in procesandoIds,
                                onAceptar = { operar(servicio, op = ServicioRepository::aceptar) },
                                onRechazar = { rechazoPendiente = servicio },
                                onClick = { onServiceClick(servicio.id) },
                                onRouteClick = { onRouteClick(servicio.id) },
                                destacarTutorial = indice == indicePendiente
                            )
                        }
                    }
                }

                BolsaSeccion(
                    servicios = servicios,
                    disponibles = disponibles,
                    hoy = hoy,
                    procesandoIds = procesandoIds,
                    onAceptar = { operar(it, op = ServicioRepository::aceptar) },
                    onRechazar = { rechazoPendiente = it },
                    onTomar = { operar(it, R.string.bolsa_tomado, ServicioRepository::aceptar) },
                    onClick = onServiceClick
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }

    rechazoPendiente?.let { servicio ->
        RejectServicioDialog(
            servicio = servicio,
            onDismiss = { rechazoPendiente = null },
            onConfirm = { motivo, observaciones ->
                operar(servicio) { ServicioRepository.rechazar(it, motivo, observaciones) }
                rechazoPendiente = null
            }
        )
    }
}

@Composable
private fun TopBar() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(72.dp)
            .background(BarraSuperior.fondo)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.app_name),
                color = BarraSuperior.contenido,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(50))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.rol_guia_sernatur),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun SummaryKpiCard(servicios: List<Servicio>, terminados: Int, onVerTerminados: () -> Unit) {
    val aceptados = servicios.filter { it.estado == EstadoServicio.ACEPTADO }
    val pendientes = servicios.filter { it.estado == EstadoServicio.PENDIENTE }
    val totalPasajeros = (aceptados + pendientes).sumOf { it.pasajeros }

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
                .padding(top = 8.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            KpiStat(
                valor = "$totalPasajeros",
                etiqueta = stringResource(R.string.kpi_pasajeros_hoy),
                colorValor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            KpiStat(
                valor = "${aceptados.size}",
                etiqueta = stringResource(R.string.kpi_tours_aceptados),
                colorValor = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.weight(1f)
            )
            KpiStat(
                valor = "${pendientes.size}",
                etiqueta = stringResource(R.string.kpi_tours_pendientes),
                colorValor = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.weight(1f)
            )
        }
        TutorialTarget(TutorialPasos.GUIA_TERMINADOS) {
            VerTerminadosBoton(terminados, onVerTerminados)
        }
    }
}

@Composable
private fun KpiStat(
    valor: String,
    etiqueta: String,
    colorValor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = valor,
            fontSize = 28.sp,
            fontWeight = FontWeight.Black,
            color = colorValor
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = etiqueta,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ServicioCard(
    servicio: Servicio,
    procesando: Boolean,
    onAceptar: () -> Unit,
    onRechazar: () -> Unit,
    onClick: () -> Unit,
    onRouteClick: () -> Unit,
    destacarTutorial: Boolean = false
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = tituloVisible(servicio.titulo),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                EstadoServicioBadge(servicio.estado)
            }
            if (servicio.estado == EstadoServicio.PENDIENTE) {
                servicio.plazoAceptar?.let {
                    Spacer(modifier = Modifier.height(6.dp))
                    PlazoAceptarChip(it)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "${formatHora(servicio.horaInicio)} – ${formatHora(servicio.horaFin)}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(10.dp))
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
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetaChip(stringResource(R.string.chip_pasajeros, servicio.pasajeros))
                // Un servicio guiado sin transporte no necesita la etiqueta.
                if (servicio.conductor != ServicioMapper.SIN_TRANSPORTISTA) {
                    MetaChip(stringResource(R.string.chip_conductor, nombreVisible(servicio.conductor)))
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                when (servicio.estado) {
                    EstadoServicio.PENDIENTE -> {
                        if (procesando) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            TutorialTarget(TutorialPasos.GUIA_ACCIONES, activo = destacarTutorial) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Button(
                                        onClick = onAceptar,
                                        shape = RoundedCornerShape(50),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.secondary
                                        )
                                    ) {
                                        Text(stringResource(R.string.accion_confirmar), fontWeight = FontWeight.Bold)
                                    }
                                    TextButton(onClick = onRechazar) {
                                        Text(
                                            text = stringResource(R.string.accion_rechazar),
                                            color = MaterialTheme.colorScheme.error,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                    EstadoServicio.ACEPTADO -> {
                        OutlinedButton(
                            onClick = onRouteClick,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.primary
                            )
                        ) {
                            Text(stringResource(R.string.accion_ver_ruta), fontWeight = FontWeight.SemiBold)
                        }
                    }
                    EstadoServicio.RECHAZADO -> {
                        OutlinedButton(
                            onClick = onClick,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        ) {
                            Text(stringResource(R.string.accion_ver_detalle), fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetaChip(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .background(
                MaterialTheme.colorScheme.surfaceVariant,
                RoundedCornerShape(50)
            )
            .padding(horizontal = 12.dp, vertical = 4.dp)
    )
}
