package com.example.lince_track.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReglasPasajerosTest {

    private fun p(id: Long, tipo: TipoPasajero = TipoPasajero.ADULTO, nombre: String = "P$id") =
        PasajeroReserva(id, nombre, tipo)

    private val reserva = ListaPasajeros(adultos = 2, ninos = 1, total = 3, principal = "Ana Pérez")

    @Test
    fun respetaAdultosYNinosSiSumanElTotal() {
        val conDos = reserva.copy(pasajeros = listOf(p(1), p(2)))
        assertFalse(ReglasPasajeros.hayCupo(conDos, TipoPasajero.ADULTO))
        assertTrue(ReglasPasajeros.hayCupo(conDos, TipoPasajero.NINO))
        // Al editar, el propio pasajero no cuenta.
        assertTrue(ReglasPasajeros.hayCupo(conDos, TipoPasajero.ADULTO, sinContar = 2))
        assertEquals(TipoPasajero.NINO, ReglasPasajeros.tipoSugerido(conDos))
        assertEquals(0 to 1, ReglasPasajeros.faltan(conDos))
        assertFalse(ReglasPasajeros.hayCupo(conDos.copy(pasajeros = conDos.pasajeros + p(3, TipoPasajero.NINO)), TipoPasajero.NINO))
    }

    @Test
    fun siNoCuadranCuentaElTotalYSinTotalNoHayLimite() {
        val raro = ListaPasajeros(adultos = 1, total = 2, pasajeros = listOf(p(1)))
        assertTrue(ReglasPasajeros.hayCupo(raro, TipoPasajero.NINO))
        assertEquals(1 to 0, ReglasPasajeros.faltan(raro))
        assertTrue(ReglasPasajeros.hayCupo(ListaPasajeros(pasajeros = listOf(p(1), p(2))), TipoPasajero.ADULTO))
        assertEquals(0 to 0, ReglasPasajeros.faltan(ListaPasajeros()))
    }

    @Test
    fun laListaDeLaApiYLaDeEjemploNoSeEditan() {
        assertFalse(ReglasPasajeros.hayCupo(reserva.copy(deLaApi = true), TipoPasajero.ADULTO))
        assertFalse(ReglasPasajeros.hayCupo(reserva.copy(ejemplo = true), TipoPasajero.ADULTO))
    }

    @Test
    fun proponeAlPrincipalSoloSiNoEstaCargado() {
        assertEquals("Ana Pérez", ReglasPasajeros.nombreSugerido(reserva))
        assertEquals("", ReglasPasajeros.nombreSugerido(reserva.copy(pasajeros = listOf(p(1, nombre = "ana pérez")))))
        assertEquals("", ReglasPasajeros.nombreSugerido(reserva.copy(principal = null)))
    }

    @Test
    fun cuentaQuienesSubieron() {
        val lista = reserva.copy(pasajeros = listOf(p(1).copy(subio = true), p(2)))
        assertEquals(1, lista.subieron)
        assertEquals(3, lista.esperados)
        assertEquals(4, ListaPasajeros(total = 0, pasajeros = List(4) { p(it.toLong()) }).esperados)
    }

    @Test
    fun losServiciosDeEjemploMuestranSusNombres() {
        val servicio = Datos.servicio(3100).copy(pasajeros = 2, nombresPasajeros = listOf("Demo x2", " "))
        val lista = ReglasPasajeros.deEjemplo(servicio)
        assertTrue(lista.ejemplo)
        assertEquals(listOf("Demo x2"), lista.pasajeros.map { it.nombre })
        assertEquals(2, lista.total)
    }

    @Test
    fun unTipoDesconocidoEsAdulto() {
        assertEquals(TipoPasajero.NINO, TipoPasajero.desde(" NINO "))
        assertEquals(TipoPasajero.ADULTO, TipoPasajero.desde("INFANTE"))
    }
}
