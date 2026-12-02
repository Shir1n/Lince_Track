package com.example.lince_track.ui

import com.example.lince_track.ui.theme.TamanoLetra
import org.junit.Assert.assertEquals
import org.junit.Test

class TamanoLetraTest {

    @Test
    fun multiplicaLaEscalaDelCelular() {
        assertEquals(1.0f, TamanoLetra.NORMAL.escalaCon(1.0f), 0.001f)
        assertEquals(1.15f, TamanoLetra.GRANDE.escalaCon(1.0f), 0.001f)
        assertEquals(1.3f, TamanoLetra.MUY_GRANDE.escalaCon(1.0f), 0.001f)
        // Con la letra del celular ya en 1,3: 1,3 × 1,3 = 1,69.
        assertEquals(1.69f, TamanoLetra.MUY_GRANDE.escalaCon(1.3f), 0.001f)
        // Con la letra del celular chica también se respeta.
        assertEquals(1.035f, TamanoLetra.GRANDE.escalaCon(0.9f), 0.001f)
    }

    @Test
    fun nuncaPasaDelTopeNiAchicaLaLetraDelCelular() {
        assertEquals(TamanoLetra.ESCALA_MAXIMA, TamanoLetra.MUY_GRANDE.escalaCon(1.8f), 0.001f)
        // Si el celular ya está sobre el tope, se deja como está (no se achica).
        assertEquals(2.2f, TamanoLetra.MUY_GRANDE.escalaCon(2.2f), 0.001f)
        assertEquals(2.0f, TamanoLetra.NORMAL.escalaCon(2.0f), 0.001f)
    }

    @Test
    fun loGuardadoDesconocidoOVacioEsNormal() {
        assertEquals(TamanoLetra.GRANDE, TamanoLetra.desde("GRANDE"))
        assertEquals(TamanoLetra.MUY_GRANDE, TamanoLetra.desde("MUY_GRANDE"))
        assertEquals(TamanoLetra.NORMAL, TamanoLetra.desde(null))
        assertEquals(TamanoLetra.NORMAL, TamanoLetra.desde("GIGANTE"))
    }
}
