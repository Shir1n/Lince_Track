package cl.duoc.lince.backend.necesidad;

import cl.duoc.lince.backend.asignacion.AsignacionesClient;
import cl.duoc.lince.backend.asignacion.Reemplazo;
import cl.duoc.lince.backend.lince.LinceClient;
import cl.duoc.lince.backend.lince.ServicioLince;
import org.junit.jupiter.api.AfterEach;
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

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Endpoints de necesidades especiales con H2 en memoria (base propia, para no mezclarse con ApiIntegracionTest), la
 * API de Southbound simulada y la hora fija: 20-11-2026 a las 08:00 en Santiago.
 *
 * Reserva "RES-1": el servicio 5001 (EX, transportista 37) y el 5002 (GS, guía 35) son el mismo tour.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:lince-necesidades;DB_CLOSE_DELAY=-1")
class NecesidadApiTest {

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
    NecesidadRepository repositorio;

    @Autowired
    NecesidadService servicioNecesidades;

    @MockitoBean
    LinceClient lince;

    @MockitoBean
    AsignacionesClient asignaciones;

    @AfterEach
    void limpiar() {
        repositorio.deleteAll();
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

    static ServicioLince excursion(long id, String fecha, String estado, String statusPL, String referencia) {
        return new ServicioLince(id, "EXCURSION", fecha, "12:00", "Hotel Centro", "Hotel Centro", estado,
                null, new ServicioLince.Persona(37, "Conductor"), new ServicioLince.Asignacion(statusPL),
                referencia == null ? null : new ServicioLince.Reserva(referencia));
    }

    static ServicioLince guiado(long id, String referencia) {
        return new ServicioLince(id, "GUIDED_SERVICE", "2026-11-20", "12:00", "Hotel Centro", "Hotel Centro", "CF",
                new ServicioLince.Persona(35, "Guía"), null, new ServicioLince.Asignacion("CF"),
                new ServicioLince.Reserva(referencia));
    }

    static String necesidad(String pasajero, String tipo, String detalle) {
        return """
                {"pasajero": "%s", "tipo": "%s", "detalle": "%s"}
                """.formatted(pasajero, tipo, detalle);
    }

    void elTourDeHoy() {
        when(lince.servicio(5001)).thenReturn(Optional.of(excursion(5001, "2026-11-20", "CF", "CF", "RES-1")));
        when(lince.servicio(5002)).thenReturn(Optional.of(guiado(5002, "RES-1")));
    }

    void registrar(long servicioId, String cuerpo) throws Exception {
        mvc.perform(post("/api/servicios/" + servicioId + "/necesidades").with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isCreated());
    }

    @Test
    void coordinacionRegistraYElConductorYElGuiaDelTourLaVen() throws Exception {
        elTourDeHoy();
        mvc.perform(post("/api/servicios/5001/necesidades").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content(necesidad("  Pasajero   2 ", "MOVILIDAD_REDUCIDA", "Usa silla de ruedas plegable")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.pasajero").value("Pasajero 2"))
                .andExpect(jsonPath("$.tipo").value("MOVILIDAD_REDUCIDA"))
                .andExpect(jsonPath("$.venceEl").value("2026-11-23"))
                // Sin el uid de quien la registró.
                .andExpect(jsonPath("$.creadoPor").doesNotExist());

        mvc.perform(get("/api/servicios/5001/necesidades").with(conductor("uid-carlos", 37)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].detalle").value("Usa silla de ruedas plegable"));
        // El guía la ve desde su propio servicio (GS) porque es la misma reserva.
        mvc.perform(get("/api/servicios/5002/necesidades").with(guia()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void otroConductorNoLasVeYNingunConductorRegistraNiBorra() throws Exception {
        elTourDeHoy();
        registrar(5001, necesidad("Pasajero 1", "ALERGIA", "Maní"));
        long id = repositorio.findAll().getFirst().getId();

        mvc.perform(get("/api/servicios/5001/necesidades").with(conductor("uid-otro", 99)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
        mvc.perform(post("/api/servicios/5001/necesidades").with(conductor("uid-carlos", 37))
                        .contentType(MediaType.APPLICATION_JSON).content(necesidad("P", "OTRO", "X")))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/necesidades/" + id).with(conductor("uid-carlos", 37)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/necesidades/resumen").with(guia()))
                .andExpect(status().isForbidden());
        assertThat(repositorio.count()).isEqualTo(1);
    }

    @Test
    void alConductorDeUnTourConGuiaNoLeLleganLaComidaNiElIdioma() throws Exception {
        elTourDeHoy();
        when(lince.serviciosOficina(java.time.LocalDate.of(2026, 11, 20), java.time.LocalDate.of(2026, 11, 20)))
                .thenReturn(java.util.List.of(excursion(5001, "2026-11-20", "CF", "CF", "RES-1"), guiado(5002, "RES-1")));
        registrar(5001, necesidad("Pasajero 1", "ALERGIA", "Maní"));
        registrar(5001, necesidad("Pasajero 2", "MOVILIDAD_REDUCIDA", "Bastón"));
        registrar(5001, necesidad("Pasajero 3", "SALUD", "Alergia a la penicilina"));
        registrar(5001, necesidad("Pasajero 4", "IDIOMA", "Solo inglés"));

        mvc.perform(get("/api/servicios/5001/necesidades").with(conductor("uid-carlos", 37)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].tipo").value("MOVILIDAD_REDUCIDA"))
                .andExpect(jsonPath("$[1].tipo").value("SALUD"));
        mvc.perform(get("/api/servicios/5002/necesidades").with(guia()))
                .andExpect(jsonPath("$", hasSize(4)));
        mvc.perform(get("/api/servicios/5001/necesidades").with(admin()))
                .andExpect(jsonPath("$", hasSize(4)));
        mvc.perform(get("/api/servicios/5001/pasajeros").with(conductor("uid-carlos", 37)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ocultas").value(2))
                .andExpect(jsonPath("$.sinPasajero", hasSize(2)));
    }

    @Test
    void sinTokenResponde401() throws Exception {
        mvc.perform(get("/api/servicios/5001/necesidades")).andExpect(status().isUnauthorized());
    }

    @Test
    void conElServicioCanceladoOReasignadoYaNoLasVe() throws Exception {
        when(lince.servicio(5003)).thenReturn(Optional.of(excursion(5003, "2026-11-20", "XX", "CF", "RES-3")));
        mvc.perform(get("/api/servicios/5003/necesidades").with(conductor("uid-carlos", 37)))
                .andExpect(status().isForbidden());

        when(lince.servicio(5004)).thenReturn(Optional.of(excursion(5004, "2026-11-20", "CF", "DL", "RES-4")));
        when(asignaciones.de(5004)).thenReturn(Optional.of(new Reemplazo(5004, "uid-patricio", "conductor", "2026-11-20")));
        mvc.perform(get("/api/servicios/5004/necesidades").with(conductor("uid-carlos", 37)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/servicios/5004/necesidades").with(conductor("uid-patricio", 43)))
                .andExpect(status().isOk());
    }

    @Test
    void validaElCuerpo() throws Exception {
        elTourDeHoy();
        mvc.perform(post("/api/servicios/5001/necesidades").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content(necesidad("Pasajero 1", "ALERGIA", "   ")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.error.details[0].field").value("detalle"));
        mvc.perform(post("/api/servicios/5001/necesidades").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content(necesidad("Pasajero 1", "TELEPATIA", "X")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        mvc.perform(post("/api/servicios/5001/necesidades").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content(necesidad("P".repeat(81), "OTRO", "X")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details[0].field").value("pasajero"));
        assertThat(repositorio.count()).isZero();
    }

    @Test
    void servicioInexistenteSinReservaOPasado() throws Exception {
        when(lince.servicio(404)).thenReturn(Optional.empty());
        mvc.perform(get("/api/servicios/404/necesidades").with(admin()))
                .andExpect(status().isNotFound());

        when(lince.servicio(5005)).thenReturn(Optional.of(excursion(5005, "2026-11-20", "CF", "CF", null)));
        mvc.perform(get("/api/servicios/5005/necesidades").with(conductor("uid-carlos", 37)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(post("/api/servicios/5005/necesidades").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content(necesidad("P", "OTRO", "X")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.error.code").value("SIN_RESERVA"));

        // 10-11 + 3 días = 13-11, antes de hoy (20-11).
        when(lince.servicio(5006)).thenReturn(Optional.of(excursion(5006, "2026-11-10", "CF", "CF", "RES-6")));
        mvc.perform(post("/api/servicios/5006/necesidades").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content(necesidad("P", "OTRO", "X")))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.error.code").value("SERVICIO_PASADO"));
    }

    @Test
    void unaReservaConVariosServiciosVenceDespuesDelUltimo() throws Exception {
        elTourDeHoy();
        when(lince.servicio(5007)).thenReturn(Optional.of(excursion(5007, "2026-11-25", "CF", "CF", "RES-1")));

        registrar(5001, necesidad("Pasajero 1", "ALERGIA", "Maní"));          // vence el 23-11
        registrar(5007, necesidad("Pasajero 2", "IDIOMA", "Solo portugués"));  // vence el 28-11 y extiende la anterior
        registrar(5001, necesidad("Pasajero 3", "ALIMENTACION", "Celíaco"));   // toma el 28-11 ya extendido

        assertThat(repositorio.findAll()).allMatch(n -> n.getVenceEl().equals(LocalDate.of(2026, 11, 28)));
    }

    @Test
    void lasVencidasNoSeMuestranYSeBorran() throws Exception {
        elTourDeHoy();
        repositorio.save(new NecesidadPasajero("RES-1", 5001, "Pasajero viejo", TipoNecesidad.OTRO, "Ya pasó",
                LocalDate.of(2026, 11, 19), "uid-admin", Instant.parse("2026-11-15T12:00:00Z")));
        repositorio.save(new NecesidadPasajero("RES-1", 5001, "Pasajero 1", TipoNecesidad.ALERGIA, "Maní",
                LocalDate.of(2026, 11, 20), "uid-admin", Instant.parse("2026-11-19T12:00:00Z")));

        mvc.perform(get("/api/servicios/5001/necesidades").with(conductor("uid-carlos", 37)))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].pasajero").value("Pasajero 1"));

        assertThat(servicioNecesidades.borrarVencidas()).isEqualTo(1);
        assertThat(repositorio.findAll()).extracting(NecesidadPasajero::getPasajero).containsExactly("Pasajero 1");
    }

    @Test
    void elResumenAgrupaPorReservaSinElDetalleYElAdministradorBorra() throws Exception {
        elTourDeHoy();
        when(lince.servicio(5008)).thenReturn(Optional.of(excursion(5008, "2026-11-21", "CF", "CF", "RES-8")));
        registrar(5001, necesidad("Pasajero 1", "IDIOMA", "Portugués"));
        registrar(5001, necesidad("Pasajero 2", "ALERGIA", "Maní"));
        registrar(5001, necesidad("Pasajero 3", "ALERGIA", "Mariscos"));
        registrar(5008, necesidad("Pasajero 1", "MOVILIDAD_REDUCIDA", "Bastón"));

        mvc.perform(get("/api/necesidades/resumen").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].referenciaReserva").value("RES-1"))
                .andExpect(jsonPath("$[0].cantidad").value(3))
                .andExpect(jsonPath("$[0].tipos", hasSize(2)))
                .andExpect(jsonPath("$[0].tipos[0]").value("ALERGIA"))
                .andExpect(jsonPath("$[0].tipos[1]").value("IDIOMA"))
                .andExpect(jsonPath("$[0].detalle").doesNotExist())
                .andExpect(jsonPath("$[1].referenciaReserva").value("RES-8"));

        long id = repositorio.findAll().getFirst().getId();
        mvc.perform(delete("/api/necesidades/" + id).with(admin())).andExpect(status().isNoContent());
        mvc.perform(delete("/api/necesidades/" + id).with(admin())).andExpect(status().isNotFound());
        assertThat(repositorio.count()).isEqualTo(3);
    }
}
