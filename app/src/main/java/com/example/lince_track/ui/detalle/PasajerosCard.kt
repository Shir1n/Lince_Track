package com.example.lince_track.ui.detalle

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.automirrored.outlined.Accessible
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.lince_track.R
import com.example.lince_track.data.ListaPasajeros
import com.example.lince_track.data.NecesidadPasajero
import com.example.lince_track.data.PasajeroReserva
import com.example.lince_track.data.ReglasPasajeros
import com.example.lince_track.data.Servicio
import com.example.lince_track.data.TipoPasajero

/** Qué diálogo de Coordinación está abierto. */
private sealed interface Dialogo {
    /** Agregar ([pasajero] null) o editar un pasajero. */
    data class Pasajero(val pasajero: PasajeroReserva?) : Dialogo
    data class Necesidad(val pasajero: PasajeroReserva) : Dialogo
    data class BorrarPasajero(val pasajero: PasajeroReserva) : Dialogo
    data class BorrarNecesidad(val necesidad: NecesidadPasajero) : Dialogo
}

@Composable
fun TipoPasajero.etiqueta(): String = stringResource(
    if (this == TipoPasajero.NINO) R.string.pasajero_tipo_nino else R.string.pasajero_tipo_adulto
)

/**
 * Pasajeros de la reserva, uno por uno, con su atención especial y si subió. Coordinación los carga mientras la API
 * de Southbound no entregue la lista; el conductor y el guía marcan la asistencia el día del servicio.
 */
@Composable
fun PasajerosCard(
    servicio: Servicio,
    esCoordinador: Boolean,
    onMensaje: (String) -> Unit,
    vm: PasajerosViewModel = viewModel()
) {
    val context = LocalContext.current
    val estado by vm.estado.collectAsState()
    var dialogo by remember { mutableStateOf<Dialogo?>(null) }

    LaunchedEffect(servicio.id) { vm.cargar(servicio) }
    LaunchedEffect(estado.mensaje) {
        estado.mensaje?.let {
            onMensaje(it.asString(context))
            vm.limpiarMensaje()
        }
    }
    // Cierra el formulario solo cuando se guarda (no al girar la pantalla con el formulario abierto).
    var guardadasVistas by rememberSaveable { mutableIntStateOf(estado.guardadas) }
    LaunchedEffect(estado.guardadas) {
        if (estado.guardadas > guardadasVistas) dialogo = null
        guardadasVistas = estado.guardadas
    }

    val lista = estado.lista
    val editable = esCoordinador && lista != null && !lista.ejemplo
    val conAtencion = lista?.let { l -> l.sinPasajero.isNotEmpty() || l.pasajeros.any { it.necesidades.isNotEmpty() } } == true

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pasajeros"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Groups,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.pasajeros_titulo),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                if (lista != null && !lista.ejemplo && lista.esperados > 0) {
                    Text(
                        text = stringResource(R.string.pasajeros_contador, lista.pasajeros.size, lista.esperados),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (editable && lista != null && TipoPasajero.entries.any { ReglasPasajeros.hayCupo(lista, it) }) {
                    TextButton(onClick = { vm.limpiarErrorFormulario(); dialogo = Dialogo.Pasajero(null) }) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.pasajeros_agregar), fontWeight = FontWeight.Bold)
                    }
                }
            }

            when {
                estado.cargando && lista == null -> TextoSuave(stringResource(R.string.pasajeros_cargando))
                lista == null -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = estado.error?.asString().orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                    OutlinedButton(onClick = vm::reintentar, shape = RoundedCornerShape(50)) {
                        Text(stringResource(R.string.necesidades_reintentar), fontWeight = FontWeight.Bold)
                    }
                }
                else -> ContenidoLista(
                    lista = lista,
                    editable = editable,
                    marcando = estado.marcando,
                    onMarcar = vm::marcarAsistencia,
                    onDialogo = { vm.limpiarErrorFormulario(); dialogo = it }
                )
            }

            if (editable || conAtencion) {
                TextoSuave(stringResource(R.string.pasajeros_privacidad), pequeno = true)
            }
        }
    }

    val errorFormulario = estado.errorFormulario?.asString()
    when (val d = dialogo) {
        is Dialogo.Pasajero -> if (lista != null) FormularioPasajero(
            lista = lista,
            pasajero = d.pasajero,
            guardando = estado.guardando,
            error = errorFormulario,
            onGuardar = { nombre, tipo, nota -> vm.guardarPasajero(d.pasajero?.id, nombre, tipo, nota) },
            onCerrar = { dialogo = null; vm.limpiarErrorFormulario() }
        )
        is Dialogo.Necesidad -> FormularioNecesidad(
            pasajero = d.pasajero.nombre,
            guardando = estado.guardando,
            error = errorFormulario,
            onGuardar = { tipo, detalle -> vm.registrarNecesidad(d.pasajero, tipo, detalle) },
            onCerrar = { dialogo = null; vm.limpiarErrorFormulario() }
        )
        is Dialogo.BorrarPasajero -> Confirmar(
            titulo = stringResource(R.string.pasajero_eliminar_titulo, d.pasajero.nombre),
            texto = stringResource(R.string.pasajero_eliminar_texto),
            onConfirmar = { vm.eliminarPasajero(d.pasajero.id); dialogo = null },
            onCerrar = { dialogo = null }
        )
        is Dialogo.BorrarNecesidad -> Confirmar(
            titulo = stringResource(R.string.necesidad_eliminar_titulo),
            texto = stringResource(R.string.necesidad_eliminar_texto, d.necesidad.pasajero, d.necesidad.tipo.etiqueta()),
            onConfirmar = { vm.eliminarNecesidad(d.necesidad.id); dialogo = null },
            onCerrar = { dialogo = null }
        )
        null -> Unit
    }
}

