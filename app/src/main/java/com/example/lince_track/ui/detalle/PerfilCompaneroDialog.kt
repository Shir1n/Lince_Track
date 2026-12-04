package com.example.lince_track.ui.detalle

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.WorkHistory
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.lince_track.R
import com.example.lince_track.data.FotoPerfilRepository
import com.example.lince_track.data.PerfilApi
import com.example.lince_track.data.PerfilApiRepository
import com.example.lince_track.data.Rol
import com.example.lince_track.ui.components.nombreTipoVehiculo
import com.example.lince_track.ui.perfil.textoAntiguedad
import com.example.lince_track.util.abrirWhatsApp

/**
 * Perfil de la otra persona del tour (el guía para el conductor y el conductor para el guía), al tocar su nombre en el
 * detalle. Muestra su foto de la cuenta y, si publicó su id de la API al aceptar, lo que Southbound dice de ella:
 * calificación, antigüedad, servicios e idiomas (guía) o vehículo (conductor). Nunca muestra datos personales que no
 * haya compartido al aceptar.
 *
 * @param rol rol de la otra persona
 */
@Composable
fun PerfilCompaneroDialog(
    nombre: String,
    rol: Rol,
    uid: String,
    idApi: Long?,
    telefono: String,
    onCerrar: () -> Unit
) {
    val context = LocalContext.current
    var foto by remember(uid) { mutableStateOf<String?>(null) }
    var perfil by remember(rol, idApi) { mutableStateOf<PerfilApi?>(null) }
    var cargando by remember(rol, idApi) { mutableStateOf(idApi != null) }

    LaunchedEffect(uid) { foto = FotoPerfilRepository.url(uid) }
    LaunchedEffect(rol, idApi) {
        if (idApi != null) {
            perfil = PerfilApiRepository.compartido.persona(rol, idApi)
            cargando = false
        }
    }

    AlertDialog(
        onDismissRequest = onCerrar,
        confirmButton = {
            TextButton(onClick = onCerrar) { Text(stringResource(R.string.soporte_cerrar)) }
        },
        title = null,
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Avatar(foto)
                Spacer(Modifier.height(12.dp))
                Text(
                    text = nombre,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(if (rol == Rol.GUIA) R.string.rol_guia else R.string.rol_conductor),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(16.dp))

                val datos = perfil
                when {
                    cargando -> CircularProgressIndicator(modifier = Modifier.size(28.dp))
                    datos != null -> DatosSouthbound(datos, rol)
                    else -> Text(
                        text = stringResource(R.string.companero_sin_datos),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }

                if (telefono.isNotBlank()) {
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = {
                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$telefono")))
                        }) {
                            Icon(Icons.Outlined.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.companero_llamar))
                        }
                        FilledTonalButton(onClick = { abrirWhatsApp(context, telefono) }) {
                            Icon(Icons.Outlined.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.companero_whatsapp))
                        }
                    }
                }
            }
        }
    )
}

@Composable
private fun Avatar(url: String?) {
    Box(
        modifier = Modifier
            .size(88.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        if (url != null) {
            AsyncImage(
                model = url,
                contentDescription = stringResource(R.string.companero_foto),
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(88.dp)
            )
        } else {
            Icon(
                imageVector = Icons.Outlined.Person,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(48.dp)
            )
        }
    }
}

@Composable
private fun DatosSouthbound(perfil: PerfilApi, rol: Rol) {
    val locale = LocalConfiguration.current.locales[0]
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        perfil.evaluacion?.let {
            Dato(Icons.Outlined.Star, stringResource(R.string.perfil_calificacion), String.format(locale, "%.1f", it))
        }
        perfil.fechaIngreso?.let {
            Dato(Icons.Outlined.Event, stringResource(R.string.perfil_antiguedad), textoAntiguedad(it))
        }
        perfil.totalServicios?.let {
            Dato(Icons.Outlined.WorkHistory, stringResource(R.string.perfil_servicios_southbound), it.toString())
        }
        if (rol == Rol.GUIA) {
            perfil.idiomas.sorted().joinToString(", ").takeIf { it.isNotEmpty() }?.let {
                Dato(Icons.Outlined.Translate, stringResource(R.string.perfil_idiomas), it)
            }
        } else {
            perfil.vehiculoPrincipal?.let { vehiculo ->
                val asientos = vehiculo.capacidad.takeIf { it > 0 }?.let { stringResource(R.string.vehiculo_asientos, it) }
                val texto = listOf(nombreTipoVehiculo(vehiculo.tipo), vehiculo.patente.trim(), asientos.orEmpty())
                    .filter { it.isNotBlank() }.joinToString(" · ")
                Dato(Icons.Outlined.DirectionsCar, stringResource(R.string.companero_vehiculo), texto)
            }
        }
    }
}

@Composable
private fun Dato(icono: ImageVector, etiqueta: String, valor: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icono, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text = etiqueta,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = valor,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End
        )
    }
}
