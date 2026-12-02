package com.example.lince_track.ui.detalle

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Accessible
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.lince_track.R
import com.example.lince_track.data.NecesidadPasajero
import com.example.lince_track.data.NecesidadRepository
import com.example.lince_track.data.TipoNecesidad

/** Ícono de cada tipo de atención especial (también se usa en el Panel). */
fun TipoNecesidad.icono(): ImageVector = when (this) {
    TipoNecesidad.MOVILIDAD_REDUCIDA -> Icons.AutoMirrored.Outlined.Accessible
    TipoNecesidad.ALERGIA -> Icons.Outlined.WarningAmber
    TipoNecesidad.ALIMENTACION -> Icons.Outlined.Restaurant
    TipoNecesidad.IDIOMA -> Icons.Outlined.Translate
    TipoNecesidad.OTRO -> Icons.Outlined.Info
}

@Composable
fun TipoNecesidad.etiqueta(): String = stringResource(
    when (this) {
        TipoNecesidad.MOVILIDAD_REDUCIDA -> R.string.necesidad_tipo_movilidad
        TipoNecesidad.ALERGIA -> R.string.necesidad_tipo_alergia
        TipoNecesidad.ALIMENTACION -> R.string.necesidad_tipo_alimentacion
        TipoNecesidad.IDIOMA -> R.string.necesidad_tipo_idioma
        TipoNecesidad.OTRO -> R.string.necesidad_tipo_otro
    }
)

/**
 * Pasajeros que necesitan atención especial en la reserva del servicio. Coordinación siempre la ve, y agrega y borra;
 * el conductor y el guía la ven solo si hay algo que atender (o si no se pudo cargar, para no esconder un aviso).
 */
