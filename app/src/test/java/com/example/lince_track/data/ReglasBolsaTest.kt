package com.example.lince_track.data

import com.example.lince_track.data.servicios.ServicioMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/** Bolsa de la oficina: cupos de conductor y guía, plazo para aceptar y "el primero gana". */
class ReglasBolsaTest {

    private val zona = ZoneId.of("America/Santiago")
    private val dia = LocalDate.of(2026, 12, 10)
    /** El día anterior al servicio, a mediodía. */
    private val ahora = ZonedDateTime.of(dia.minusDays(1), java.time.LocalTime.NOON, zona).toInstant()
    private val enUnaHora = ahora.plusSeconds(3600)
    private val haceUnaHora = ahora.minusSeconds(3600)

    private val carlos = PerfilUsuario(Rol.CONDUCTOR, nombre = "Carlos Morales", transportistaId = 37)
    private val patricio = PerfilUsuario(Rol.CONDUCTOR, nombre = "Patricio Lagos", transportistaId = 43)
    private val alfredo = PerfilUsuario(Rol.GUIA, nombre = "Alfredo Pizarro", guiaId = 35)

    /** Tour con traslado propio: EX (conductor 37) + GS (guía 35) de la misma reserva. */
    private val tourEx = linea(Datos.dto(3008, dia, "EXCURSION", transportistaId = 37, referencia = "R1"))
    private val tourGs = linea(Datos.dto(3009, dia, "GUIDED_SERVICE", transportistaId = null, guiaId = 35, referencia = "R1"))
    /** Un transfer solo: lleva también el cupo de guía "3100-G". */
    private val transfer = linea(Datos.dto(3100, dia, "TRANSFER", transportistaId = 37, referencia = "R2"))
    /** Un guiado solo: lleva también el cupo de conductor "3200-C". */
    private val guiado = linea(Datos.dto(3200, dia, "GUIDED_SERVICE", transportistaId = null, guiaId = 35, referencia = "R3"))

    private fun linea(dto: com.example.lince_track.data.remote.dto.ServicioDto) = ServicioMapper.aDominio(dto)!!

    private val oficina = ReglasBolsa.expandir(listOf(tourEx, tourGs, transfer, guiado))

    private fun cupo(
        id: String,
        estado: EstadoCupo,
        rol: Rol = Rol.CONDUCTOR,
        uid: String? = null,
        asignadoIdApi: Long? = null,
        plazo: java.time.Instant? = null
    ) = CupoBolsa(id, rol, estado, uid = uid, asignadoIdApi = asignadoIdApi, plazo = plazo)

    private fun separar(
        bolsa: Map<String, CupoBolsa>,
        perfil: PerfilUsuario,
        uid: String,
        publicados: Map<String, RespuestaServicio> = emptyMap(),
        respuestas: Map<String, RespuestaServicio> = emptyMap(),
        momento: java.time.Instant = ahora
    ) = ReglasBolsa.separar(oficina, bolsa, publicados, respuestas, emptyMap(), perfil, uid, momento)

    private fun ids(lista: List<Servicio>) = lista.map { it.id }.toSet()

    @Test
    fun `cada linea sola suma el cupo del otro rol`() {
        assertEquals(setOf("3008", "3009", "3100", "3200", "3100-G", "3200-C"), ids(oficina))

        val guiaDelTransfer = oficina.first { it.id == "3100-G" }
        assertTrue(guiaDelTransfer.cupoExtra)
        assertTrue(guiaDelTransfer.esGuiado)
        assertEquals(ReglasCompanero.SIN_ASIGNAR, guiaDelTransfer.guia)
        assertNull(guiaDelTransfer.responsableId)
        assertNull(guiaDelTransfer.vehiculo)

        val conductorDelGuiado = oficina.first { it.id == "3200-C" }
        assertFalse(conductorDelGuiado.esGuiado)
        assertEquals(ReglasCompanero.SIN_ASIGNAR, conductorDelGuiado.conductor)
        assertEquals(ReglasBolsa.TIPO_CONDUCTOR_EXTRA, conductorDelGuiado.tipo)
    }