@Composable
private fun ContenidoLista(
    lista: ListaPasajeros,
    editable: Boolean,
    marcando: Set<Long>,
    onMarcar: (Long, Boolean) -> Unit,
    onDialogo: (Dialogo) -> Unit
) {
    if (lista.puedeMarcar && lista.pasajeros.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(R.string.pasajeros_subieron, lista.subieron, lista.pasajeros.size),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            LinearProgressIndicator(
                progress = { lista.subieron.toFloat() / lista.pasajeros.size },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (lista.pasajeros.isEmpty()) {
        TextoSuave(
            stringResource(if (editable) R.string.pasajeros_vacio_coordinacion else R.string.pasajeros_vacio)
        )
        lista.principal?.let { TextoSuave(stringResource(R.string.pasajeros_principal, it)) }
    }

    lista.pasajeros.forEach { pasajero ->
        FilaPasajero(
            pasajero = pasajero,
            puedeMarcar = lista.puedeMarcar && !lista.ejemplo,
            marcando = pasajero.id in marcando,
            editable = editable,
            onMarcar = { onMarcar(pasajero.id, it) },
            onDialogo = onDialogo
        )
    }

    if (lista.ocultas > 0) {
        TextoSuave(pluralStringResource(R.plurals.pasajeros_ocultas, lista.ocultas, lista.ocultas))
    }

    if (editable) {
        val (adultos, ninos) = ReglasPasajeros.faltan(lista)
        val partes = buildList {
            if (adultos > 0) add(pluralStringResource(R.plurals.pasajeros_adultos, adultos, adultos))
            if (ninos > 0) add(pluralStringResource(R.plurals.pasajeros_ninos, ninos, ninos))
        }
        if (partes.isNotEmpty()) {
            TextoSuave(stringResource(R.string.pasajeros_faltan, partes.joinToString(stringResource(R.string.pasajeros_y))))
        }
    }

    if (lista.sinPasajero.isNotEmpty()) {
        Text(
            text = stringResource(R.string.pasajeros_sin_asignar),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        lista.sinPasajero.forEach { necesidad ->
            FilaNecesidad(
                necesidad = necesidad,
                onEliminar = if (editable) ({ onDialogo(Dialogo.BorrarNecesidad(necesidad)) }) else null
            )
        }
    }

    if (lista.deLaApi) TextoSuave(stringResource(R.string.pasajeros_de_la_api), pequeno = true)
}

@Composable
private fun FilaPasajero(
    pasajero: PasajeroReserva,
    puedeMarcar: Boolean,
    marcando: Boolean,
    editable: Boolean,
    onMarcar: (Boolean) -> Unit,
    onDialogo: (Dialogo) -> Unit
) {
    val destacada = pasajero.necesidades.isNotEmpty()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (destacada) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                RoundedCornerShape(12.dp)
            )
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (puedeMarcar) {
                val descripcion = stringResource(R.string.cd_pasajero_subio, pasajero.nombre)
                Checkbox(
                    checked = pasajero.subio,
                    onCheckedChange = onMarcar,
                    enabled = !marcando,
                    modifier = Modifier
                        .testTag("subio-${pasajero.id}")
                        .semantics { contentDescription = descripcion }
                )
            } else {
                Icon(
                    // El de su necesidad más importante (el orden de TipoNecesidad), no siempre la silla de ruedas.
                    imageVector = pasajero.necesidades.minByOrNull { it.tipo.ordinal }?.tipo?.icono() ?: Icons.Outlined.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(10.dp)
                        .size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = pasajero.nombre,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val detalle = listOfNotNull(
                    pasajero.tipo.etiqueta().takeIf { pasajero.tipo == TipoPasajero.NINO },
                    pasajero.nota
                ).joinToString(" · ")
                if (detalle.isNotEmpty()) {
                    Text(
                        text = detalle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (editable) MenuPasajero(pasajero, onDialogo)
        }
        if (pasajero.necesidades.isNotEmpty()) {
            Column(
                modifier = Modifier.padding(start = 8.dp, end = 4.dp, bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                pasajero.necesidades.forEach { necesidad ->
                    FilaNecesidad(
                        necesidad = necesidad,
                        onEliminar = if (editable) ({ onDialogo(Dialogo.BorrarNecesidad(necesidad)) }) else null,
                        mostrarPasajero = false
                    )
                }
            }
        }
    }
}

@Composable
private fun MenuPasajero(pasajero: PasajeroReserva, onDialogo: (Dialogo) -> Unit) {
    var abierto by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { abierto = true }) {
            Icon(
                imageVector = Icons.Outlined.MoreVert,
                contentDescription = stringResource(R.string.cd_pasajero_opciones, pasajero.nombre)
            )
        }
        DropdownMenu(expanded = abierto, onDismissRequest = { abierto = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.pasajero_agregar_necesidad)) },
                leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Accessible, contentDescription = null) },
                onClick = { abierto = false; onDialogo(Dialogo.Necesidad(pasajero)) }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.pasajero_editar)) },
                leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                onClick = { abierto = false; onDialogo(Dialogo.Pasajero(pasajero)) }
            )
            if (!pasajero.deLaApi) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.pasajero_eliminar), color = MaterialTheme.colorScheme.error) },
                    leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                    onClick = { abierto = false; onDialogo(Dialogo.BorrarPasajero(pasajero)) }
                )
            }
        }
    }
}

