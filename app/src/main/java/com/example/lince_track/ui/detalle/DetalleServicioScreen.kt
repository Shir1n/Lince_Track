package com.example.lince_track.ui.detalle

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lince_track.ui.components.horarioVisible
import com.example.lince_track.ui.components.AvisoTope
import com.example.lince_track.ui.components.AvisosAptitud
import com.example.lince_track.ui.components.terminoVisible
import com.example.lince_track.R
import com.example.lince_track.data.AuthRepository
import com.example.lince_track.data.CheckinServicio
import com.example.lince_track.data.EstadoServicio
import com.example.lince_track.data.IncidenciaServicio
import com.example.lince_track.data.ReglasCheckin
import com.example.lince_track.data.ReglasIncidencia
import com.example.lince_track.data.Rol
import com.example.lince_track.data.Servicio
import com.example.lince_track.data.ServicioRepository
import com.example.lince_track.data.formatHora
import com.example.lince_track.data.formatFechaCorta
import com.example.lince_track.data.EstadoReserva
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import com.example.lince_track.data.formatPrecioCLP
import com.example.lince_track.data.ReglasVehiculo
import com.example.lince_track.ui.components.nombreTipoVehiculo
import com.example.lince_track.ui.components.EstadoServicioBadge
import com.example.lince_track.ui.components.UltimaPosicionCard
import com.example.lince_track.ui.components.IncidenciaCard
import com.example.lince_track.ui.components.RejectServicioDialog
import com.example.lince_track.ui.components.ReportarIncidenciaDialog
import com.example.lince_track.ui.components.rememberEnviarIncidencia
import com.example.lince_track.util.abrirWhatsApp
import kotlinx.coroutines.launch
import com.example.lince_track.ui.theme.BarraSuperior
import com.example.lince_track.ui.tutorial.TutorialPasos
import com.example.lince_track.ui.tutorial.TutorialHelpButton
import com.example.lince_track.ui.tutorial.TutorialPantalla
import com.example.lince_track.ui.tutorial.TutorialTarget
import com.example.lince_track.util.textoUi
import com.example.lince_track.ui.components.tituloVisible
import com.example.lince_track.ui.components.nombreVisible

