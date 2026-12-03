package com.example.lince_track.ui.ajustes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.example.lince_track.R
import com.example.lince_track.data.version.ControlVersionRepository
import com.example.lince_track.data.version.InfoVersion
import com.example.lince_track.ui.components.AvisoPrivacidadDialog
import com.example.lince_track.ui.components.SeccionMisDatos
import com.example.lince_track.ui.components.LanguageSwitcherButton
import com.example.lince_track.ui.components.VersionActualizadaDialog
import com.example.lince_track.ui.components.VersionDesactualizadaDialog
import com.example.lince_track.ui.components.label
import com.example.lince_track.ui.theme.AppLanguage
import com.example.lince_track.ui.theme.ThemeMode
import com.example.lince_track.ui.theme.idiomaActual
import com.example.lince_track.ui.theme.SinEscalaDeLaApp
import com.example.lince_track.ui.theme.TamanoLetra
import com.example.lince_track.ui.theme.setTamanoLetra
import com.example.lince_track.ui.theme.setThemeMode
import com.example.lince_track.ui.theme.tamanoLetraFlow
import com.example.lince_track.ui.theme.themeModeFlow
import com.example.lince_track.util.LinceLogConsoleDialog
import com.example.lince_track.util.LinceLogger
import kotlinx.coroutines.launch
import com.example.lince_track.ui.theme.BarraSuperior
import com.example.lince_track.ui.tutorial.TutorialPasos
import com.example.lince_track.ui.tutorial.TutorialHelpButton
import com.example.lince_track.ui.tutorial.TutorialPantalla
import com.example.lince_track.ui.tutorial.TutorialTarget

@Composable
fun AjustesScreen(
    onBack: () -> Unit = {},
    onVerTutorial: () -> Unit = {},
    onReiniciarTutoriales: () -> Unit = {}
) {
    val context = LocalContext.current
    val themeMode by context.themeModeFlow.collectAsState(initial = ThemeMode.SYSTEM)
    val tamanoLetra by context.tamanoLetraFlow.collectAsState(initial = TamanoLetra.NORMAL)
    val appLanguage = remember { idiomaActual() }
    val avisosVersionActivos by ControlVersionRepository.avisosActivosFlow(context)
        .collectAsState(initial = true)
    val logs by LinceLogger.logs.collectAsState()
    var showLogConsole by remember { mutableStateOf(false) }
    var mostrarNovedadesLocales by remember { mutableStateOf(false) }
    var versionRemotaPendiente by remember { mutableStateOf<InfoVersion?>(null) }
    var verificandoVersion by remember { mutableStateOf(false) }
    var mostrarPrivacidad by remember { mutableStateOf(false) }
    var tutorialReiniciado by remember { mutableStateOf(false) }
    val versionLocal = ControlVersionRepository.versionLocal
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        TutorialTarget(TutorialPasos.AJUSTES_TOP_BAR) {
            AjustesTopBar(onBack)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.ajustes_apariencia),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Primero el tamaño de letra (lo que más necesita un conductor mayor) y después el tema.
            TutorialTarget(TutorialPasos.AJUSTES_APARIENCIA) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.letra_titulo),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        SelectorTamanoLetra(
                            actual = tamanoLetra,
                            onElegir = { tamano ->
                                LinceLogger.i("AJUSTES", "Cambio de tamaño de letra a ${tamano.name}")
                                scope.launch { context.setTamanoLetra(tamano) }
                            }
                        )
                        // Toda la app cambia al instante: el ejemplo muestra cómo se leerá un servicio del día.
                        EjemploServicio()
                    }
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(modifier = Modifier.padding(vertical = 8.dp)) {
                    Text(
                        text = stringResource(R.string.tema_titulo),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)
                    )
                    ThemeMode.entries.forEach { mode ->
                        ThemeModeOption(
                            mode = mode,
                            selected = themeMode == mode,
                            onClick = {
                                LinceLogger.i("AJUSTES", "Cambio de tema visual a ${mode.name}")
                                scope.launch { context.setThemeMode(mode) }
                            }
                        )
                    }
                }
            }

            Text(
                text = stringResource(R.string.idioma_titulo),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            TutorialTarget(TutorialPasos.AJUSTES_IDIOMA) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.cd_cambiar_idioma),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.idioma_actual, appLanguage.label()),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        LanguageSwitcherButton()
                    }
                }
            }

            Text(
                text = stringResource(R.string.tutorial_ayuda_titulo),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            TutorialTarget(TutorialPasos.AJUSTES_AYUDA) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.tutorial_ayuda_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onVerTutorial,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary
                            )
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.tutorial_ver),
                                fontWeight = FontWeight.Bold
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                onReiniciarTutoriales()
                                tutorialReiniciado = true
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.tutorial_reiniciar),
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (tutorialReiniciado) {
                            Text(
                                text = stringResource(R.string.tutorial_reiniciado),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }

            Text(
                text = stringResource(R.string.ajustes_privacidad),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            TutorialTarget(TutorialPasos.AJUSTES_PRIVACIDAD) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.privacidad_titulo),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.privacidad_ajustes_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = { mostrarPrivacidad = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(text = stringResource(R.string.privacidad_ver_aviso), fontWeight = FontWeight.Bold)
                        }
                        // Descargar los datos y pedir su eliminación (solo conductores y guías).
                        SeccionMisDatos()
                    }
                }
            }

            Text(
                text = stringResource(R.string.ajustes_diagnostico),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.ajustes_version_titulo),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val versionInstalada = stringResource(
                        R.string.ajustes_version_instalada,
                        versionLocal.versionName,
                        versionLocal.versionCode
                    )
                    val versionAutor = if (versionLocal.autorUltimoCambio.isNotBlank()) {
                        stringResource(R.string.ajustes_version_autor, versionLocal.autorUltimoCambio)
                    } else ""
                    Text(
                        text = versionInstalada + versionAutor,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.ajustes_avisos_version),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.ajustes_avisos_version_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = avisosVersionActivos,
                            onCheckedChange = { activo ->
                                scope.launch {
                                    ControlVersionRepository.setAvisosActivos(context, activo)
                                }
                            }
                        )
                    }
                    Button(
                        onClick = {
                            if (!verificandoVersion) {
                                verificandoVersion = true
                                scope.launch {
                                    val remota = ControlVersionRepository.consultarVersionRemota()
                                    verificandoVersion = false
                                    if (remota != null && remota.versionCode > versionLocal.versionCode) {
                                        versionRemotaPendiente = remota
                                    } else {
                                        mostrarNovedadesLocales = true
                                    }
                                }
                            }
                        },
                        enabled = !verificandoVersion,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = stringResource(
                                if (verificandoVersion) R.string.ajustes_verificando
                                else R.string.ajustes_verificar_actualizacion
                            ),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.ajustes_consola_logs),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.ajustes_consola_logs_desc, logs.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = { showLogConsole = true },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.ajustes_abrir_consola),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }

    if (mostrarPrivacidad) {
        AvisoPrivacidadDialog(primeraVez = false, onCerrar = { mostrarPrivacidad = false })
    }

    if (showLogConsole) {
        LinceLogConsoleDialog(onDismiss = { showLogConsole = false })
    }

    if (mostrarNovedadesLocales) {
        VersionActualizadaDialog(
            version = versionLocal,
            onDismiss = {
                mostrarNovedadesLocales = false
                scope.launch {
                    ControlVersionRepository.marcarVersionVista(context, versionLocal.versionCode)
                }
            }
        )
    }

    versionRemotaPendiente?.let { remota ->
        VersionDesactualizadaDialog(
            local = versionLocal,
            remota = remota,
            onDismiss = { versionRemotaPendiente = null }
        )
    }
}

