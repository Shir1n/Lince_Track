package com.example.lince_track.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AirportShuttle
import androidx.compose.material.icons.outlined.PersonOff
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.lince_track.R
import com.example.lince_track.data.AuthRepository
import com.example.lince_track.data.AvisoAptitud
import com.example.lince_track.data.PerfilApiRepository
import com.example.lince_track.data.ReglasAptitud
import com.example.lince_track.data.Servicio

/**
 * Avisos de la API para quien mira el servicio: un idioma que no habla o un grupo que no cabe en su vehículo. No
 * bloquean: igual lo puede tomar (ver ReglasAptitud). Sin avisos no ocupa espacio.
 */
@Composable
fun AvisosAptitud(servicio: Servicio, modifier: Modifier = Modifier, espacioArriba: Dp = 6.dp) {
    val usuario by AuthRepository.perfilActual.collectAsState()
    val repositorio = PerfilApiRepository.compartido
    LaunchedEffect(usuario) { repositorio.cargar(usuario) }
    val perfil by repositorio.perfil.collectAsState()
    val avisos = remember(servicio, usuario?.rol, perfil) { ReglasAptitud.avisos(servicio, usuario?.rol, perfil) }
    if (avisos.isEmpty()) return

    Column(modifier = modifier.testTag("avisos_aptitud")) {
        Spacer(modifier = Modifier.height(espacioArriba))
        avisos.forEach { aviso ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = when (aviso) {
                        is AvisoAptitud.IdiomaFaltante -> Icons.Outlined.Translate
                        is AvisoAptitud.VehiculoChico -> Icons.Outlined.AirportShuttle
                        AvisoAptitud.Inactiva -> Icons.Outlined.PersonOff
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = when (aviso) {
                        is AvisoAptitud.IdiomaFaltante -> stringResource(R.string.aptitud_idioma, aviso.idioma)
                        is AvisoAptitud.VehiculoChico ->
                            stringResource(R.string.aptitud_vehiculo, aviso.pasajeros, aviso.capacidad)
                        AvisoAptitud.Inactiva -> stringResource(R.string.admin_candidato_inactivo)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        }
    }
}
