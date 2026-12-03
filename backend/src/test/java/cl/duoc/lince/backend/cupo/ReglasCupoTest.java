package cl.duoc.lince.backend.cupo;

import cl.duoc.lince.backend.lince.ServicioLince;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.assertj.core.api.Assertions.assertThat;

class ReglasCupoTest {

    static final ZoneId SANTIAGO = ZoneId.of("America/Santiago");

    static ServicioLince linea(long id, String tipo, String hora, String referencia, Long transportista, Long guia,
                               String statusPL) {
        return new ServicioLince(id, tipo, "2026-11-20", hora, "Hotel Centro Puerto Varas", "Volcán Osorno", "CF",
                guia == null ? null : new ServicioLince.Persona(guia, "Guía " + guia),
                transportista == null ? null : new ServicioLince.Persona(transportista, "Conductor " + transportista),
                new ServicioLince.Asignacion(statusPL), new ServicioLince.Reserva(referencia));
    }

    final ServicioLince ex = linea(1, "EXCURSION", "08:30", "RES-1", 37L, null, "RQ");
    final ServicioLince gs = linea(2, "GUIDED_SERVICE", "08:30", "RES-1", null, 35L, "RQ");
    final ServicioLince transferSolo = linea(3, "TRANSFER", "10:00", "RES-2", 37L, null, "RQ");
    final List<ServicioLince> oficina = List.of(ex, gs, transferSolo);

    @Test
    void unServicioSinPersonalNoTraeStatusPLYNoFalla() {
        // La API entrega statusPL null cuando nadie está asignado (SIN_ASIGNAR).
        ServicioLince sinNadie = linea(9, "TRANSFER", "10:00", "RES-5", null, null, null);
        assertThat(sinNadie.estaCancelado()).isFalse();
        assertThat(ReglasCupo.asignadoApi(sinNadie, RolCupo.CONDUCTOR)).isNull();
    }

    @Test
    void lasDosLineasDeUnTourSonCompaneras() {
        assertThat(ReglasCupo.companero(ex, oficina)).contains(gs);
        assertThat(ReglasCupo.companero(gs, oficina)).contains(ex);
        assertThat(ReglasCupo.companero(transferSolo, oficina)).isEmpty();
    }

    @Test
    void otraReservaUOtroHorarioNoEsCompanera() {
        ServicioLince tarde = linea(4, "GUIDED_SERVICE", "18:00", "RES-1", null, 35L, "RQ");
        ServicioLince otraReserva = linea(5, "GUIDED_SERVICE", "08:30", "RES-9", null, 35L, "RQ");

        assertThat(ReglasCupo.companero(ex, List.of(ex, tarde, otraReserva))).isEmpty();
    }

    @Test
    void enUnTourCadaLineaLlevaElCupoDeSuRol() {
        assertThat(ReglasCupo.tieneCupo(ex, RolCupo.CONDUCTOR, oficina)).isTrue();
        assertThat(ReglasCupo.tieneCupo(ex, RolCupo.GUIA, oficina)).isFalse();
        assertThat(ReglasCupo.tieneCupo(gs, RolCupo.GUIA, oficina)).isTrue();
        assertThat(ReglasCupo.tieneCupo(gs, RolCupo.CONDUCTOR, oficina)).isFalse();
    }

    @Test
    void unaLineaSolaLlevaLosDosCupos() {
        assertThat(ReglasCupo.tieneCupo(transferSolo, RolCupo.CONDUCTOR, oficina)).isTrue();
        assertThat(ReglasCupo.tieneCupo(transferSolo, RolCupo.GUIA, oficina)).isTrue();
    }

    @Test
    void elCupoExtraLlevaSufijo() {
        assertThat(ReglasCupo.cupoId(transferSolo, RolCupo.CONDUCTOR)).isEqualTo("3");
        assertThat(ReglasCupo.cupoId(transferSolo, RolCupo.GUIA)).isEqualTo("3-G");
        assertThat(ReglasCupo.cupoId(gs, RolCupo.CONDUCTOR)).isEqualTo("2-C");
    }

    /** Servicio del viernes 20-11 a las 08:30, con los valores de application.yml (24 h, tope de 48 h). */
    static final LocalDateTime INICIO_SERVICIO = LocalDateTime.of(2026, 11, 20, 8, 30);

    static Instant a(int dia, int hora, int minuto) {
        return ZonedDateTime.of(2026, 11, dia, hora, minuto, 0, 0, SANTIAGO).toInstant();
    }

    static Instant plazo(Instant asignado) {
        return ReglasCupo.plazo(asignado, INICIO_SERVICIO, SANTIAGO, 1440, 48);
    }

    @Test
    void conAnticipacionElPlazoEsUnDiaDesdeLaAsignacion() {
        assertThat(plazo(a(10, 10, 0))).isEqualTo(a(11, 10, 0));
    }

    @Test
    void elPlazoNuncaPasaDelTopeAntesDelServicio() {
        // Asignado 2,5 días antes: el tope (miércoles 18 a las 08:30) lo deja en unas 12 horas.
        assertThat(plazo(a(17, 20, 30))).isEqualTo(a(18, 8, 30));
    }

    @Test
    void asignadoDespuesDelTopeIgualTieneDosHoras() {
        assertThat(plazo(a(19, 15, 0))).isEqualTo(a(19, 17, 0));
    }

    @Test
    void elPlazoMinimoTerminaUnaHoraAntesDelServicio() {
        assertThat(plazo(a(20, 6, 0))).isEqualTo(a(20, 7, 30));
    }

