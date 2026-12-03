package cl.duoc.lince.backend.pasajero;

import cl.duoc.lince.backend.lince.ServicioLince;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static cl.duoc.lince.backend.pasajero.TipoPasajero.ADULTO;
import static cl.duoc.lince.backend.pasajero.TipoPasajero.NINO;
import static org.assertj.core.api.Assertions.assertThat;

class ReglasPasajerosTest {

    static Pasajero guardado(String nombre, TipoPasajero tipo, String idExterno) {
        return new Pasajero("RES-1", 5001, nombre, tipo, null, idExterno, LocalDate.of(2026, 11, 23), "uid",
                Instant.EPOCH);
    }

    @Test
    void sinCantidadEnLaApiNoHayLimite() {
        assertThat(ReglasPasajeros.hayCupo(null, ADULTO, List.of(ADULTO, ADULTO))).isTrue();
        assertThat(ReglasPasajeros.hayCupo(new ServicioLince.Pax(0, 0, 0), NINO, List.of(ADULTO))).isTrue();
    }

    @Test
    void respetaAdultosYNinosSiSumanElTotal() {
        ServicioLince.Pax pax = new ServicioLince.Pax(2, 1, 3);
        assertThat(ReglasPasajeros.hayCupo(pax, ADULTO, List.of(ADULTO))).isTrue();
        assertThat(ReglasPasajeros.hayCupo(pax, ADULTO, List.of(ADULTO, ADULTO))).isFalse();
        assertThat(ReglasPasajeros.hayCupo(pax, NINO, List.of(ADULTO, ADULTO))).isTrue();
        assertThat(ReglasPasajeros.hayCupo(pax, NINO, List.of(ADULTO, ADULTO, NINO))).isFalse();
    }

    @Test
    void siNoCuadranSoloCuentaElTotal() {
        ServicioLince.Pax pax = new ServicioLince.Pax(1, 0, 2);
        assertThat(ReglasPasajeros.hayCupo(pax, NINO, List.of(ADULTO))).isTrue();
        assertThat(ReglasPasajeros.hayCupo(pax, ADULTO, List.of(ADULTO, NINO))).isFalse();
    }

    @Test
    void elTramoEsLaFechaYHoraDelPickup() {
        ServicioLince s = new ServicioLince(1, "EXCURSION", "2026-11-20", "08:30", "A", "B", "CF", null, null, null);
        assertThat(ReglasPasajeros.tramo(s)).isEqualTo("2026-11-20T08:30");
    }

    @Test
    void copiarDeLaApiCreaCambiaYBorraLoQueSobra() {
        Pasajero igual = guardado("Ana", ADULTO, "p1");
        Pasajero cambia = guardado("Beto", ADULTO, "p2");
        Pasajero yaNoEsta = guardado("Carla", ADULTO, "p3");
        Pasajero aMano = guardado("Dani", NINO, null);

        ReglasPasajeros.Cambios c = ReglasPasajeros.copiar(
                List.of(new PasajeroApi("p1", "Ana", ADULTO), new PasajeroApi("p2", "Beto", NINO),
                        new PasajeroApi("p4", "Eva", ADULTO)),
                List.of(igual, cambia, yaNoEsta, aMano));

        assertThat(c.nuevos()).extracting(PasajeroApi::idExterno).containsExactly("p4");
        assertThat(c.actualizados()).containsExactly(cambia);
        assertThat(cambia.getTipo()).isEqualTo(NINO);
        assertThat(c.sobran()).containsExactlyInAnyOrder(yaNoEsta, aMano);
    }

    @Test
    void limpiarJuntaEspacios() {
        assertThat(ReglasPasajeros.limpiar("  María   José ")).isEqualTo("María José");
        assertThat(ReglasPasajeros.limpiar(null)).isEmpty();
    }
}