@Composable
fun DetalleServicioScreen(
    servicioId: String,
    onBack: () -> Unit = {},
    onOpenRoute: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val servicios by ServicioRepository.servicios.collectAsState()
    val disponibles by ServicioRepository.disponibles.collectAsState()
    // Un servicio de la bolsa también se abre aquí, para tomarlo.
    val servicio = remember(servicios, disponibles, servicioId) {
        servicios.find { it.id == servicioId } ?: disponibles.find { it.id == servicioId }
    }
    val checkins by ServicioRepository.checkins.collectAsState()
    val incidencias by ServicioRepository.incidencias.collectAsState()
    val rolActual by AuthRepository.rolActual.collectAsState()
    var showIncidenciaDialog by remember { mutableStateOf(false) }
 
    val scope = rememberCoroutineScope()
    var procesando by remember { mutableStateOf(false) }
    var showRejectDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val enviarIncidencia = rememberEnviarIncidencia(servicioId, snackbarHostState)

    // Al aceptar se queda aquí, con "Ver Ruta" a mano; al rechazar vuelve de inmediato,
    // salvo que haya que avisar algo primero (por ejemplo, que no hay conexión).
    fun operar(volverAlTerminar: Boolean, op: suspend (String) -> Result<String?>) {
        if (servicio == null || procesando) return
        scope.launch {
            procesando = true
            val resultado = op(servicio.id)
            procesando = false
            resultado.onSuccess { aviso ->
                if (volverAlTerminar) {
                    if (aviso != null) snackbarHostState.showSnackbar(ServicioRepository.textoAviso(aviso).asString(context))
                    onBack()
                } else {
                    snackbarHostState.showSnackbar(
                        aviso?.let { ServicioRepository.textoAviso(it).asString(context) }
                            ?: context.getString(R.string.detalle_confirmada)
                    )
                }
            }.onFailure { e ->
                snackbarHostState.showSnackbar(e.textoUi(R.string.error_operacion).asString(context))
            }
        }
    }

    if (servicio == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.detalle_no_encontrado),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onBack,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text(stringResource(R.string.cd_volver))
                }
            }
        }
        return
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            TutorialTarget(TutorialPasos.DETALLE_TOP_BAR) {
                DetalleTopBar(onBack = onBack)
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                TutorialTarget(TutorialPasos.DETALLE_CABECERA) {
                    ServiceHeaderCard(servicio)
                }
                TutorialTarget(TutorialPasos.DETALLE_HORARIO) {
                    RouteScheduleCard(servicio)
                }
                PassengersCard(servicio)
                // Lista de pasajeros con su atención especial y quién subió (backend propio). Un servicio libre en la
                // bolsa todavía no es de nadie: el backend no le muestra los pasajeros (datos personales) y respondería 403.
                if (!servicio.enBolsa || rolActual == Rol.ADMINISTRADOR) {
                    TutorialTarget(TutorialPasos.DETALLE_PASAJEROS) {
                        PasajerosCard(
                            servicio = servicio,
                            esCoordinador = rolActual == Rol.ADMINISTRADOR,
                            onMensaje = { texto -> scope.launch { snackbarHostState.showSnackbar(texto) } }
                        )
                    }
                }
                GuideCard(servicio)
                // Coordinación: última posición informada mientras el servicio está en curso.
                if (rolActual == Rol.ADMINISTRADOR && checkins[servicio.id] != null) {
                    UltimaPosicionCard(servicio.id)
                }
                IncidenciasSeccion(
                    servicio = servicio,
                    incidencias = ReglasIncidencia.deServicio(incidencias, servicio.id),
                    puedeReportar = rolActual != Rol.ADMINISTRADOR &&
                        ReglasIncidencia.puedeReportar(servicio, checkins[servicio.id]),
                    onReportar = { showIncidenciaDialog = true },
                    onResolver = { incidencia: IncidenciaServicio ->
                        scope.launch {
                            ServicioRepository.resolverIncidencia(incidencia)
                                .onSuccess { aviso -> if (aviso != null) snackbarHostState.showSnackbar(ServicioRepository.textoAviso(aviso).asString(context)) }
                                .onFailure { e ->
                                    snackbarHostState.showSnackbar(
                                        e.textoUi(R.string.detalle_error_resolver).asString(context)
                                    )
                                }
                        }
                        Unit
                    }.takeIf { rolActual == Rol.ADMINISTRADOR }
                )
                rolActual?.let { rol ->
                    if (!servicio.enBolsa && com.example.lince_track.data.ReglasInforme.debeMostrarTarjeta(rol, checkins[servicio.id])) {
                        TutorialTarget(TutorialPasos.DETALLE_INFORME) {
                            InformeViajeCard(
                                servicio = servicio,
                                checkin = checkins[servicio.id],
                                rolActual = rol,
                                onMensaje = { texto -> scope.launch { snackbarHostState.showSnackbar(texto) } }
                            )
                        }
                    }
                }
            }

            TutorialTarget(TutorialPasos.DETALLE_ACCIONES) {
                BottomActions(
                    servicio = servicio,
                    checkin = checkins[servicio.id],
                    procesando = procesando,
                    onConfirm = { operar(volverAlTerminar = false, ServicioRepository::aceptar) },
                    onReject = { showRejectDialog = true },
                    onOpenRoute = { onOpenRoute(servicio.id) }
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }

    if (showIncidenciaDialog) {
        ReportarIncidenciaDialog(
            onDismiss = { showIncidenciaDialog = false },
            onConfirm = { tipo, detalle ->
                showIncidenciaDialog = false
                enviarIncidencia(tipo, detalle)
            }
        )
    }

    if (showRejectDialog) {
        RejectServicioDialog(
            servicio = servicio,
            onDismiss = { showRejectDialog = false },
            onConfirm = { motivo, observaciones ->
                showRejectDialog = false
                operar(volverAlTerminar = true) { ServicioRepository.rechazar(it, motivo, observaciones) }
            }
        )
    }
}

@Composable
private fun DetalleTopBar(onBack: () -> Unit) {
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
            text = stringResource(R.string.detalle_titulo),
            color = BarraSuperior.contenido,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.weight(1f))
        TutorialHelpButton(TutorialPantalla.DETALLE)
    }
}

