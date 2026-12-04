package com.example.lince_track.ui.detalle

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.lince_track.R
import com.example.lince_track.data.AuthRepository
import com.example.lince_track.data.CheckinServicio
import com.example.lince_track.data.EtiquetaInforme
import com.example.lince_track.data.InformeAporte
import com.example.lince_track.data.InformesViaje
import com.example.lince_track.data.ReglasInforme
import com.example.lince_track.data.ResultadoViaje
import com.example.lince_track.data.Rol
import com.example.lince_track.data.Servicio
import com.example.lince_track.util.InformePdfGenerator

@Composable
fun InformeViajeCard(
    servicio: Servicio,
    checkin: CheckinServicio?,
    rolActual: Rol,
    onMensaje: (String) -> Unit,
    viewModel: InformeViajeViewModel = viewModel()
) {
    val context = LocalContext.current
    val estado by viewModel.estado.collectAsState()
    val perfilUsuario by AuthRepository.perfilActual.collectAsState()
    val nombreUsuario = perfilUsuario?.nombre.orEmpty()
    val tieneCheckOut = checkin?.finalizado == true
    var mostrarDialogo by remember { mutableStateOf(false) }

    LaunchedEffect(servicio.id, tieneCheckOut) {
        viewModel.cargar(servicio, tieneCheckOut)
    }

    LaunchedEffect(estado.mensaje) {
        val msg = estado.mensaje ?: return@LaunchedEffect
        onMensaje(msg.asString(context))
        viewModel.limpiarMensaje()
    }

    LaunchedEffect(estado.guardadas) {
        if (estado.guardadas > 0) mostrarDialogo = false
    }

    val informes = estado.informes
    val miAporte = informes?.aporteDe(rolActual)
    val puedeRedactar = rolActual != Rol.ADMINISTRADOR &&
        miAporte == null &&
        (informes?.puedeRedactar == true || tieneCheckOut)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Description,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.informe_titulo),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.informe_subtitulo_compartido),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            when {
                estado.cargando && informes == null -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.informe_cargando),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                estado.error != null && informes == null -> {
                    Text(
                        text = estado.error!!.asString(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(onClick = { viewModel.reintentar() }) {
                        Text(stringResource(R.string.ruta_reintentar))
                    }
                }

                informes != null -> {
                    if (informes.cantidadAportes == 0) {
                        Text(
                            text = stringResource(
                                if (rolActual == Rol.ADMINISTRADOR) R.string.informe_vacio_admin
                                else R.string.informe_vacio_operador
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (rolActual == Rol.ADMINISTRADOR) {
                        AporteRolBloque(
                            titulo = stringResource(R.string.informe_seccion_conductor),
                            aporte = informes.conductor
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(modifier = Modifier.height(10.dp))
                        AporteRolBloque(
                            titulo = stringResource(R.string.informe_seccion_guia),
                            aporte = informes.guia
                        )
                    } else {
                        val bloques = buildList {
                            informes.conductor?.let { add(R.string.informe_seccion_conductor to it) }
                            informes.guia?.let { add(R.string.informe_seccion_guia to it) }
                        }
                        bloques.forEachIndexed { idx, (tituloRes, aporte) ->
                            if (idx > 0) {
                                Spacer(modifier = Modifier.height(10.dp))
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Spacer(modifier = Modifier.height(10.dp))
                            }
                            AporteRolBloque(
                                titulo = stringResource(tituloRes),
                                aporte = aporte
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (puedeRedactar) {
                            Button(
                                onClick = {
                                    viewModel.limpiarErrorFormulario()
                                    mostrarDialogo = true
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = stringResource(R.string.informe_btn_redactar))
                            }
                        }

                        if (informes.cantidadAportes > 0) {
                            OutlinedButton(
                                onClick = {
                                    InformePdfGenerator.compartirPdf(context, servicio, informes, checkin)
                                        .onFailure { onMensaje(context.getString(R.string.informe_error_pdf)) }
                                },
                                modifier = if (puedeRedactar) Modifier.weight(1f) else Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Share,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.informe_btn_compartir_pdf))
                            }
                        }
                    }
                }
            }
        }
    }

    if (mostrarDialogo && miAporte == null) {
        InformeViajeDialog(
            rolActual = rolActual,
            guardando = estado.guardando,
            errorFormulario = estado.errorFormulario?.asString(),
            onDismiss = { if (!estado.guardando) mostrarDialogo = false },
            onConfirm = { resultado, etiquetas, sucesos, observaciones ->
                viewModel.guardar(
                    resultado = resultado,
                    etiquetas = etiquetas,
                    sucesos = sucesos,
                    observaciones = observaciones,
                    autorNombre = nombreUsuario.ifBlank { null }
                )
            }
        )
    }
}

/**
 * El formulario del informe, abierto apenas se marca el check-out (desde el mapa). Se puede cerrar y llenar después
 * desde el detalle del servicio.
 */
@Composable
fun InformeAlTerminar(
    servicio: Servicio,
    rolActual: Rol,
    onCerrar: () -> Unit,
    onMensaje: (String) -> Unit,
    viewModel: InformeViajeViewModel = viewModel(key = "informe-al-terminar-${servicio.id}")
) {
    val context = LocalContext.current
    val estado by viewModel.estado.collectAsState()
    val perfilUsuario by AuthRepository.perfilActual.collectAsState()
    val nombreUsuario = perfilUsuario?.nombre.orEmpty()

    LaunchedEffect(servicio.id) {
        viewModel.cargar(servicio, tieneCheckOutLocal = true)
    }

    val yaEnviado = estado.informes?.aporteDe(rolActual) != null
    LaunchedEffect(yaEnviado) {
        if (yaEnviado && estado.guardadas == 0) onCerrar()
    }

    LaunchedEffect(estado.guardadas) {
        if (estado.guardadas > 0) {
            estado.mensaje?.let { onMensaje(it.asString(context)) }
            viewModel.limpiarMensaje()
            onCerrar()
        }
    }

    if (!yaEnviado) {
        InformeViajeDialog(
            rolActual = rolActual,
            guardando = estado.guardando,
            errorFormulario = estado.errorFormulario?.asString(),
            onDismiss = { if (!estado.guardando) onCerrar() },
            onConfirm = { resultado, etiquetas, sucesos, observaciones ->
                viewModel.guardar(
                    resultado = resultado,
                    etiquetas = etiquetas,
                    sucesos = sucesos,
                    observaciones = observaciones,
                    autorNombre = nombreUsuario.ifBlank { null }
                )
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AporteRolBloque(
    titulo: String,
    aporte: InformeAporte?
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = titulo,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
            if (aporte != null) {
                ResultadoBadge(aporte.resultado)
            } else {
                Text(
                    text = stringResource(R.string.informe_pendiente_rol),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (aporte != null) {
            if (aporte.autorNombre.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = aporte.autorNombre,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (aporte.etiquetas.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    aporte.etiquetas.forEach { tag ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = textoEtiqueta(tag),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = aporte.sucesos,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!aporte.observaciones.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = aporte.observaciones,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ResultadoBadge(resultado: ResultadoViaje) {
    val (fondo, texto) = when (resultado) {
        ResultadoViaje.SIN_NOVEDADES ->
            MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        ResultadoViaje.CON_OBSERVACIONES ->
            MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        ResultadoViaje.CON_INCIDENTES ->
            MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }
    Surface(shape = RoundedCornerShape(50), color = fondo) {
        Text(
            text = textoResultado(resultado),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = texto,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InformeViajeDialog(
    rolActual: Rol,
    guardando: Boolean,
    errorFormulario: String?,
    onDismiss: () -> Unit,
    onConfirm: (ResultadoViaje, List<EtiquetaInforme>, String, String) -> Unit
) {
    var resultado by remember { mutableStateOf(ResultadoViaje.SIN_NOVEDADES) }
    var etiquetas by remember { mutableStateOf(emptySet<EtiquetaInforme>()) }
    var sucesos by remember { mutableStateOf("") }
    var observaciones by remember { mutableStateOf("") }
    var ayudaExpandida by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.informe_btn_redactar),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Paso 1: Estado general predeterminado (1 toque)
                Text(
                    text = stringResource(R.string.informe_resultado_label),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ResultadoViaje.entries.forEach { opcion ->
                        FilterChip(
                            selected = resultado == opcion,
                            onClick = { resultado = opcion },
                            label = { Text(textoResultado(opcion)) }
                        )
                    }
                }

                // Paso 2: Etiquetas rápidas opcionales
                Text(
                    text = stringResource(R.string.informe_etiquetas_label),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    EtiquetaInforme.entries.forEach { tag ->
                        val activa = tag in etiquetas
                        FilterChip(
                            selected = activa,
                            onClick = {
                                etiquetas = if (activa) etiquetas - tag else etiquetas + tag
                            },
                            label = { Text(textoEtiqueta(tag)) }
                        )
                    }
                }

                // Paso 3: Panel de ayuda desplegable según rol
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { ayudaExpandida = !ayudaExpandida }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.HelpOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.informe_ayuda_titulo),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Icon(
                                imageVector = if (ayudaExpandida) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        AnimatedVisibility(visible = ayudaExpandida) {
                            Text(
                                text = stringResource(
                                    if (rolActual == Rol.GUIA) R.string.informe_ayuda_guia
                                    else R.string.informe_ayuda_conductor
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
                            )
                        }
                    }
                }

                // Paso 4: Redacción de sucesos y observaciones
                OutlinedTextField(
                    value = sucesos,
                    onValueChange = { if (it.length <= ReglasInforme.MAX_SUCESOS) sucesos = it },
                    label = { Text(stringResource(R.string.informe_sucesos_label)) },
                    placeholder = { Text(stringResource(R.string.informe_sucesos_placeholder)) },
                    supportingText = { Text("${sucesos.length}/${ReglasInforme.MAX_SUCESOS}") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !guardando
                )

                OutlinedTextField(
                    value = observaciones,
                    onValueChange = { if (it.length <= ReglasInforme.MAX_OBSERVACIONES) observaciones = it },
                    label = { Text(stringResource(R.string.informe_obs_label)) },
                    placeholder = { Text(stringResource(R.string.informe_obs_placeholder)) },
                    supportingText = { Text("${observaciones.length}/${ReglasInforme.MAX_OBSERVACIONES}") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !guardando
                )

                if (errorFormulario != null) {
                    Text(
                        text = errorFormulario,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(resultado, etiquetas.toList(), sucesos, observaciones) },
                enabled = !guardando
            ) {
                if (guardando) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Text(stringResource(R.string.informe_btn_guardar))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !guardando) {
                Text(stringResource(R.string.accion_cancelar_normal))
            }
        }
    )
}

@Composable
private fun textoResultado(r: ResultadoViaje): String = when (r) {
    ResultadoViaje.SIN_NOVEDADES -> stringResource(R.string.informe_resultado_sin_novedades)
    ResultadoViaje.CON_OBSERVACIONES -> stringResource(R.string.informe_resultado_observaciones)
    ResultadoViaje.CON_INCIDENTES -> stringResource(R.string.informe_resultado_incidentes)
}

@Composable
private fun textoEtiqueta(e: EtiquetaInforme): String = when (e) {
    EtiquetaInforme.RETRASO_TRAFICO -> stringResource(R.string.informe_tag_retraso)
    EtiquetaInforme.CLIMA_ADVERSO -> stringResource(R.string.informe_tag_clima)
    EtiquetaInforme.CAMBIO_RUTA -> stringResource(R.string.informe_tag_ruta)
    EtiquetaInforme.ASISTENCIA_PASAJERO -> stringResource(R.string.informe_tag_pasajero)
    EtiquetaInforme.OBJETO_OLVIDADO -> stringResource(R.string.informe_tag_objeto)
    EtiquetaInforme.VEHICULO_MECANICA -> stringResource(R.string.informe_tag_vehiculo)
}
