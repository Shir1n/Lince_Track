package com.example.lince_track.ui.tutorial

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.lince_track.R
import com.example.lince_track.data.AuthRepository
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Dibuja el recorrido encima de la app. El hueco se calcula con la posición real del elemento
 * registrado por [TutorialTarget]; si el elemento aún no está en pantalla, la tarjeta se centra.
 */
@Composable
fun TutorialOverlay(onCompletado: (TutorialPantalla?) -> Unit) {
    if (!TutorialController.visible) return
    val paso = TutorialController.pasoActual ?: return
    val total = TutorialController.pasos.size
    val numero = TutorialController.indice + 1
    val esUltimo = TutorialController.indice == TutorialController.pasos.lastIndex

    fun terminar() {
        val pantalla = TutorialController.pantalla
        TutorialController.terminar()
        onCompletado(pantalla)
    }

    BackHandler {
        if (TutorialController.indice > 0) TutorialController.anterior() else terminar()
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val densidad = LocalDensity.current
        val anchoPantalla = constraints.maxWidth.toFloat()
        val altoPantalla = constraints.maxHeight.toFloat()
        val margen = with(densidad) { 16.dp.toPx() }
        val radio = with(densidad) { 14.dp.toPx() }
        val relleno = with(densidad) { 6.dp.toPx() }
        val colorBorde = MaterialTheme.colorScheme.secondary

        val objetivo = TutorialTargets.posicion(paso.id)
            ?.let { rect ->
                Rect(
                    left = rect.left - relleno,
                    top = rect.top - relleno,
                    right = rect.right + relleno,
                    bottom = rect.bottom + relleno
                )
            }
            ?.let { rect ->
                val izquierda = max(0f, rect.left)
                val arriba = max(0f, rect.top)
                val derecha = min(anchoPantalla, rect.right)
                val abajo = min(altoPantalla, rect.bottom)
                if (derecha > izquierda && abajo > arriba) {
                    Rect(izquierda, arriba, derecha, abajo)
                } else {
                    null
                }
            }

        var tamanoTarjeta by remember { mutableStateOf(IntSize.Zero) }
        val anchoTarjeta = min(anchoPantalla - margen * 2f, with(densidad) { 420.dp.toPx() })
        val anchoTarjetaDp = with(densidad) { anchoTarjeta.toDp() }
        val altoMaximoDp = with(densidad) { (altoPantalla - margen * 2f).toDp() }

        val centroX = objetivo?.center?.x ?: (anchoPantalla / 2f)
        val x = (centroX - tamanoTarjeta.width / 2f)
            .coerceIn(margen, max(margen, anchoPantalla - tamanoTarjeta.width - margen))
        val y = if (objetivo == null) {
            (altoPantalla - tamanoTarjeta.height) / 2f
        } else if (objetivo.bottom + margen + tamanoTarjeta.height <= altoPantalla) {
            objetivo.bottom + margen
        } else {
            (objetivo.top - margen - tamanoTarjeta.height).coerceAtLeast(margen)
        }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { /* El tutorial se cierra con sus botones. */ }
        ) {
            val camino = Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(Rect(0f, 0f, size.width, size.height))
                objetivo?.let { rect ->
                    addRoundRect(
                        RoundRect(
                            left = rect.left,
                            top = rect.top,
                            right = rect.right,
                            bottom = rect.bottom,
                            topLeftCornerRadius = CornerRadius(radio, radio),
                            topRightCornerRadius = CornerRadius(radio, radio),
                            bottomRightCornerRadius = CornerRadius(radio, radio),
                            bottomLeftCornerRadius = CornerRadius(radio, radio)
                        )
                    )
                }
            }
            drawPath(camino, Color.Black.copy(alpha = 0.68f))

            objetivo?.let { rect ->
                drawRoundRect(
                    color = colorBorde,
                    topLeft = rect.topLeft,
                    size = rect.size,
                    cornerRadius = CornerRadius(radio, radio),
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }

        Surface(
            modifier = Modifier
                .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                .width(anchoTarjetaDp)
                .onSizeChanged { tamanoTarjeta = it },
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            shadowElevation = 10.dp
        ) {
            Column(
                modifier = Modifier
                    .heightIn(max = altoMaximoDp)
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.tutorial_paso, numero, total),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    IconButton(
                        onClick = { terminar() },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.tutorial_cerrar)
                        )
                    }
                }

                Text(
                    text = stringResource(paso.titulo),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(paso.texto),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { terminar() }) {
                        Text(stringResource(R.string.tutorial_omitir))
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    TextButton(
                        onClick = { TutorialController.anterior() },
                        enabled = TutorialController.indice > 0
                    ) {
                        Text(stringResource(R.string.tutorial_anterior))
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Button(
                        onClick = {
                            if (esUltimo) terminar() else TutorialController.siguiente()
                        },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        )
                    ) {
                        Text(
                            text = stringResource(
                                if (esUltimo) R.string.tutorial_listo else R.string.tutorial_siguiente
                            ),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

/** Conecta el overlay con el rol actual y guarda que el recorrido ya se vio. */
@Composable
fun TutorialHost() {
    val context = LocalContext.current
    val rol by AuthRepository.rolActual.collectAsState()
    val scope = rememberCoroutineScope()

    TutorialOverlay(
        onCompletado = { pantalla ->
            val rolActual = rol
            if (rolActual != null && pantalla != null) {
                scope.launch { context.marcarTutorialVisto(rolActual, pantalla) }
            }
        }
    )
}
