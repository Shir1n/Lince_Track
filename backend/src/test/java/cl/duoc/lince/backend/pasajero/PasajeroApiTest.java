package cl.duoc.lince.backend.pasajero;

import cl.duoc.lince.backend.asignacion.AsignacionesClient;
import cl.duoc.lince.backend.lince.LinceClient;
import cl.duoc.lince.backend.lince.ServicioLince;
import cl.duoc.lince.backend.necesidad.NecesidadRepository;
import cl.duoc.lince.backend.privacidad.PrivacidadService;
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
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pasajeros con H2 en memoria, la API de Southbound simulada y la hora fija: 20-11-2026 a las 08:00 en Santiago.
 *
 * Reserva "RES-1" (2 adultos y 1 niño, principal "Ana Pérez"): el 5001 (EX, transportista 37) y el 5002 (GS, guía 35)
 * son el tour de hoy; el 5005 es el traslado de vuelta, mañana.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:lince-pasajeros;DB_CLOSE_DELAY=-1")
class PasajeroApiTest {

    static final ZoneId SANTIAGO = ZoneId.of("America/Santiago");

    @TestConfiguration
    static class HoraFija {
        @Bean
        @Primary
        Clock relojDePrueba() {
            return Clock.fixed(ZonedDateTime.of(2026, 11, 20, 8, 0, 0, 0, SANTIAGO).toInstant(), SANTIAGO);
        }
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    PasajeroRepository pasajeros;

    @Autowired
    AsistenciaRepository asistencias;

    @Autowired
    NecesidadRepository necesidades;

    @Autowired
    PasajeroService servicioPasajeros;

    @Autowired
    PrivacidadService privacidad;

    @MockitoBean
    LinceClient lince;

    @MockitoBean
    AsignacionesClient asignaciones;

    @MockitoBean
    FuentePasajerosApi api;

    static final ServicioLince.Pax PAX = new ServicioLince.Pax(2, 1, 3);
    static final ServicioLince.Reserva RESERVA = new ServicioLince.Reserva("RES-1", "Ana Pérez");

    @BeforeEach
    void tour() {
        when(lince.servicio(5001)).thenReturn(Optional.of(new ServicioLince(5001, "EXCURSION", "2026-11-20", "12:00",
                "Hotel Centro", "Hotel Centro", "CF", null, new ServicioLince.Persona(37, "Conductor"),
                new ServicioLince.Asignacion("CF"), RESERVA, PAX)));
        when(lince.servicio(5002)).thenReturn(Optional.of(new ServicioLince(5002, "GUIDED_SERVICE", "2026-11-20",
                "12:00", "Hotel Centro", "Hotel Centro", "CF", new ServicioLince.Persona(35, "Guía"), null,
                new ServicioLince.Asignacion("CF"), RESERVA, PAX)));
        when(lince.servicio(5005)).thenReturn(Optional.of(new ServicioLince(5005, "TRANSFER", "2026-11-21", "09:00",
                "Hotel Centro", "Aeropuerto", "CF", null, new ServicioLince.Persona(37, "Conductor"),
                new ServicioLince.Asignacion("CF"), RESERVA, PAX)));
        when(lince.servicio(5009)).thenReturn(Optional.of(new ServicioLince(5009, "TRANSFER", "2026-11-10", "09:00",
                "Hotel Centro", "Aeropuerto", "CF", null, new ServicioLince.Persona(37, "Conductor"),
                new ServicioLince.Asignacion("CF"), new ServicioLince.Reserva("RES-9"), PAX)));
    }

    @AfterEach
    void limpiar() {
        asistencias.deleteAll();
        necesidades.deleteAll();
        pasajeros.deleteAll();
    }

    static RequestPostProcessor admin() {
        return jwt().jwt(j -> j.subject("uid-admin").claim("rol", "administrador"))
                .authorities(new SimpleGrantedAuthority("ROLE_ADMINISTRADOR"));
    }

    static RequestPostProcessor conductor(String uid, long transportistaId) {
        return jwt().jwt(j -> j.subject(uid).claim("rol", "conductor").claim("transportistaId", transportistaId))
                .authorities(new SimpleGrantedAuthority("ROLE_CONDUCTOR"));
    }

    static RequestPostProcessor guia() {
        return jwt().jwt(j -> j.subject("uid-guia").claim("rol", "guia").claim("guiaId", 35))
                .authorities(new SimpleGrantedAuthority("ROLE_GUIA"));
    }

    static String pasajero(String nombre, String tipo) {
        return """
                {"nombre": "%s", "tipo": "%s"}
                """.formatted(nombre, tipo);
    }

