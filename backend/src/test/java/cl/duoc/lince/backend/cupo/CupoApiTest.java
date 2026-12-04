package cl.duoc.lince.backend.cupo;

import cl.duoc.lince.backend.asignacion.AsignacionesClient;
import cl.duoc.lince.backend.asignacion.CuentasApi;
import cl.duoc.lince.backend.asignacion.Reemplazo;
import cl.duoc.lince.backend.hito.HitoRepository;
import cl.duoc.lince.backend.lince.LinceClient;
import cl.duoc.lince.backend.lince.ServicioLince;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Bolsa de servicios con H2 en memoria, la API de Southbound simulada y un reloj que los tests pueden adelantar.
 * Parte el 18-11-2026 a las 09:00 en Santiago; los servicios son del 20-11.
 *
 * Reserva "RES-1": el 1 (EX, transportista 37) y el 2 (GS, guía 35) son el mismo tour.
 * Reserva "RES-2": el 3 es un transfer solo (transportista 37), así que también tiene cupo de guía ("3-G").
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:lince-cupos;DB_CLOSE_DELAY=-1")
class CupoApiTest {

    static final ZoneId SANTIAGO = ZoneId.of("America/Santiago");
    static final Instant INICIO = ZonedDateTime.of(2026, 11, 18, 9, 0, 0, 0, SANTIAGO).toInstant();
    static final AtomicReference<Instant> AHORA = new AtomicReference<>(INICIO);

    /** Reloj que avanza solo cuando el test lo pide. */
    static class RelojMovil extends Clock {
        private final ZoneId zona;

        RelojMovil(ZoneId zona) {
            this.zona = zona;
        }

        @Override
        public ZoneId getZone() {
            return zona;
        }

        @Override
        public Clock withZone(ZoneId z) {
            return new RelojMovil(z);
        }

        @Override
        public Instant instant() {
            return AHORA.get();
        }
    }

    @TestConfiguration
    static class Reloj {
        @Bean
        @Primary
        Clock relojDePrueba() {
            return new RelojMovil(SANTIAGO);
        }
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    CupoService cupos;

    @Autowired
    CupoTomadoRepository tomados;

    @Autowired
    CupoRechazoRepository rechazos;

    @Autowired
    CupoPlazoRepository plazos;

    @Autowired
    HitoRepository hitos;

    @MockitoBean
    LinceClient lince;

    @MockitoBean
    AsignacionesClient asignaciones;

    @MockitoBean
    PublicadorCupos publicador;

    static ServicioLince linea(long id, String tipo, String referencia, Long transportista, Long guia, String statusPL) {
        return new ServicioLince(id, tipo, "2026-11-20", "08:30", "Hotel Centro Puerto Varas", "Volcán Osorno", "CF",
                guia == null ? null : new ServicioLince.Persona(guia, "Guía API"),
                transportista == null ? null : new ServicioLince.Persona(transportista, "Conductor API"),
                new ServicioLince.Asignacion(statusPL), new ServicioLince.Reserva(referencia));
    }

    final ServicioLince ex = linea(1, "EXCURSION", "RES-1", 37L, null, "RQ");
    final ServicioLince gs = linea(2, "GUIDED_SERVICE", "RES-1", null, 35L, "RQ");
    final ServicioLince transfer = linea(3, "TRANSFER", "RES-2", 37L, null, "RQ");

    @BeforeEach
    void oficina() {
        AHORA.set(INICIO);
        List<ServicioLince> todos = List.of(ex, gs, transfer);
        when(lince.serviciosOficina(any(), any())).thenReturn(todos);
        for (ServicioLince s : todos) when(lince.servicio(s.id())).thenReturn(Optional.of(s));
        when(publicador.persona(any())).thenReturn(Optional.of(new PublicadorCupos.Persona("Nombre Cuenta", "+569")));
    }

    @AfterEach
    void limpiar() {
        tomados.deleteAll();
        rechazos.deleteAll();
        plazos.deleteAll();
        hitos.deleteAll();
        cupos.limpiarCache();
    }