/**
 * Solo Coordinación: agrega o edita un pasajero. Propone el pasajero principal de la reserva y solo deja elegir los
 * tipos con cupo. Si vino de la API, solo cambia la nota.
 */
@Composable
private fun FormularioPasajero(
    lista: ListaPasajeros,
    pasajero: PasajeroReserva?,
    guardando: Boolean,
    error: String?,
    onGuardar: (String, TipoPasajero, String) -> Unit,
    onCerrar: () -> Unit
) {
    var nombre by rememberSaveable { mutableStateOf(pasajero?.nombre ?: ReglasPasajeros.nombreSugerido(lista)) }
    var tipo by rememberSaveable { mutableStateOf(pasajero?.tipo ?: ReglasPasajeros.tipoSugerido(lista)) }
    var nota by rememberSaveable { mutableStateOf(pasajero?.nota.orEmpty()) }
    val soloNota = pasajero?.deLaApi == true

    AlertDialog(
        onDismissRequest = { if (!guardando) onCerrar() },
        title = {
            Text(stringResource(if (pasajero == null) R.string.pasajero_form_nuevo else R.string.pasajero_form_editar))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = nombre,
                    onValueChange = { nombre = it.take(ReglasPasajeros.MAX_NOMBRE) },
                    label = { Text(stringResource(R.string.pasajero_form_nombre)) },
                    singleLine = true,
                    enabled = !soloNota,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pasajero-nombre")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TipoPasajero.entries.forEach { opcion ->
                        val permitido = opcion == pasajero?.tipo ||
                            ReglasPasajeros.hayCupo(lista, opcion, sinContar = pasajero?.id)
                        FilterChip(
                            selected = tipo == opcion,
                            onClick = { tipo = opcion },
                            enabled = !soloNota && permitido,
                            label = { Text(opcion.etiqueta()) }
                        )
                    }
                }
                OutlinedTextField(
                    value = nota,
                    onValueChange = { nota = it.take(ReglasPasajeros.MAX_NOTA) },
                    label = { Text(stringResource(R.string.pasajero_form_nota)) },
                    placeholder = { Text(stringResource(R.string.pasajero_form_nota_ejemplo)) },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(0.dp))
                if (error != null) {
                    Text(text = error, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onGuardar(nombre, tipo, nota) },
                enabled = !guardando,
                modifier = Modifier.testTag("pasajero-guardar")
            ) {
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

@Composable
private fun Confirmar(titulo: String, texto: String, onConfirmar: () -> Unit, onCerrar: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text(titulo) },
        text = { Text(texto) },
        confirmButton = {
            TextButton(onClick = onConfirmar) {
                Text(stringResource(R.string.necesidad_eliminar), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onCerrar) { Text(stringResource(R.string.necesidad_cancelar)) } }
    )
}

@Composable
private fun TextoSuave(texto: String, pequeno: Boolean = false) {
    Text(
        text = texto,
        style = if (pequeno) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