    @Test
    fun `el id de la api y el rol salen del cupo`() {
        assertEquals(3100L, ReglasBolsa.idApi("3100-G"))
        assertEquals(3200L, ReglasBolsa.idApi("3200-C"))
        assertEquals(3008L, ReglasBolsa.idApi("3008"))
        assertNull(ReglasBolsa.idApi("demo-1"))
        assertEquals(Rol.GUIA, ReglasBolsa.rolDe(tourGs))
        assertEquals(Rol.CONDUCTOR, ReglasBolsa.rolDe(tourEx))
        assertEquals(EstadoCupo.LIBRE, EstadoCupo.desde(" LIBRE "))
        assertNull(EstadoCupo.desde("NUEVO"))
    }

    @Test
    fun `lo asignado queda reservado con su plazo solo para esa persona`() {
        val bolsa = mapOf("3008" to cupo("3008", EstadoCupo.RESERVADO, asignadoIdApi = 37, plazo = enUnaHora))

        val deCarlos = separar(bolsa, carlos, "uid-carlos")
        val servicio = deCarlos.mios.first { it.id == "3008" }
        assertEquals(EstadoServicio.PENDIENTE, servicio.estado)
        assertEquals(enUnaHora, servicio.plazoAceptar)
        assertFalse("3008" in ids(deCarlos.disponibles))

        val dePatricio = separar(bolsa, patricio, "uid-patricio")
        assertFalse("3008" in ids(dePatricio.mios))
        assertFalse("3008" in ids(dePatricio.disponibles))
    }

    @Test
    fun `al vencer el plazo pasa a la bolsa de todos los conductores`() {
        val bolsa = mapOf("3008" to cupo("3008", EstadoCupo.RESERVADO, asignadoIdApi = 37, plazo = haceUnaHora))

        for ((perfil, uid) in listOf(carlos to "uid-carlos", patricio to "uid-patricio")) {
            val vista = separar(bolsa, perfil, uid)
            val libre = vista.disponibles.first { it.id == "3008" }
            assertTrue(libre.enBolsa)
            assertEquals(ReglasCompanero.SIN_ASIGNAR, libre.conductor)
            assertNull(libre.plazoAceptar)
            assertFalse("3008" in ids(vista.mios))
        }
    }

    @Test
    fun `cada rol ve solo sus cupos libres`() {
        val bolsa = oficina.associate { it.id to cupo(it.id, EstadoCupo.LIBRE, ReglasBolsa.rolDe(it)) }

        assertEquals(setOf("3008", "3100", "3200-C"), ids(separar(bolsa, patricio, "uid-patricio").disponibles))
        assertEquals(setOf("3009", "3100-G", "3200"), ids(separar(bolsa, alfredo, "uid-alfredo").disponibles))
    }

    @Test
    fun `lo tomado por otra persona desaparece, tambien al instante por lo publicado`() {
        val tomado = mapOf("3100" to cupo("3100", EstadoCupo.TOMADO, uid = "uid-carlos"))
        assertFalse("3100" in ids(separar(tomado, patricio, "uid-patricio").disponibles))

        // El backend aún dice LIBRE, pero Carlos ya publicó que lo aceptó.
        val libre = mapOf("3100" to cupo("3100", EstadoCupo.LIBRE))
        val publicado = mapOf("3100" to RespuestaServicio("3100", EstadoServicio.ACEPTADO, uid = "uid-carlos"))
        val vista = separar(libre, patricio, "uid-patricio", publicados = publicado)
        assertFalse("3100" in ids(vista.disponibles))
        assertFalse("3100" in ids(vista.mios))
    }

    @Test
    fun `lo tomado por la persona o confirmado en la api es suyo`() {
        val tomado = mapOf("3100" to cupo("3100", EstadoCupo.TOMADO, uid = "uid-patricio"))
        val aceptado = mapOf("3100" to RespuestaServicio("3100", EstadoServicio.ACEPTADO, uid = "uid-patricio"))
        val dePatricio = separar(tomado, patricio, "uid-patricio", respuestas = aceptado)
        val servicio = dePatricio.mios.first { it.id == "3100" }
        assertEquals(EstadoServicio.ACEPTADO, servicio.estado)
        assertEquals("Patricio Lagos", servicio.conductor)

        // CF en la API para el transportista 37, sin cuenta registrada en el backend.
        val confirmado = mapOf("3008" to cupo("3008", EstadoCupo.TOMADO, asignadoIdApi = 37))
        assertTrue("3008" in ids(separar(confirmado, carlos, "uid-carlos").mios))
        assertFalse("3008" in ids(separar(confirmado, patricio, "uid-patricio").mios))
    }