    long cargar(String nombre, String tipo) throws Exception {
        String cuerpo = mvc.perform(post("/api/servicios/5001/pasajeros").with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content(pasajero(nombre, tipo)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonMapper.builder().build().readTree(cuerpo).get("id").asLong();
    }

    @Test
    void coordinacionCargaYElConductorYElGuiaDelTourVenLaLista() throws Exception {
        mvc.perform(get("/api/servicios/5001/pasajeros").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fuente").value("COORDINACION"))
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.principal").value("Ana Pérez"))
                .andExpect(jsonPath("$.pasajeros", hasSize(0)));

        cargar("  Ana   Pérez ", "ADULTO");
        cargar("Tomás Pérez", "NINO");

        mvc.perform(get("/api/servicios/5002/pasajeros").with(guia()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pasajeros", hasSize(2)))
                .andExpect(jsonPath("$.pasajeros[0].nombre").value("Ana Pérez"))
                .andExpect(jsonPath("$.pasajeros[0].origen").value("COORDINACION"))
                .andExpect(jsonPath("$.pasajeros[1].tipo").value("NINO"))
                .andExpect(jsonPath("$.puedeMarcar").value(true));
        mvc.perform(get("/api/servicios/5001/pasajeros").with(conductor("uid-carlos", 37)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pasajeros", hasSize(2)));
        mvc.perform(get("/api/pasajeros/resumen").with(admin()))
                .andExpect(jsonPath("$[0].referenciaReserva").value("RES-1"))
                .andExpect(jsonPath("$[0].cargados").value(2));
        assertThat(pasajeros.findAll()).allMatch(p -> p.getVenceEl().equals(LocalDate.of(2026, 11, 23)));
    }

    @Test
    void noSePasaDeLoQueDiceLaReserva() throws Exception {
        cargar("Tomás", "NINO");
        mvc.perform(post("/api/servicios/5001/pasajeros").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content(pasajero("Otro niño", "NINO")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("SIN_CUPO"));
        cargar("Ana", "ADULTO");
        long beto = cargar("Beto", "ADULTO");
        mvc.perform(post("/api/servicios/5001/pasajeros").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content(pasajero("Cuarto", "ADULTO")))
                .andExpect(status().isConflict());
        // Cambiar a Beto a niño tampoco cabe.
        mvc.perform(put("/api/pasajeros/" + beto).with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content(pasajero("Beto", "NINO")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("SIN_CUPO"));
    }

    @Test
    void lasNecesidadesSeAsocianAlPasajeroYLoSiguenAlRenombrarloOBorrarlo() throws Exception {
        long ana = cargar("Ana", "ADULTO");
        mvc.perform(post("/api/servicios/5001/necesidades").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"pasajero": "x", "tipo": "ALERGIA", "detalle": "Maní", "pasajeroId": %d}
                                """.formatted(ana)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.pasajero").value("Ana"))
                .andExpect(jsonPath("$.pasajeroId").value(ana));
        mvc.perform(post("/api/servicios/5001/necesidades").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"pasajero": "Pasajero 3", "tipo": "IDIOMA", "detalle": "Solo inglés"}
                                """))
                .andExpect(status().isCreated());

        mvc.perform(put("/api/pasajeros/" + ana).with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre": "Ana María", "tipo": "ADULTO", "nota": " Viaja con coche "}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nota").value("Viaja con coche"))
                .andExpect(jsonPath("$.necesidades[0].pasajero").value("Ana María"));

        mvc.perform(get("/api/servicios/5001/pasajeros").with(conductor("uid-carlos", 37)))
                .andExpect(jsonPath("$.pasajeros[0].necesidades", hasSize(1)))
                .andExpect(jsonPath("$.pasajeros[0].necesidades[0].detalle").value("Maní"))
                .andExpect(jsonPath("$.sinPasajero", hasSize(1)));

        mvc.perform(delete("/api/pasajeros/" + ana).with(admin())).andExpect(status().isNoContent());
        assertThat(pasajeros.count()).isZero();
        assertThat(necesidades.findAll()).extracting(n -> n.getDetalle()).containsExactly("Solo inglés");
    }

    @Test
    void elConductorMarcaQuienSubioSoloElDiaDelServicio() throws Exception {
        long ana = cargar("Ana", "ADULTO");
        mvc.perform(put("/api/servicios/5001/pasajeros/" + ana + "/asistencia").with(conductor("uid-carlos", 37))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"subio\": true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pasajeros[0].subio").value(true));
        // El guía del mismo tour lo ve marcado; el traslado de mañana es otro tramo.
        mvc.perform(get("/api/servicios/5002/pasajeros").with(guia()))
                .andExpect(jsonPath("$.pasajeros[0].subio").value(true));
        mvc.perform(get("/api/servicios/5005/pasajeros").with(conductor("uid-carlos", 37)))
                .andExpect(jsonPath("$.pasajeros[0].subio").value(false))
                .andExpect(jsonPath("$.puedeMarcar").value(false));
        mvc.perform(put("/api/servicios/5005/pasajeros/" + ana + "/asistencia").with(conductor("uid-carlos", 37))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"subio\": true}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.error.code").value("FUERA_DE_FECHA"));
        mvc.perform(put("/api/servicios/5001/pasajeros/" + ana + "/asistencia").with(conductor("uid-otro", 99))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"subio\": false}"))
                .andExpect(status().isForbidden());

        // Al borrar sus datos, la asistencia queda pero sin quién la marcó.
        privacidad.borrar("uid-carlos");
        assertThat(asistencias.findAll()).singleElement().satisfies(a -> assertThat(a.getMarcadoPor()).isNull());

        mvc.perform(put("/api/servicios/5001/pasajeros/" + ana + "/asistencia").with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"subio\": false}"))
                .andExpect(jsonPath("$.pasajeros[0].subio").value(false));
        assertThat(asistencias.count()).isZero();
    }

    @Test
    void soloCoordinacionCargaYNadieAjenoVe() throws Exception {
        mvc.perform(post("/api/servicios/5001/pasajeros").with(conductor("uid-carlos", 37))
                        .contentType(MediaType.APPLICATION_JSON).content(pasajero("Ana", "ADULTO")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/servicios/5001/pasajeros").with(conductor("uid-otro", 99)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/pasajeros/resumen").with(guia())).andExpect(status().isForbidden());
        mvc.perform(get("/api/servicios/5001/pasajeros")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/servicios/5001/pasajeros").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content(pasajero(" ", "ADULTO")))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/servicios/5009/pasajeros").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content(pasajero("Tarde", "ADULTO")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.error.code").value("SERVICIO_PASADO"));
    }

    @Test
    void cuandoLaApiTraigaLaListaSeCopiaYNoSeEditaAMano() throws Exception {
        long aMano = cargar("Cargado antes", "ADULTO");
        when(api.de(any())).thenReturn(Optional.of(List.of(
                new PasajeroApi("p1", "Ana Pérez", TipoPasajero.ADULTO),
                new PasajeroApi("p2", "Tomás Pérez", TipoPasajero.NINO))));

        mvc.perform(get("/api/servicios/5001/pasajeros").with(admin()))
                .andExpect(jsonPath("$.fuente").value("API"))
                .andExpect(jsonPath("$.pasajeros", hasSize(2)))
                .andExpect(jsonPath("$.pasajeros[0].origen").value("API"));
        assertThat(pasajeros.findById(aMano)).isEmpty();

        // Una segunda lectura no duplica.
        mvc.perform(get("/api/servicios/5002/pasajeros").with(guia()))
                .andExpect(jsonPath("$.pasajeros", hasSize(2)));
        long ana = pasajeros.findAll().stream().filter(p -> "p1".equals(p.getIdExterno())).findFirst().orElseThrow()
                .getId();

        mvc.perform(post("/api/servicios/5001/pasajeros").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content(pasajero("Otro", "ADULTO")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("LISTA_DE_LA_API"));
        mvc.perform(delete("/api/pasajeros/" + ana).with(admin())).andExpect(status().isConflict());
        mvc.perform(put("/api/pasajeros/" + ana).with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre": "Ana Pérez", "tipo": "ADULTO", "nota": "Primera fila"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nota").value("Primera fila"));
    }

    @Test
    void borraLosVencidosConSusAsistencias() throws Exception {
        long ana = cargar("Ana", "ADULTO");
        mvc.perform(put("/api/servicios/5001/pasajeros/" + ana + "/asistencia").with(admin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"subio\": true}"));
        Pasajero p = pasajeros.findById(ana).orElseThrow();
        p.setVenceEl(LocalDate.of(2026, 11, 19));
        pasajeros.save(p);

        assertThat(servicioPasajeros.borrarVencidos()).isEqualTo(1);
        assertThat(pasajeros.count()).isZero();
        assertThat(asistencias.count()).isZero();
        assertThat(servicioPasajeros.borrarVencidos()).isZero();
    }
}
