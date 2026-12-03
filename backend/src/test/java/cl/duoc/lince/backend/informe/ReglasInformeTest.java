package cl.duoc.lince.backend.informe;

import cl.duoc.lince.backend.cupo.RolCupo;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ReglasInformeTest {

    @Test
    void validaSucesosYObservaciones() {
        assertThat(ReglasInforme.sucesosValidos("  Viaje sin novedades  ")).isTrue();
        assertThat(ReglasInforme.sucesosValidos("   ")).isFalse();
        assertThat(ReglasInforme.sucesosValidos(null)).isFalse();
        assertThat(ReglasInforme.sucesosValidos("a".repeat(1001))).isFalse();

        assertThat(ReglasInforme.observacionesValidas(null)).isTrue();
        assertThat(ReglasInforme.observacionesValidas("")).isTrue();
        assertThat(ReglasInforme.observacionesValidas("a".repeat(500))).isTrue();
        assertThat(ReglasInforme.observacionesValidas("a".repeat(501))).isFalse();
    }

    @Test
    void limpiaAutorConFallbackPorRol() {
        assertThat(ReglasInforme.limpiarAutor("  Carlos Morales  ", RolCupo.CONDUCTOR))
                .isEqualTo("Carlos Morales");
        assertThat(ReglasInforme.limpiarAutor("   ", RolCupo.CONDUCTOR)).isEqualTo("Conductor");
        assertThat(ReglasInforme.limpiarAutor(null, RolCupo.GUIA)).isEqualTo("Guía");
        assertThat(ReglasInforme.limpiarAutor("x".repeat(200), RolCupo.GUIA)).hasSize(ReglasInforme.MAX_AUTOR);
    }

    @Test
    void normalizaEtiquetasDeduplicandoYQuitandoNulos() {
        List<EtiquetaInforme> entrada = Arrays.asList(
                EtiquetaInforme.RETRASO_TRAFICO,
                null,
                EtiquetaInforme.CLIMA_ADVERSO,
                EtiquetaInforme.RETRASO_TRAFICO
        );
        assertThat(ReglasInforme.normalizarEtiquetas(entrada))
                .containsExactly(EtiquetaInforme.RETRASO_TRAFICO, EtiquetaInforme.CLIMA_ADVERSO);
        assertThat(ReglasInforme.normalizarEtiquetas(null)).isEmpty();
    }
}