    @Test
    fun `quien acepto de la bolsa lo ve pendiente hasta que llega su respuesta`() {
        val tomado = mapOf("3100" to cupo("3100", EstadoCupo.TOMADO, uid = "uid-patricio"))
        val servicio = separar(tomado, patricio, "uid-patricio").mios.first { it.id == "3100" }
        // No trae el estado de la API de quien lo tenía asignado.
        assertEquals(EstadoServicio.PENDIENTE, servicio.estado)
    }

    @Test
    fun `lo rechazado queda en el historial aunque otra persona lo tome`() {
        val tomado = mapOf("3008" to cupo("3008", EstadoCupo.TOMADO, uid = "uid-patricio"))
        val rechazo = mapOf("3008" to RespuestaServicio("3008", EstadoServicio.RECHAZADO, uid = "uid-carlos"))
        val servicio = separar(tomado, carlos, "uid-carlos", respuestas = rechazo).mios.first { it.id == "3008" }
        assertEquals(EstadoServicio.RECHAZADO, servicio.estado)
    }

    @Test
    fun `lo cerrado o que ya partio no se ofrece`() {
        val cerrado = mapOf("3100" to cupo("3100", EstadoCupo.CERRADO))
        assertFalse("3100" in ids(separar(cerrado, patricio, "uid-patricio").disponibles))

        val libre = mapOf("3100" to cupo("3100", EstadoCupo.LIBRE))
        val despues = ZonedDateTime.of(dia, java.time.LocalTime.of(9, 0), zona).toInstant()
        assertFalse("3100" in ids(separar(libre, patricio, "uid-patricio", momento = despues).disponibles))
    }

    @Test
    fun `sin datos de la bolsa un cupo se resuelve como antes`() {
        // Solo viene el 3008: el 3100 (también del transportista 37) se ve por la API.
        val bolsa = mapOf("3008" to cupo("3008", EstadoCupo.LIBRE))
        val vista = separar(bolsa, carlos, "uid-carlos")
        assertTrue("3100" in ids(vista.mios))
        assertFalse("3100-G" in ids(vista.mios))
    }

    @Test
    fun `sin bolsa la vista es la de siempre y no hay disponibles`() {
        val lineas = listOf(tourEx, tourGs, transfer, guiado)
        val vista = ReglasAsignacion.armarVista(
            lineas.filter { it.responsableId == 37L }, lineas, emptyMap(), emptyMap(), emptyMap(), carlos, "uid-carlos"
        )
        assertEquals(setOf("3008", "3100"), ids(vista.mios))
        assertTrue(vista.disponibles.isEmpty())
    }

    @Test
    fun `quien toma el cupo de guia de un transfer aparece como companero`() {
        val lineas = listOf(tourEx, tourGs, transfer, guiado)
        val bolsa = mapOf(
            "3100" to cupo("3100", EstadoCupo.TOMADO, asignadoIdApi = 37),
            "3100-G" to cupo("3100-G", EstadoCupo.TOMADO, Rol.GUIA, uid = "uid-alfredo")
        )
        val publicado = mapOf(
            "3100-G" to RespuestaServicio("3100-G", EstadoServicio.ACEPTADO, nombre = "Alfredo Pizarro", uid = "uid-alfredo")
        )
        val vista = ReglasAsignacion.armarVista(
            lineas.filter { it.responsableId == 37L }, lineas, emptyMap(), emptyMap(), publicado, carlos, "uid-carlos",
            bolsa, ahora
        )
        assertEquals("Alfredo Pizarro", vista.mios.first { it.id == "3100" }.guia)
    }

    @Test
    fun `el administrador ve al companero del cupo extra sin filas nuevas`() {
        val lineas = listOf(tourEx, tourGs, transfer, guiado)
        val publicado = mapOf(
            "3100-G" to RespuestaServicio("3100-G", EstadoServicio.ACEPTADO, nombre = "Alfredo Pizarro", uid = "uid-alfredo")
        )
        val vista = ReglasAsignacion.armarVista(
            lineas, emptyList(), emptyMap(), emptyMap(), publicado, PerfilUsuario(Rol.ADMINISTRADOR), "uid-admin"
        )
        assertEquals(setOf("3008", "3009", "3100", "3200"), ids(vista.mios))
        assertEquals("Alfredo Pizarro", vista.mios.first { it.id == "3100" }.guia)
        assertTrue(vista.disponibles.isEmpty())
    }
}
