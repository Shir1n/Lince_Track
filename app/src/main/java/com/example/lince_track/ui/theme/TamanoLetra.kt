package com.example.lince_track.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/**
 * Tamaño de letra elegido en Ajustes, para conductores y guías que leen mejor con letra grande. Multiplica la escala
 * de fuente de Android en toda la app (también los textos con tamaño fijo), sin cambiar el ajuste del celular.
 */
enum class TamanoLetra(val factor: Float) {
    NORMAL(1.0f),
    GRANDE(1.15f),
    MUY_GRANDE(1.3f);

    /**
     * Escala final a partir de la que ya trae el celular. Nunca pasa de [ESCALA_MAXIMA] (más allá, las pantallas se
     * desarman), pero tampoco achica la letra de quien ya la tiene muy grande en Android.
     */
    fun escalaCon(escalaSistema: Float): Float =
        if (escalaSistema >= ESCALA_MAXIMA) escalaSistema
        else (escalaSistema * factor).coerceAtMost(ESCALA_MAXIMA)

    companion object {
        const val ESCALA_MAXIMA = 2.0f

        /** Lo guardado en DataStore; un valor vacío o desconocido es NORMAL. */
        fun desde(nombre: String?): TamanoLetra = entries.firstOrNull { it.name == nombre } ?: NORMAL
    }
}

/**
 * Para lo que tiene un espacio fijo y no debe crecer con la letra de la app (la barra inferior y el propio selector de
 * tamaño): usa solo la escala de letra del celular, sin el factor elegido en Ajustes.
 */
@Composable
fun SinEscalaDeLaApp(content: @Composable () -> Unit) {
    val densidad = LocalDensity.current
    val escalaSistema = LocalConfiguration.current.fontScale
    CompositionLocalProvider(
        LocalDensity provides Density(density = densidad.density, fontScale = escalaSistema),
        content = content
    )
}