@Composable
private fun AjustesTopBar(onBack: () -> Unit) {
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
            text = stringResource(R.string.ajustes_titulo),
            color = BarraSuperior.contenido,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.weight(1f))
        TutorialHelpButton(TutorialPantalla.AJUSTES)
    }
}

@Composable
private fun ThemeModeOption(mode: ThemeMode, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = mode.title(),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/** Tres botones unidos con una "A" que crece: se entiende sin leer y son fáciles de tocar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectorTamanoLetra(actual: TamanoLetra, onElegir: (TamanoLetra) -> Unit) = SinEscalaDeLaApp {
    // Siempre del mismo tamaño: si creciera con la letra elegida, "Muy grande" no cabría en su botón.
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        TamanoLetra.entries.forEachIndexed { indice, tamano ->
            SegmentedButton(
                selected = actual == tamano,
                onClick = { onElegir(tamano) },
                shape = SegmentedButtonDefaults.itemShape(index = indice, count = TamanoLetra.entries.size),
                // Sin el ticket de seleccionado: el color ya lo indica y deja espacio para el texto.
                icon = {},
                modifier = Modifier.heightIn(min = 64.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "A",
                        fontSize = when (tamano) {
                            TamanoLetra.NORMAL -> 14.sp
                            TamanoLetra.GRANDE -> 18.sp
                            TamanoLetra.MUY_GRANDE -> 22.sp
                        },
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(
                            when (tamano) {
                                TamanoLetra.NORMAL -> R.string.letra_normal
                                TamanoLetra.GRANDE -> R.string.letra_grande
                                TamanoLetra.MUY_GRANDE -> R.string.letra_muy_grande
                            }
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

/** Una tarjeta de servicio como las de "Hoy", para ver cómo se lee con el tamaño elegido. */
@Composable
private fun EjemploServicio() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background, RoundedCornerShape(12.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            // Para que nadie lo confunda con un servicio real.
            Text(
                text = stringResource(R.string.letra_ejemplo_etiqueta),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier
                    .padding(bottom = 6.dp)
                    .background(MaterialTheme.colorScheme.tertiaryContainer, RoundedCornerShape(50))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            )
            Text(
                text = stringResource(R.string.letra_ejemplo_servicio),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.letra_ejemplo_detalle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        // Solo de muestra: no hace nada.
        Text(
            text = stringResource(R.string.letra_ejemplo_boton),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(50))
                .padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun ThemeMode.title(): String = when (this) {
    ThemeMode.LIGHT -> stringResource(R.string.tema_claro)
    ThemeMode.DARK -> stringResource(R.string.tema_oscuro)
    ThemeMode.SYSTEM -> stringResource(R.string.tema_sistema)
}