    static RequestPostProcessor conductor(String uid, long transportistaId) {
        return jwt().jwt(j -> j.subject(uid).claim("rol", "conductor").claim("transportistaId", transportistaId))
                .authorities(new SimpleGrantedAuthority("ROLE_CONDUCTOR"));
    }

    static RequestPostProcessor guia(String uid, long guiaId) {
        return jwt().jwt(j -> j.subject(uid).claim("rol", "guia").claim("guiaId", guiaId))
                .authorities(new SimpleGrantedAuthority("ROLE_GUIA"));
    }

    static RequestPostProcessor admin() {
        return jwt().jwt(j -> j.subject("uid-admin").claim("rol", "administrador"))
                .authorities(new SimpleGrantedAuthority("ROLE_ADMINISTRADOR"));
    }

    ResultActions listar() throws Exception {
        return mvc.perform(get("/api/cupos?desde=2026-11-20&hasta=2026-11-20").with(conductor("uid-carlos", 37)));
    }

    ResultActions accion(String que, RequestPostProcessor quien, long servicioId, String rol) throws Exception {
        return mvc.perform(post("/api/cupos/" + que).with(quien).contentType(MediaType.APPLICATION_JSON)
                .content("{\"servicioId\": %d, \"rol\": \"%s\"}".formatted(servicioId, rol)));
    }

    @Test
    void cadaServicioTieneSusCuposYElAsignadoLosTieneReservados() throws Exception {
        listar().andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[0].cupoId").value("1"))
                .andExpect(jsonPath("$[0].rol").value("conductor"))
                .andExpect(jsonPath("$[0].estado").value("RESERVADO"))
                .andExpect(jsonPath("$[0].asignadoIdApi").value(37))
                // Visto a menos de 48 h del servicio (pasó el tope): el plazo mínimo de 2 horas.
                .andExpect(jsonPath("$[0].plazo").value("2026-11-18T14:00:00Z"))
                .andExpect(jsonPath("$[1].cupoId").value("2"))
                .andExpect(jsonPath("$[1].rol").value("guia"))
                .andExpect(jsonPath("$[2].cupoId").value("3"))
                // El transfer solo también tiene cupo de guía, libre porque la API no trae guía.
                .andExpect(jsonPath("$[3].cupoId").value("3-G"))
                .andExpect(jsonPath("$[3].estado").value("LIBRE"));
    }

    @Test
    void siElAsignadoNoTieneCuentaElCupoQuedaLibreAlTiro() throws Exception {
        // El guía 35 de la API no tiene cuenta en la app: nadie podría aceptar su reserva.
        when(asignaciones.cuentas()).thenReturn(Optional.of(new CuentasApi(Set.of(37L), Set.of())));

        listar().andExpect(status().isOk())
                .andExpect(jsonPath("$[0].estado").value("RESERVADO"))
                .andExpect(jsonPath("$[1].cupoId").value("2"))
                .andExpect(jsonPath("$[1].estado").value("LIBRE"))
                .andExpect(jsonPath("$[1].asignadoIdApi").value(35))
                .andExpect(jsonPath("$[1].plazo").doesNotExist());

        accion("aceptar", guia("uid-alfredo", 40), 2, "guia")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("TOMADO"))
                .andExpect(jsonPath("$.uid").value("uid-alfredo"));
        // Sin reserva no hay plazo que vencer, así que tampoco se avisa.
        verify(publicador, never()).avisarPlazoVencido(any(), anyLong(), any(), any(), any());
    }

    @Test
    void siNoSeSabeQuienTieneCuentaLaBolsaSigueComoAntes() throws Exception {
        when(asignaciones.cuentas()).thenThrow(new RuntimeException("Firestore no responde"));

        listar().andExpect(status().isOk())
                .andExpect(jsonPath("$[1].estado").value("RESERVADO"));
    }

    @Test
    void mientrasCorreElPlazoSoloLoAceptaElAsignado() throws Exception {
        accion("aceptar", conductor("uid-otro", 38), 1, "conductor")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("CUPO_RESERVADO"));

