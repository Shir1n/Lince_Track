package cl.duoc.lince.backend.necesidad;

import cl.duoc.lince.backend.asignacion.Reemplazo;
import cl.duoc.lince.backend.comun.UsuarioActual;
import cl.duoc.lince.backend.lince.ServicioLince;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class ReglasNecesidadTest {

    static final UsuarioActual ADMIN = new UsuarioActual("uid-admin", "administrador", null, null);
    static final UsuarioActual CONDUCTOR = new UsuarioActual("uid-carlos", "conductor", 37L, null);
    static final UsuarioActual OTRO = new UsuarioActual("uid-otro", "conductor", 99L, null);

    static ServicioLince servicio(String estadoServicio, String statusPL, String referencia) {
        return new ServicioLince(3008, "EXCURSION", "2026-11-20", "08:30", "A", "B", estadoServicio,
                null, new ServicioLince.Persona(37, "Carlos"), new ServicioLince.Asignacion(statusPL),
                new ServicioLince.Reserva(referencia));
    }

    @Test
    void elAdministradorSiempreLasVe() {
        assertThat(ReglasNecesidad.puedeVer(ADMIN, servicio("XX", "CX", "R1"), Optional.empty())).isTrue();
    }

    @Test
    void elConductorDelServicioLasVeYOtroNo() {
        assertThat(ReglasNecesidad.puedeVer(CONDUCTOR, servicio("CF", "RQ", "R1"), Optional.empty())).isTrue();
        assertThat(ReglasNecesidad.puedeVer(OTRO, servicio("CF", "RQ", "R1"), Optional.empty())).isFalse();
    }

    @Test
    void conElServicioCanceladoOEliminadoYaNoLasVe() {
        assertThat(ReglasNecesidad.puedeVer(CONDUCTOR, servicio("XX", "CF", "R1"), Optional.empty())).isFalse();
        assertThat(ReglasNecesidad.puedeVer(CONDUCTOR, servicio("CF", "DL", "R1"), Optional.empty())).isFalse();
    }

    @Test
    void conReemplazoLasVeLaPersonaNuevaYNoLaAnterior() {
        Optional<Reemplazo> reemplazo = Optional.of(new Reemplazo(3008, "uid-otro", "conductor", "2026-11-20"));
        assertThat(ReglasNecesidad.puedeVer(OTRO, servicio("CF", "DL", "R1"), reemplazo)).isTrue();
        assertThat(ReglasNecesidad.puedeVer(CONDUCTOR, servicio("CF", "DL", "R1"), reemplazo)).isFalse();
    }

    @Test
    void vencenLosDiasDeRetencionDespuesDelServicioYSeMuestranHastaEseDia() {
        LocalDate fecha = LocalDate.of(2026, 12, 4);
        LocalDate vence = ReglasNecesidad.venceEl(fecha, 3);
        assertThat(vence).isEqualTo(LocalDate.of(2026, 12, 7));
        assertThat(ReglasNecesidad.venceEl(fecha, -5)).isEqualTo(fecha);
        assertThat(ReglasNecesidad.vigente(vence, LocalDate.of(2026, 12, 7))).isTrue();
        assertThat(ReglasNecesidad.vigente(vence, LocalDate.of(2026, 12, 8))).isFalse();
    }

    @Test
    void limpiaLosEspaciosDeLoQueEscribeCoordinacion() {
        assertThat(ReglasNecesidad.limpiar("  Alérgico   al\tmaní \n")).isEqualTo("Alérgico al maní");
        assertThat(ReglasNecesidad.limpiar(null)).isEmpty();
    }

    @Test
    void laReferenciaDeLaReservaSeLeeSinEspaciosONull() {
        assertThat(servicio("CF", "RQ", " WHAB000000 ").referenciaReserva()).isEqualTo("WHAB000000");
        assertThat(servicio("CF", "RQ", "  ").referenciaReserva()).isNull();
        assertThat(new ServicioLince(1, "TRANSFER", "2026-11-20", "08:30", "A", "B", "CF", null, null, null)
                .referenciaReserva()).isNull();
    }

    static ServicioLince linea(long id, String tipo, String hora, String referencia) {
        return new ServicioLince(id, tipo, "2026-12-06", hora, "A", "B", "CF", null, null,
                new ServicioLince.Asignacion("RQ"), new ServicioLince.Reserva(referencia));
    }

    @Test
    void elTourTieneGuiaSiHayLineaGuiadaOCupoDeGuiaTomado() {
        ServicioLince sinGuia = linea(3622, "EXCURSION", "13:30", "R1");
        ServicioLince guiado = linea(3623, "GUIDED_SERVICE", "13:30", "R1");
        ServicioLince otraReserva = linea(3624, "GUIDED_SERVICE", "13:30", "R2");
        assertThat(ReglasNecesidad.tourConGuia(sinGuia, List.of(sinGuia, guiado), false)).isTrue();
        assertThat(ReglasNecesidad.tourConGuia(sinGuia, List.of(sinGuia, otraReserva), false)).isFalse();
        assertThat(ReglasNecesidad.tourConGuia(sinGuia, List.of(sinGuia), true)).isTrue();
        assertThat(ReglasNecesidad.tourConGuia(linea(3792, "TRANSFER", "05:30", "R3"), List.of(), false)).isFalse();
        assertThat(ReglasNecesidad.tourConGuia(guiado, List.of(guiado), false)).isTrue();
    }

    @Test
    void soloAlConductorDeUnTourConGuiaSeLeOcultaLaComidaYElIdioma() {
        UsuarioActual guia = new UsuarioActual("uid-alfredo", "guia", null, 35L);
        assertThat(ReglasNecesidad.soloLasDelConductor(CONDUCTOR, true)).isTrue();
        assertThat(ReglasNecesidad.soloLasDelConductor(CONDUCTOR, false)).isFalse();
        assertThat(ReglasNecesidad.soloLasDelConductor(guia, true)).isFalse();
        assertThat(ReglasNecesidad.soloLasDelConductor(ADMIN, true)).isFalse();

        assertThat(ReglasNecesidad.visible(TipoNecesidad.MOVILIDAD_REDUCIDA, true)).isTrue();
        assertThat(ReglasNecesidad.visible(TipoNecesidad.SALUD, true)).isTrue();
        assertThat(ReglasNecesidad.visible(TipoNecesidad.OTRO, true)).isTrue();
        assertThat(ReglasNecesidad.visible(TipoNecesidad.ALERGIA, true)).isFalse();
        assertThat(ReglasNecesidad.visible(TipoNecesidad.ALIMENTACION, true)).isFalse();
        assertThat(ReglasNecesidad.visible(TipoNecesidad.IDIOMA, true)).isFalse();
        for (TipoNecesidad tipo : TipoNecesidad.values()) assertThat(ReglasNecesidad.visible(tipo, false)).isTrue();
    }
}