    @Test
    void conMenosDeUnaHoraQuedaLibreAlTiro() {
        assertThat(plazo(a(20, 8, 0))).isEqualTo(a(20, 8, 0));
    }

    @Test
    void unPlazoConfiguradoMenorQueDosHorasNoSeAlarga() {
        Instant asignado = a(19, 15, 0);
        assertThat(ReglasCupo.plazo(asignado, INICIO_SERVICIO, SANTIAGO, 30, 48)).isEqualTo(a(19, 15, 30));
    }

    @Test
    void soloElCupoDelTipoDeLaLineaTraeAsignadoDeLaApi() {
        assertThat(ReglasCupo.asignadoApi(transferSolo, RolCupo.CONDUCTOR)).isEqualTo(37L);
        assertThat(ReglasCupo.asignadoApi(transferSolo, RolCupo.GUIA)).isNull();
        assertThat(ReglasCupo.asignadoApi(linea(6, "TRANSFER", "10:00", "R", 37L, null, "DL"), RolCupo.CONDUCTOR))
                .isNull();
    }

    // ---------- Estado ----------

    final Instant ahora = ZonedDateTime.of(2026, 11, 18, 9, 0, 0, 0, SANTIAGO).toInstant();
    final Instant despues = ahora.plusSeconds(3600);
    final Instant antes = ahora.minusSeconds(3600);

    ReglasCupo.Datos datos(String tomadoPor, String reemplazo, Long idApi, boolean cf, boolean rechazo, Instant plazo) {
        return new ReglasCupo.Datos(false, false, tomadoPor, reemplazo, idApi, cf, rechazo, plazo, ahora);
    }

    @Test
    void asignadoConPlazoVigenteEstaReservado() {
        assertThat(ReglasCupo.estado(datos(null, null, 37L, false, false, despues)))
                .isEqualTo(ReglasCupo.Estado.RESERVADO);
    }

    @Test
    void conElPlazoVencidoQuedaLibre() {
        assertThat(ReglasCupo.estado(datos(null, null, 37L, false, false, antes))).isEqualTo(ReglasCupo.Estado.LIBRE);
    }

    @Test
    void siElAsignadoRechazaQuedaLibreSinEsperar() {
        assertThat(ReglasCupo.estado(datos(null, null, 37L, false, true, despues))).isEqualTo(ReglasCupo.Estado.LIBRE);
    }

    @Test
    void sinNadieAsignadoEstaLibre() {
        assertThat(ReglasCupo.estado(datos(null, null, null, false, false, null))).isEqualTo(ReglasCupo.Estado.LIBRE);
    }

    @Test
    void aceptadoEstaTomado() {
        assertThat(ReglasCupo.estado(datos("uid-a", null, 37L, false, false, despues)))
                .isEqualTo(ReglasCupo.Estado.TOMADO);
    }

    @Test
    void confirmadoEnLaApiEstaTomado() {
        assertThat(ReglasCupo.estado(datos(null, null, 37L, true, false, antes))).isEqualTo(ReglasCupo.Estado.TOMADO);
    }

    @Test
    void unReemplazoQuitaElCupoAQuienLoTenia() {
        assertThat(ReglasCupo.estado(datos("uid-a", "uid-b", null, false, false, despues)))
                .isEqualTo(ReglasCupo.Estado.RESERVADO);
        assertThat(ReglasCupo.estado(datos("uid-b", "uid-b", null, false, false, despues)))
                .isEqualTo(ReglasCupo.Estado.TOMADO);
    }

    @Test
    void canceladoOYaPartidoSinNadieEstaCerrado() {
        assertThat(ReglasCupo.estado(new ReglasCupo.Datos(true, false, "uid-a", null, null, false, false, null, ahora)))
                .isEqualTo(ReglasCupo.Estado.CERRADO);
        assertThat(ReglasCupo.estado(new ReglasCupo.Datos(false, true, null, null, null, false, false, null, ahora)))
                .isEqualTo(ReglasCupo.Estado.CERRADO);
        assertThat(ReglasCupo.estado(new ReglasCupo.Datos(false, true, "uid-a", null, null, false, false, null, ahora)))
                .isEqualTo(ReglasCupo.Estado.TOMADO);
    }

    @Test
    void elRolSeLeeDelClaim() {
        assertThat(RolCupo.desdeClaim("guia")).isEqualTo(RolCupo.GUIA);
        assertThat(RolCupo.desdeClaim("Conductor")).isEqualTo(RolCupo.CONDUCTOR);
        assertThat(RolCupo.desdeClaim("administrador")).isNull();
        assertThat(RolCupo.desdeClaim(null)).isNull();
    }

    @Test
    void losHorariosQueSeCruzanOSeTocanSonTope() {
        ServicioLince base = conHora("07:30", "Tour medio día");
        // Una excursión dura 4 horas: termina a las 11:30.
        assertTrue(ReglasCupo.seCruzan(base, conHora("11:30", "Otro")));
        assertTrue(ReglasCupo.seCruzan(conHora("11:30", "Otro"), base));
        assertFalse(ReglasCupo.seCruzan(base, conHora("11:31", "Otro")));
    }

    @Test
    void unDiaCompletoChocaConTodoLoDeEseDia() {
        ServicioLince chiloe = conHora("07:30", "Excursión Chiloé (día completo)");
        assertTrue(ReglasCupo.seCruzan(chiloe, conHora("21:15", "Transfer")));
    }

    private static ServicioLince conHora(String hora, String descripcion) {
        return new ServicioLince(9, "EXCURSION", "2026-11-20", hora, "A", "B", "CF", null, null,
                new ServicioLince.Asignacion(null), null, null, descripcion);
    }
}
