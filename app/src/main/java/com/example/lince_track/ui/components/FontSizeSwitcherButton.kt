package com.example.lince_track.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lince_track.R
import com.example.lince_track.ui.theme.SinEscalaDeLaApp
import com.example.lince_track.ui.theme.TamanoLetra
import com.example.lince_track.ui.theme.setTamanoLetra
import com.example.lince_track.ui.theme.tamanoLetraFlow
import com.example.lince_track.util.LinceLogger
import kotlinx.coroutines.launch

/**
 * Botón redondo, junto al de idioma, para elegir el tamaño de letra antes de iniciar sesión (el mismo ajuste que está
 * en Ajustes). No crece con la letra elegida, para que siempre quepa al lado del globo.
 */
@Composable
fun FontSizeSwitcherButton(
    modifier: Modifier = Modifier
) = SinEscalaDeLaApp {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val actual by context.tamanoLetraFlow.collectAsState(initial = TamanoLetra.NORMAL)
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            shadowElevation = 2.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            IconButton(
                onClick = { expanded = true },
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.FormatSize,
                    contentDescription = stringResource(R.string.cd_cambiar_letra),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            TamanoLetra.entries.forEach { tamano ->
                DropdownMenuItem(
                    leadingIcon = {
                        Box(modifier = Modifier.width(24.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = "A",
                                fontWeight = FontWeight.Bold,
                                fontSize = when (tamano) {
                                    TamanoLetra.NORMAL -> 14.sp
                                    TamanoLetra.GRANDE -> 18.sp
                                    TamanoLetra.MUY_GRANDE -> 22.sp
                                }
                            )
                        }
                    },
                    text = { Text(text = stringResource(tamano.etiqueta())) },
                    trailingIcon = if (actual == tamano) {
                        {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    } else null,
                    onClick = {
                        expanded = false
                        if (tamano != actual) {
                            LinceLogger.i("LETRA", "Cambio de tamaño de letra a ${tamano.name}")
                            scope.launch { context.setTamanoLetra(tamano) }
                        }
                    }
                )
            }
        }
    }
}

private fun TamanoLetra.etiqueta(): Int = when (this) {
    TamanoLetra.NORMAL -> R.string.letra_normal
    TamanoLetra.GRANDE -> R.string.letra_grande
    TamanoLetra.MUY_GRANDE -> R.string.letra_muy_grande
}