        accion("aceptar", conductor("uid-carlos", 37), 1, "conductor")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("TOMADO"))
                .andExpect(jsonPath("$.uid").value("uid-carlos"))
                .andExpect(jsonPath("$.nombre").value("Nombre Cuenta"));
        verify(publicador).publicarTomado(eq("1"), eq(1L), eq(RolCupo.CONDUCTOR), eq("uid-carlos"), any(),
                eq("2026-11-20"), isNull());
    }

    @Test
    void alVencerElPlazoPasaALaBolsaYSeAvisaUnaVez() throws Exception {
        when(publicador.uidDe(RolCupo.CONDUCTOR, 37)).thenReturn(Optional.of("uid-carlos"));
        listar();
        AHORA.set(INICIO.plusSeconds(3 * 3600));

        listar().andExpect(jsonPath("$[0].estado").value("LIBRE"));
        listar();
        verify(publicador, times(1)).avisarPlazoVencido(eq("1"), eq(1L), eq(RolCupo.CONDUCTOR), eq("uid-carlos"),
                eq("2026-11-20"));

        accion("aceptar", conductor("uid-otro", 38), 1, "conductor").andExpect(status().isOk());
        accion("aceptar", conductor("uid-carlos", 37), 1, "conductor")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("CUPO_TOMADO"));
    }

    @Test
    void elPrimeroQueAceptaUnCupoLibreSeLoQueda() throws Exception {
        accion("aceptar", guia("uid-alfredo", 35), 3, "guia")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cupoId").value("3-G"));
        accion("aceptar", guia("uid-otra", 36), 3, "guia")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("CUPO_TOMADO"));
        // Aceptar dos veces no es error.
        accion("aceptar", guia("uid-alfredo", 35), 3, "guia").andExpect(status().isOk());

        listar().andExpect(jsonPath("$[3].estado").value("TOMADO"))
                .andExpect(jsonPath("$[3].uid").value("uid-alfredo"));
    }

    @Test
    void alAceptarSeAvisaAlCompaneroDelTour() throws Exception {
        accion("aceptar", conductor("uid-carlos", 37), 1, "conductor").andExpect(status().isOk());

        accion("aceptar", guia("uid-alfredo", 35), 2, "guia").andExpect(status().isOk());

        verify(publicador).publicarTomado(eq("2"), eq(2L), eq(RolCupo.GUIA), eq("uid-alfredo"), any(),
                eq("2026-11-20"), eq("uid-carlos"));
    }

    @Test
    void siElAsignadoRechazaQuedaLibreAlTiroYNoPuedeVolver() throws Exception {
        accion("rechazar", conductor("uid-carlos", 37), 3, "conductor")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("LIBRE"));

        accion("aceptar", conductor("uid-carlos", 37), 3, "conductor")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("YA_RECHAZADO"));
        accion("aceptar", conductor("uid-otro", 38), 3, "conductor").andExpect(status().isOk());
    }

    @Test
    void quienTomoYRechazaDevuelveElCupoALaBolsa() throws Exception {
        accion("aceptar", guia("uid-alfredo", 35), 3, "guia").andExpect(status().isOk());

        accion("rechazar", guia("uid-alfredo", 35), 3, "guia")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("LIBRE"));
        verify(publicador).quitar("3-G");
        accion("aceptar", guia("uid-otra", 36), 3, "guia").andExpect(status().isOk());
    }

    @Test
    void unReemplazoTieneSuPlazoYQuitaElCupoAQuienLoTenia() throws Exception {
        accion("aceptar", conductor("uid-carlos", 37), 1, "conductor").andExpect(status().isOk());
        when(asignaciones.de(1)).thenReturn(Optional.of(
                new Reemplazo(1, "uid-patricio", "conductor", "2026-11-20", INICIO)));

        accion("aceptar", conductor("uid-otro", 38), 1, "conductor")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("CUPO_RESERVADO"));
        accion("aceptar", conductor("uid-patricio", 43), 1, "conductor")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.uid").value("uid-patricio"));
    }

    @Test
    void confirmadoEnLaApiNoPasaALaBolsa() throws Exception {
        ServicioLince confirmado = linea(3, "TRANSFER", "RES-2", 37L, null, "CF");
        when(lince.servicio(3)).thenReturn(Optional.of(confirmado));
        when(lince.serviciosOficina(any(), any())).thenReturn(List.of(ex, gs, confirmado));

        accion("aceptar", conductor("uid-otro", 38), 3, "conductor")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("CUPO_TOMADO"));
        accion("aceptar", conductor("uid-carlos", 37), 3, "conductor").andExpect(status().isOk());
    }

    @Test
    void soloSeTomaElCupoDelRolPropio() throws Exception {
        accion("aceptar", guia("uid-alfredo", 35), 1, "conductor")
                .andExpect(status().isForbidden());
        accion("aceptar", admin(), 1, "conductor")
                .andExpect(status().isForbidden());
        // En un tour, el cupo de guía vive en la línea GS, no en la EX.
        accion("aceptar", guia("uid-alfredo", 35), 1, "guia")
                .andExpect(status().isNotFound());
        accion("aceptar", conductor("uid-carlos", 37), 1, "piloto")
                .andExpect(status().isBadRequest());
    }

    @Test
    void canceladoNoSeToma() throws Exception {
        ServicioLince cancelado = new ServicioLince(3, "TRANSFER", "2026-11-20", "08:30", "Hotel Centro Puerto Varas",
                "Volcán Osorno", "XX", null, null, new ServicioLince.Asignacion(null), new ServicioLince.Reserva("RES-2"));
        when(lince.servicio(3)).thenReturn(Optional.of(cancelado));

        accion("aceptar", guia("uid-alfredo", 35), 3, "guia")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("SERVICIO_CERRADO"));
    }

    @Test
    void elGuiaQueTomoElTransferPuedeHacerCheckIn() throws Exception {
        accion("aceptar", guia("uid-alfredo", 35), 3, "guia").andExpect(status().isOk());
        AHORA.set(ZonedDateTime.of(2026, 11, 20, 8, 0, 0, 0, SANTIAGO).toInstant());

        mvc.perform(post("/api/hitos").with(guia("uid-alfredo", 35)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"servicioId": 3, "tipo": "CHECK_IN", "lat": -41.3192, "lon": -72.9858,
                                 "precisionMetros": 8, "claveIdempotencia": "8e0f3c1a-6b1d-4c55-9a51-1d2b3c4d5e6f"}
                                """))
                .andExpect(status().isCreated());
        // Y otro guía no.
        mvc.perform(post("/api/hitos").with(guia("uid-otra", 36)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"servicioId": 3, "tipo": "CHECK_IN", "lat": -41.3192, "lon": -72.9858,
                                 "precisionMetros": 8, "claveIdempotencia": "8e0f3c1a-6b1d-4c55-9a51-1d2b3c4d5e70"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void noSeTomaOtroServicioQueChoqueDeHorario() throws Exception {
        accion("aceptar", conductor("uid-carlos", 37), 1, "conductor").andExpect(status().isOk());

        // El transfer 3 es el mismo día a la misma hora.
        accion("aceptar", conductor("uid-carlos", 37), 3, "conductor")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("TOPE_HORARIO"));

        // Al rechazar el primero, el horario queda libre.
        accion("rechazar", conductor("uid-carlos", 37), 1, "conductor").andExpect(status().isOk());
        accion("aceptar", conductor("uid-carlos", 37), 3, "conductor").andExpect(status().isOk());
    }

    @Test
    void sinLaApiNoSeLista() throws Exception {
        mvc.perform(get("/api/cupos?desde=2026-11-20&hasta=2026-11-01").with(admin()))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/cupos?desde=2026-11-01&hasta=2026-12-31").with(admin()))
                .andExpect(status().isBadRequest());
        verify(lince, never()).servicio(anyLong());
    }
}