@Composable
fun NecesidadesCard(
    servicioId: String,
    esCoordinador: Boolean,
    onMensaje: (String) -> Unit,
    vm: NecesidadesViewModel = viewModel()
) {
    val context = LocalContext.current
    val estado by vm.estado.collectAsState()
    var formularioAbierto by rememberSaveable { mutableStateOf(false) }
    var porEliminar by remember { mutableStateOf<NecesidadPasajero?>(null) }

    LaunchedEffect(servicioId) { vm.cargar(servicioId) }
    LaunchedEffect(estado.mensaje) {
        estado.mensaje?.let {
            onMensaje(it.asString(context))
            vm.limpiarMensaje()
        }
    }
    // Cierra el formulario solo cuando se guarda una nueva (no al girar la pantalla con el formulario abierto).
    var guardadasVistas by rememberSaveable { mutableIntStateOf(estado.guardadas) }
    LaunchedEffect(estado.guardadas) {
        if (estado.guardadas > guardadasVistas) formularioAbierto = false
        guardadasVistas = estado.guardadas
    }

    val hayAlgo = estado.necesidades.isNotEmpty()
    if (!esCoordinador && !hayAlgo && estado.error == null) return

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (hayAlgo) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Accessible,
                    contentDescription = null,
                    tint = if (hayAlgo) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.necesidades_titulo),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colorTexto(hayAlgo),
                    modifier = Modifier.weight(1f)
                )
                if (esCoordinador) {
                    TextButton(onClick = { vm.limpiarErrorFormulario(); formularioAbierto = true }) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.necesidades_agregar), fontWeight = FontWeight.Bold)
                    }
                }
            }

            when {
                estado.cargando -> Text(
                    text = stringResource(R.string.necesidades_cargando),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                estado.error != null -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = estado.error?.asString().orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                    OutlinedButton(onClick = vm::reintentar, shape = RoundedCornerShape(50)) {
                        Text(stringResource(R.string.necesidades_reintentar), fontWeight = FontWeight.Bold)
                    }
                }
                !hayAlgo -> Text(
                    text = stringResource(R.string.necesidades_vacio),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                else -> estado.necesidades.forEach { necesidad ->
                    FilaNecesidad(
                        necesidad = necesidad,
                        onEliminar = if (esCoordinador) ({ porEliminar = necesidad }) else null
                    )
                }
            }

            if (esCoordinador) {
                Text(
                    text = stringResource(R.string.necesidades_privacidad),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (hayAlgo) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (formularioAbierto) {
        FormularioNecesidad(
            guardando = estado.guardando,
            error = estado.errorFormulario?.asString(),
            onGuardar = vm::registrar,
            onCerrar = { formularioAbierto = false; vm.limpiarErrorFormulario() }
        )
    }

    porEliminar?.let { necesidad ->
        AlertDialog(
            onDismissRequest = { porEliminar = null },
            title = { Text(stringResource(R.string.necesidad_eliminar_titulo)) },
            text = { Text(stringResource(R.string.necesidad_eliminar_texto, necesidad.pasajero, necesidad.tipo.etiqueta())) },
            confirmButton = {
                TextButton(onClick = { vm.eliminar(necesidad.id); porEliminar = null }) {
                    Text(stringResource(R.string.necesidad_eliminar), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { porEliminar = null }) { Text(stringResource(R.string.necesidad_cancelar)) }
            }
        )
    }
}

@Composable
private fun colorTexto(destacada: Boolean) =
    if (destacada) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurface

@Composable
private fun FilaNecesidad(necesidad: NecesidadPasajero, onEliminar: (() -> Unit)?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = necesidad.tipo.icono(),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSecondary,
            modifier = Modifier
                .size(36.dp)
                .background(MaterialTheme.colorScheme.secondary, CircleShape)
                .padding(7.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${necesidad.pasajero} · ${necesidad.tipo.etiqueta()}",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = necesidad.detalle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        if (onEliminar != null) {
            IconButton(onClick = onEliminar) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = stringResource(R.string.cd_eliminar_necesidad, necesidad.pasajero),
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

/** Solo Coordinación. Se queda abierto si falta un dato o el backend lo rechaza (muestra el motivo). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FormularioNecesidad(
    guardando: Boolean,
    error: String?,
    onGuardar: (String, TipoNecesidad?, String) -> Unit,
    onCerrar: () -> Unit
) {
    var pasajero by rememberSaveable { mutableStateOf("") }
    var tipo by rememberSaveable { mutableStateOf<TipoNecesidad?>(null) }
    var detalle by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!guardando) onCerrar() },
        title = { Text(stringResource(R.string.necesidad_form_titulo)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = pasajero,
                    onValueChange = { pasajero = it.take(NecesidadRepository.MAX_PASAJERO) },
                    label = { Text(stringResource(R.string.necesidad_form_pasajero)) },
                    placeholder = { Text(stringResource(R.string.necesidad_form_pasajero_ejemplo)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = stringResource(R.string.necesidad_form_tipo),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TipoNecesidad.entries.forEach { opcion ->
                        FilterChip(
                            selected = tipo == opcion,
                            onClick = { tipo = opcion },
                            label = { Text(opcion.etiqueta()) },
                            leadingIcon = { Icon(opcion.icono(), contentDescription = null, modifier = Modifier.size(18.dp)) }
                        )
                    }
                }
                OutlinedTextField(
                    value = detalle,
                    onValueChange = { detalle = it.take(NecesidadRepository.MAX_DETALLE) },
                    label = { Text(stringResource(R.string.necesidad_form_detalle)) },
                    placeholder = { Text(stringResource(R.string.necesidad_form_detalle_ejemplo)) },
                    supportingText = { Text("${detalle.length}/${NecesidadRepository.MAX_DETALLE}") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Text(text = error, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onGuardar(pasajero, tipo, detalle) }, enabled = !guardando) {
                Text(
                    stringResource(if (guardando) R.string.necesidad_form_guardando else R.string.necesidad_form_guardar),
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onCerrar, enabled = !guardando) { Text(stringResource(R.string.necesidad_cancelar)) }
        }
    )
}
