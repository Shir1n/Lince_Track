package com.example.lince_track.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import com.example.lince_track.ui.tutorial.TutorialHelpButton
import com.example.lince_track.ui.tutorial.TutorialPantalla
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.lince_track.R
import com.example.lince_track.data.EtiquetaInforme
import com.example.lince_track.data.InformeAporte
import com.example.lince_track.data.ResultadoViaje
import com.example.lince_track.data.Rol
import com.example.lince_track.ui.theme.BarraSuperior
import com.example.lince_track.util.InformePdfGenerator
import kotlinx.coroutines.launch

/**
 * Bandeja centralizada de Informes Post-Viaje para Coordinación / Administrador.
 * Permite explorar por persona (con historial individual y exportación PDF) o por viaje (con filtro por resultado).
 */
@Composable
fun AdminInformesScreen(
    onBack: () -> Unit,
    onServiceClick: (String) -> Unit,
    viewModel: AdminInformesViewModel = viewModel()
) {
    val context = LocalContext.current
    val estado by viewModel.estado.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) { viewModel.cargar() }

    val personaActiva = estado.personaSeleccionada

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Barra superior
            com.example.lince_track.ui.tutorial.TutorialTarget(
                com.example.lince_track.ui.tutorial.TutorialPasos.ADMIN_INFORMES_TOP_BAR
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(51.dp)
                        .background(BarraSuperior.fondo)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        if (personaActiva != null) viewModel.abrirPersona(null) else onBack()
                    }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_volver),
                            tint = BarraSuperior.contenido
                        )
                    }
                    Text(
                        text = if (personaActiva != null) {
                            stringResource(R.string.admin_informes_historial_de, personaActiva.nombre)
                        } else {
                            stringResource(R.string.admin_informes_titulo)
                        },
                        color = BarraSuperior.contenido,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { viewModel.cargar(forzar = true) }) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = stringResource(R.string.ruta_reintentar),
                            tint = BarraSuperior.contenido
                        )
                    }
                    TutorialHelpButton(TutorialPantalla.ADMIN_INFORMES)
                }
            }

            if (personaActiva == null) {
                com.example.lince_track.ui.tutorial.TutorialTarget(
                    com.example.lince_track.ui.tutorial.TutorialPasos.ADMIN_INFORMES_TABS
                ) {
                    TabRow(selectedTabIndex = estado.pestana.ordinal) {
                        Tab(
                            selected = estado.pestana == PestanaAdminInformes.POR_PERSONA,
                            onClick = { viewModel.seleccionarPestana(PestanaAdminInformes.POR_PERSONA) },
                            text = { Text(stringResource(R.string.admin_informes_tab_personas)) }
                        )
                        Tab(
                            selected = estado.pestana == PestanaAdminInformes.POR_VIAJE,
                            onClick = { viewModel.seleccionarPestana(PestanaAdminInformes.POR_VIAJE) },
                            text = { Text(stringResource(R.string.admin_informes_tab_viajes)) }
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when {
                    estado.cargando && estado.todos.isEmpty() -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(stringResource(R.string.informe_cargando))
                        }
                    }

                    estado.error != null && estado.todos.isEmpty() -> {
                        Text(
                            text = estado.error!!.asString(),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Button(onClick = { viewModel.cargar(forzar = true) }) {
                            Text(stringResource(R.string.ruta_reintentar))
                        }
                    }

                    estado.todos.isEmpty() -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Description,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.admin_informes_vacio),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    personaActiva != null -> {
                        HistorialPersonaContenido(
                            persona = personaActiva,
                            onExportarPdf = {
                                InformePdfGenerator.compartirHistorialPersonaPdf(
                                    context,
                                    personaActiva.nombre,
                                    personaActiva.informes
                                ).onFailure {
                                    scope.launch { snackbar.showSnackbar(context.getString(R.string.informe_error_pdf)) }
                                }
                            },
                            onServiceClick = onServiceClick
                        )
                    }

                    else -> {
                        KpiResumenRow(
                            sinNovedades = estado.totalSinNovedades,
                            observaciones = estado.totalObservaciones,
                            incidentes = estado.totalIncidentes
                        )

                        OutlinedTextField(
                            value = estado.busqueda,
                            onValueChange = viewModel::actualizarBusqueda,
                            placeholder = { Text(stringResource(R.string.admin_informes_buscar)) },
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        )

                        if (estado.pestana == PestanaAdminInformes.POR_PERSONA) {
                            FiltrosRolRow(
                                rolSeleccionado = estado.filtroRol,
                                onSelect = viewModel::filtrarRol
                            )
                            val personas = estado.personasFiltradas
                            if (personas.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.admin_informes_sin_resultados),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                personas.forEachIndexed { idx, persona ->
                                    com.example.lince_track.ui.tutorial.TutorialTarget(
                                        com.example.lince_track.ui.tutorial.TutorialPasos.ADMIN_INFORMES_LISTA,
                                        activo = idx == 0
                                    ) {
                                        PersonaResumenCard(
                                            persona = persona,
                                            onClick = { viewModel.abrirPersona(persona.clave) }
                                        )
                                    }
                                }
                            }
                        } else {
                            FiltrosResultadoRow(
                                seleccionado = estado.filtroResultado,
                                onSelect = viewModel::filtrarResultado
                            )
                            val viajes = estado.viajesFiltrados
                            if (viajes.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.admin_informes_sin_resultados),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                viajes.forEach { grupo ->
                                    ViajeInformesCard(
                                        grupo = grupo,
                                        onVerServicio = { onServiceClick(grupo.servicioIdPrincipal.toString()) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun KpiResumenRow(sinNovedades: Int, observaciones: Int, incidentes: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        KpiChip(
            titulo = stringResource(R.string.informe_resultado_sin_novedades),
            valor = sinNovedades,
            fondo = MaterialTheme.colorScheme.secondaryContainer,
            texto = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.weight(1f)
        )
        KpiChip(
            titulo = stringResource(R.string.informe_resultado_observaciones),
            valor = observaciones,
            fondo = MaterialTheme.colorScheme.tertiaryContainer,
            texto = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.weight(1f)
        )
        KpiChip(
            titulo = stringResource(R.string.informe_resultado_incidentes),
            valor = incidentes,
            fondo = MaterialTheme.colorScheme.errorContainer,
            texto = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun KpiChip(
    titulo: String,
    valor: Int,
    fondo: androidx.compose.ui.graphics.Color,
    texto: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = fondo
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = valor.toString(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = texto
            )
            Text(
                text = titulo,
                style = MaterialTheme.typography.labelSmall,
                color = texto,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                minLines = 2,
                maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FiltrosRolRow(rolSeleccionado: Rol?, onSelect: (Rol?) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = rolSeleccionado == null,
            onClick = { onSelect(null) },
            label = { Text(stringResource(R.string.admin_informes_filtro_todos)) }
        )
        FilterChip(
            selected = rolSeleccionado == Rol.CONDUCTOR,
            onClick = { onSelect(Rol.CONDUCTOR) },
            label = { Text(stringResource(R.string.admin_informes_filtro_conductores)) }
        )
        FilterChip(
            selected = rolSeleccionado == Rol.GUIA,
            onClick = { onSelect(Rol.GUIA) },
            label = { Text(stringResource(R.string.admin_informes_filtro_guias)) }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FiltrosResultadoRow(seleccionado: ResultadoViaje?, onSelect: (ResultadoViaje?) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = seleccionado == null,
            onClick = { onSelect(null) },
            label = { Text(stringResource(R.string.admin_informes_filtro_todos)) }
        )
        ResultadoViaje.entries.forEach { res ->
            FilterChip(
                selected = seleccionado == res,
                onClick = { onSelect(res) },
                label = { Text(textoResultadoAdmin(res)) }
            )
        }
    }
}

@Composable
private fun PersonaResumenCard(persona: PersonaInformesResumen, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Person,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = persona.nombre,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(
                        if (persona.rol == Rol.GUIA) R.string.informe_seccion_guia
                        else R.string.informe_seccion_conductor
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = stringResource(R.string.admin_informes_conteo_persona, persona.total),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                if (persona.conIncidentes > 0) {
                    Text(
                        text = stringResource(R.string.admin_informes_incidentes_persona, persona.conIncidentes),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistorialPersonaContenido(
    persona: PersonaInformesResumen,
    onExportarPdf: () -> Unit,
    onServiceClick: (String) -> Unit
) {
    OutlinedButton(
        onClick = onExportarPdf,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)
    ) {
        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(stringResource(R.string.admin_informes_exportar_historial))
    }

    persona.informes.forEach { informe ->
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.informe_pdf_reserva, informe.referenciaReserva),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    EstadoResultadoChip(informe.resultado)
                }
                if (informe.etiquetas.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        informe.etiquetas.forEach { tag ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = textoEtiquetaAdmin(tag),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = informe.sucesos,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!informe.observaciones.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = informe.observaciones,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                TextButton(onClick = { onServiceClick(informe.servicioId.toString()) }) {
                    Text(stringResource(R.string.admin_informes_ver_servicio))
                }
            }
        }
    }
}

@Composable
private fun ViajeInformesCard(grupo: ViajeInformesGrupo, onVerServicio: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onVerServicio),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.informe_pdf_reserva, grupo.referenciaReserva),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.admin_informes_badge, grupo.aportes.size),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            ResumenAporteCompacto(
                etiquetaRol = stringResource(R.string.informe_seccion_conductor),
                aporte = grupo.conductor
            )
            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(8.dp))
            ResumenAporteCompacto(
                etiquetaRol = stringResource(R.string.informe_seccion_guia),
                aporte = grupo.guia
            )
        }
    }
}

@Composable
private fun ResumenAporteCompacto(etiquetaRol: String, aporte: InformeAporte?) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (aporte != null && aporte.autorNombre.isNotBlank()) "$etiquetaRol · ${aporte.autorNombre}" else etiquetaRol,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
            if (aporte != null) {
                EstadoResultadoChip(aporte.resultado)
            } else {
                Text(
                    text = stringResource(R.string.informe_pendiente_rol),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (aporte != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = aporte.sucesos,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun EstadoResultadoChip(resultado: ResultadoViaje) {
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
            text = textoResultadoAdmin(resultado),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = texto,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun textoResultadoAdmin(r: ResultadoViaje): String = when (r) {
    ResultadoViaje.SIN_NOVEDADES -> stringResource(R.string.informe_resultado_sin_novedades)
    ResultadoViaje.CON_OBSERVACIONES -> stringResource(R.string.informe_resultado_observaciones)
    ResultadoViaje.CON_INCIDENTES -> stringResource(R.string.informe_resultado_incidentes)
}

@Composable
private fun textoEtiquetaAdmin(e: EtiquetaInforme): String = when (e) {
    EtiquetaInforme.RETRASO_TRAFICO -> stringResource(R.string.informe_tag_retraso)
    EtiquetaInforme.CLIMA_ADVERSO -> stringResource(R.string.informe_tag_clima)
    EtiquetaInforme.CAMBIO_RUTA -> stringResource(R.string.informe_tag_ruta)
    EtiquetaInforme.ASISTENCIA_PASAJERO -> stringResource(R.string.informe_tag_pasajero)
    EtiquetaInforme.OBJETO_OLVIDADO -> stringResource(R.string.informe_tag_objeto)
    EtiquetaInforme.VEHICULO_MECANICA -> stringResource(R.string.informe_tag_vehiculo)
}
