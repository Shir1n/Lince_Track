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
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.outlined.MedicalServices
import com.example.lince_track.R
import com.example.lince_track.data.NecesidadPasajero
import com.example.lince_track.data.NecesidadRepository
import com.example.lince_track.data.TipoNecesidad

/** Ícono de cada tipo de atención especial (también se usa en el Panel). */
fun TipoNecesidad.icono(): ImageVector = when (this) {
    TipoNecesidad.MOVILIDAD_REDUCIDA -> Icons.AutoMirrored.Outlined.Accessible
    TipoNecesidad.SALUD -> Icons.Outlined.MedicalServices
    TipoNecesidad.ALERGIA -> Icons.Outlined.WarningAmber
    TipoNecesidad.ALIMENTACION -> Icons.Outlined.Restaurant
    TipoNecesidad.IDIOMA -> Icons.Outlined.Translate
    TipoNecesidad.OTRO -> Icons.Outlined.Info
}

@Composable
fun TipoNecesidad.etiqueta(): String = stringResource(
    when (this) {
        TipoNecesidad.MOVILIDAD_REDUCIDA -> R.string.necesidad_tipo_movilidad
        TipoNecesidad.SALUD -> R.string.necesidad_tipo_salud
        TipoNecesidad.ALERGIA -> R.string.necesidad_tipo_alergia
        TipoNecesidad.ALIMENTACION -> R.string.necesidad_tipo_alimentacion
        TipoNecesidad.IDIOMA -> R.string.necesidad_tipo_idioma
        TipoNecesidad.OTRO -> R.string.necesidad_tipo_otro
    }
)

@Composable
internal fun FilaNecesidad(
    necesidad: NecesidadPasajero,
    onEliminar: (() -> Unit)?,
    mostrarPasajero: Boolean = true
) {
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
                text = if (mostrarPasajero) "${necesidad.pasajero} · ${necesidad.tipo.etiqueta()}" else necesidad.tipo.etiqueta(),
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

/**
 * Solo Coordinación: atención especial de [pasajero]. Se queda abierto si falta un dato o el backend lo rechaza
 * (muestra el motivo).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FormularioNecesidad(
    pasajero: String,
    guardando: Boolean,
    error: String?,
    onGuardar: (TipoNecesidad?, String) -> Unit,
    onCerrar: () -> Unit
) {
    var tipo by rememberSaveable { mutableStateOf<TipoNecesidad?>(null) }
    var detalle by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!guardando) onCerrar() },
        title = { Text(stringResource(R.string.necesidad_form_titulo_de, pasajero)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
            TextButton(onClick = { onGuardar(tipo, detalle) }, enabled = !guardando) {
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