@Composable
private fun ServiceHeaderCard(servicio: Servicio) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = tituloVisible(servicio.titulo),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            // Cuándo es: sin esto, la única fecha a la vista era la de la última actualización en Southbound.
            Text(
                text = "${formatFechaCorta(servicio.fecha, LocalConfiguration.current.locales[0])} · ${horarioVisible(servicio)}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(top = 6.dp)
            )
            Text(
                text = stringResource(R.string.detalle_reserva, servicio.reserva),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )
            // Una reserva sin confirmar puede caerse: se avisa aunque el servicio esté confirmado.
            val textoReserva = when (EstadoReserva.desde(servicio.estadoReserva)) {
                EstadoReserva.EN_SOLICITUD -> R.string.reserva_en_solicitud
                EstadoReserva.LISTA_DE_ESPERA -> R.string.reserva_lista_espera
                EstadoReserva.CANCELADA -> R.string.reserva_cancelada
                EstadoReserva.CONFIRMADA -> null
            }
            textoReserva?.let {
                Text(
                    text = stringResource(it),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            // Agencia que vendió el servicio (cliente de Southbound), si la API la trae.
            if (servicio.agencia.isNotBlank()) {
                Text(
                    text = if (servicio.agenciaPais.isNotBlank()) {
                        stringResource(R.string.detalle_agencia_pais, servicio.agencia, servicio.agenciaPais)
                    } else {
                        stringResource(R.string.detalle_agencia, servicio.agencia)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            servicio.actualizadoApi?.let { cuando ->
                Text(
                    text = stringResource(
                        R.string.detalle_actualizado_api,
                        formatFechaCorta(cuando.toLocalDate(), LocalConfiguration.current.locales[0]),
                        formatHora(cuando.toLocalTime())
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            EstadoServicioBadge(servicio.estado)
            // La API aún no trae tarifa: sin ella no se muestra.
            if (servicio.tarifa > 0) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = stringResource(R.string.detalle_tarifa_label),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.detalle_tarifa_valor, formatPrecioCLP(servicio.tarifa)),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun RouteScheduleCard(servicio: Servicio) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = stringResource(R.string.detalle_ruta_horario),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = Icons.Outlined.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.size(10.dp))
                Text(
                    text = "${servicio.origen}  •  ${formatHora(servicio.horaInicio)}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = Icons.Outlined.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.size(10.dp))
                Text(
                    text = "${servicio.destino}  •  ${terminoVisible(servicio)}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun PassengersCard(servicio: Servicio) {
    val context = LocalContext.current

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Groups,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.detalle_pasajeros, servicio.pasajeros),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            // Con niños se separa: pueden necesitar silla o tarifa distinta.
            if (servicio.ninos > 0) {
                Text(
                    text = pluralStringResource(R.plurals.detalle_adultos, servicio.adultos, servicio.adultos) + " · " +
                        pluralStringResource(R.plurals.detalle_ninos, servicio.ninos, servicio.ninos),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 28.dp, top = 2.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Translate,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.detalle_idioma_tour, servicio.idiomaTour),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            VehiculoInfo(servicio)
            AvisosAptitud(servicio, espacioArriba = 8.dp)

            Spacer(modifier = Modifier.height(14.dp))


            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.detalle_lider_grupo),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = servicio.liderGrupo,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = servicio.fonoLider,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = {
                    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${servicio.fonoLider}"))
                    context.startActivity(intent)
                }) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(MaterialTheme.colorScheme.surface, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Call,
                            contentDescription = stringResource(R.string.cd_llamar_lider),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                IconButton(onClick = {
                    abrirWhatsApp(context, servicio.fonoLider)
                }) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(MaterialTheme.colorScheme.surface, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Chat,
                            contentDescription = stringResource(R.string.cd_whatsapp_lider),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (servicio.notasGrupo.isNotBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier
                            .padding(top = 1.dp)
                            .size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = servicio.notasGrupo,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

/** Vehículo que trae la API (tipo, patente y asientos) y un aviso si el grupo no cabe. */
@Composable
private fun VehiculoInfo(servicio: Servicio) {
    val vehiculo = servicio.vehiculo ?: return
    val tipo = nombreTipoVehiculo(vehiculo.tipo)
    val asientos = vehiculo.capacidad.takeIf { it > 0 }?.let { stringResource(R.string.vehiculo_asientos, it) }
    val texto = listOf(tipo, vehiculo.patente.trim(), asientos.orEmpty()).filter { it.isNotBlank() }.joinToString(" · ")
    if (texto.isBlank()) return

    Spacer(modifier = Modifier.height(8.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = Icons.Outlined.DirectionsCar,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = texto,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }

    if (ReglasVehiculo.sobrecupo(servicio) > 0) {
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.errorContainer, RoundedCornerShape(10.dp))
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.detalle_sobrecupo, servicio.pasajeros, vehiculo.capacidad),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
        }
    }
}

@Composable
private fun IncidenciasSeccion(
    servicio: Servicio,
    incidencias: List<IncidenciaServicio>,
    puedeReportar: Boolean,
    onReportar: () -> Unit,
    onResolver: ((IncidenciaServicio) -> Unit)?
) {
    if (incidencias.isEmpty() && !puedeReportar) return

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (incidencias.isNotEmpty()) {
            Text(
                text = stringResource(R.string.detalle_incidencias_titulo, servicio.reserva),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        incidencias.forEach { incidencia ->
            IncidenciaCard(
                incidencia = incidencia,
                onResolver = onResolver?.let { resolver -> { resolver(incidencia) } }
            )
        }
        if (puedeReportar) {
            OutlinedButton(
                onClick = onReportar,
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Outlined.Warning,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.detalle_reportar_incidencia), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun GuideCard(servicio: Servicio) {
    val rolActual by AuthRepository.rolActual.collectAsState()
    val esGuia = rolActual == Rol.GUIA
    val etiqueta = stringResource(
        if (esGuia) R.string.detalle_conductor_asignado else R.string.detalle_guia_asignado
    )
    val nombre = nombreVisible(if (esGuia) servicio.conductor else servicio.guia)
    val context = LocalContext.current
    // Con la otra persona ya confirmada, su nombre abre su perfil.
    val uidCompanero = servicio.uidCompanero
    var verPerfil by remember { mutableStateOf(false) }
    if (verPerfil && uidCompanero != null) {
        PerfilCompaneroDialog(
            nombre = nombre,
            rol = if (esGuia) Rol.CONDUCTOR else Rol.GUIA,
            uid = uidCompanero,
            idApi = servicio.idApiCompanero,
            telefono = servicio.telefonoCompanero,
            onCerrar = { verPerfil = false }
        )
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .then(
                        if (uidCompanero != null) {
                            Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClickLabel = stringResource(R.string.companero_ver_perfil)) { verPerfil = true }
                        } else {
                            Modifier
                        }
                    )
            ) {
                Text(
                    text = "$etiqueta: $nombre",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (uidCompanero != null) {
                    Text(
                        text = stringResource(R.string.companero_ver_perfil),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            IconButton(onClick = {
                val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${servicio.telefonoCompanero}"))
                context.startActivity(intent)
            }) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Call,
                        contentDescription = stringResource(
                            if (esGuia) R.string.cd_llamar_conductor else R.string.cd_llamar_guia
                        ),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            IconButton(onClick = { abrirWhatsApp(context, servicio.telefonoCompanero) }) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Chat,
                        contentDescription = stringResource(
                            if (esGuia) R.string.cd_whatsapp_conductor else R.string.cd_whatsapp_guia
                        ),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomActions(
    servicio: Servicio,
    checkin: CheckinServicio?,
    procesando: Boolean,
    onConfirm: () -> Unit,
    onReject: () -> Unit,
    onOpenRoute: () -> Unit
) {
    val rol by AuthRepository.rolActual.collectAsState()
    val puedeResponder = rol != Rol.ADMINISTRADOR

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Un servicio terminado ya no se responde ni se vuelve a registrar.
        if (checkin != null && ReglasCheckin.estaTerminado(servicio, checkin)) {
            Text(
                text = stringResource(R.string.detalle_servicio_terminado, ReglasCheckin.horario(checkin)),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.secondary
            )
            return@Row
        }
        when (servicio.estado) {
            EstadoServicio.PENDIENTE -> {
                if (procesando) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                    }
                } else if (puedeResponder) {
                    val topeCon = servicio.topeCon
                    // Con tope de horario no hay botón para tomar ni confirmar: en su lugar, el motivo.
                    if (topeCon != null) AvisoTope(topeCon, Modifier.weight(1f))
                    else Button(
                        onClick = onConfirm,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                    ) {
                        Text(
                            stringResource(if (servicio.enBolsa) R.string.bolsa_tomar else R.string.detalle_confirmar_asignacion),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    // Lo de la bolsa no es de nadie: no hay nada que rechazar.
                    if (!servicio.enBolsa) OutlinedButton(
                        onClick = onReject,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.height(50.dp)
                    ) {
                        Text(stringResource(R.string.accion_rechazar), fontWeight = FontWeight.Bold)
                    }
                }
            }
            EstadoServicio.ACEPTADO -> {
                Button(
                    onClick = onOpenRoute,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LocationOn,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(
                            if (puedeResponder) R.string.detalle_ver_ruta_checkin
                            else R.string.detalle_ver_ruta_checkin_mapa
                        ),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (puedeResponder) {
                    OutlinedButton(
                        onClick = onReject,
                        enabled = !procesando,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.height(50.dp)
                    ) {
                        Text(stringResource(R.string.accion_rechazar), fontWeight = FontWeight.Bold)
                    }
                }
            }
            EstadoServicio.RECHAZADO -> {
                Icon(
                    imageVector = Icons.Outlined.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.detalle_asignacion_rechazada),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
