package cl.duoc.lince.backend.informe;

import cl.duoc.lince.backend.asignacion.AsignacionesClient;
import cl.duoc.lince.backend.hito.HitoRepository;
import cl.duoc.lince.backend.hito.HitosDePrueba;
import cl.duoc.lince.backend.lince.LinceClient;
import cl.duoc.lince.backend.lince.ServicioLince;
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
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:lince-informes;DB_CLOSE_DELAY=-1")
class InformeApiTest {

    static final ZoneId SANTIAGO = ZoneId.of("America/Santiago");
    static final Instant AHORA = ZonedDateTime.of(2026, 11, 20, 14, 0, 0, 0, SANTIAGO).toInstant();

    @TestConfiguration
    static class HoraFija {
        @Bean
        @Primary
        Clock relojDePrueba() {
            return Clock.fixed(AHORA, SANTIAGO);
        }
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    InformeRepository informes;

    @Autowired
    HitoRepository hitos;

    @Autowired
    PrivacidadService privacidad;

    @MockitoBean
    LinceClient lince;

    @MockitoBean
    AsignacionesClient asignaciones;

    final JsonMapper json = JsonMapper.builder().build();

    ServicioLince servicioConductor;
    ServicioLince servicioGuia;

    @BeforeEach
    void preparar() {
        servicioConductor = new ServicioLince(
                6001L, "EX", "2026-11-20", "08:30", "Hotel Cabaña del Lago", "Saltos del Petrohué",
                "CF", null, new ServicioLince.Persona(37L, "Carlos Morales"),
                new ServicioLince.Asignacion("CF"), new ServicioLince.Reserva("RES-INF-1", "Ana Pérez"));
        servicioGuia = new ServicioLince(
                6002L, "GS", "2026-11-20", "08:30", "Hotel Cabaña del Lago", "Saltos del Petrohué",
                "CF", new ServicioLince.Persona(35L, "Alfredo Pizarro"), null,
                new ServicioLince.Asignacion("CF"), new ServicioLince.Reserva("RES-INF-1", "Ana Pérez"));

        when(lince.servicio(6001L)).thenReturn(Optional.of(servicioConductor));
        when(lince.servicio(6002L)).thenReturn(Optional.of(servicioGuia));
        when(asignaciones.de(anyLong())).thenReturn(Optional.empty());
        when(asignaciones.deCupoExtra(anyString())).thenReturn(Optional.empty());
    }

    @AfterEach
    void limpiar() {
        informes.deleteAll();
        hitos.deleteAll();
    }

    @Test
    void exigeCheckOutAntesDeRedactar() throws Exception {
        mvc.perform(get("/api/servicios/6001/informes").with(conductor("uid-carlos", 37L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.puedeRedactar").value(false))
                .andExpect(jsonPath("$.conductor").value(nullValue()));

        String body = json.writeValueAsString(new InformeSolicitud(
                ResultadoViaje.SIN_NOVEDADES, List.of(), "Todo tranquilo", null, "Carlos Morales"));
        mvc.perform(put("/api/servicios/6001/informes")
                        .with(conductor("uid-carlos", 37L))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("CHECKOUT_PENDIENTE"));
    }

    @Test
    void conductorYGuiaRedactanYVenElConsolidadoDeLaReserva() throws Exception {
        hitos.save(HitosDePrueba.checkOut("ck-c-1", "uid-carlos", 6001L, AHORA));
        hitos.save(HitosDePrueba.checkOut("ck-g-1", "uid-alfredo", 6002L, AHORA));

        // 1. Conductor redacta su informe
        String reqConductor = json.writeValueAsString(new InformeSolicitud(
                ResultadoViaje.CON_OBSERVACIONES,
                List.of(EtiquetaInforme.RETRASO_TRAFICO, EtiquetaInforme.CLIMA_ADVERSO),
                "Lluvia intensa en ruta 225, retraso de 15 min al llegar al salto.",
                "Revisar plumillas del parabrisas.",
                "Carlos Morales"));
        mvc.perform(put("/api/servicios/6001/informes")
                        .with(conductor("uid-carlos", 37L))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reqConductor))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.referenciaReserva").value("RES-INF-1"))
                .andExpect(jsonPath("$.puedeRedactar").value(false))
                .andExpect(jsonPath("$.conductor.resultado").value("CON_OBSERVACIONES"))
                .andExpect(jsonPath("$.conductor.etiquetas", hasSize(2)))
                .andExpect(jsonPath("$.guia").value(nullValue()));

        // 1b. El conductor ya no puede editar ni reenviar su informe
        mvc.perform(get("/api/servicios/6001/informes").with(conductor("uid-carlos", 37L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.puedeRedactar").value(false));

        mvc.perform(put("/api/servicios/6001/informes")
                        .with(conductor("uid-carlos", 37L))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reqConductor))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("INFORME_YA_ENVIADO"));

        // 2. Guía ve el informe del conductor y redacta el suyo sobre la misma reserva
        String reqGuia = json.writeValueAsString(new InformeSolicitud(
                ResultadoViaje.SIN_NOVEDADES,
                List.of(EtiquetaInforme.ASISTENCIA_PASAJERO),
                "Grupo muy participativo, se apoyó a pasajero mayor en sendero.",
                null,
                "Alfredo Pizarro"));
        mvc.perform(put("/api/servicios/6002/informes")
                        .with(guia("uid-alfredo", 35L))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reqGuia))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.puedeRedactar").value(false))
                .andExpect(jsonPath("$.conductor.autorNombre").value("Carlos Morales"))
                .andExpect(jsonPath("$.guia.autorNombre").value("Alfredo Pizarro"))
                .andExpect(jsonPath("$.guia.resultado").value("SIN_NOVEDADES"));

        // 3. Administrador ve ambos y el resumen de reservas
        mvc.perform(get("/api/servicios/6001/informes").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.puedeRedactar").value(false))
                .andExpect(jsonPath("$.conductor.sucesos").exists())
                .andExpect(jsonPath("$.guia.sucesos").exists());

        mvc.perform(get("/api/informes/resumen").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].referenciaReserva").value("RES-INF-1"))
                .andExpect(jsonPath("$[0].total").value(2))
                .andExpect(jsonPath("$[0].tieneConductor").value(true))
                .andExpect(jsonPath("$[0].tieneGuia").value(true));

        mvc.perform(get("/api/informes").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        mvc.perform(get("/api/informes").with(conductor("uid-carlos", 37L)))
                .andExpect(status().isForbidden());
    }

    @Test
    void usuarioAjenoYAdminNoPuedenRedactar() throws Exception {
        String body = json.writeValueAsString(new InformeSolicitud(
                ResultadoViaje.SIN_NOVEDADES, List.of(), "Texto", null, "Alguien"));

        mvc.perform(put("/api/servicios/6001/informes")
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden());

        mvc.perform(put("/api/servicios/6001/informes")
                        .with(conductor("uid-otro", 99L))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden());
    }

    @Test
    void privacidadAnonimizaAutorAlBorrarDatos() throws Exception {
        hitos.save(HitosDePrueba.checkOut("ck-c-priv", "uid-carlos", 6001L, AHORA));
        String body = json.writeValueAsString(new InformeSolicitud(
                ResultadoViaje.SIN_NOVEDADES, List.of(), "Viaje normal", null, "Carlos Morales"));
        mvc.perform(put("/api/servicios/6001/informes")
                        .with(conductor("uid-carlos", 37L))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());

        privacidad.borrar("uid-carlos");

        List<InformeViaje> guardados = informes.findByReferenciaReservaOrderByCreadoEnAsc("RES-INF-1");
        assertThat(guardados).hasSize(1);
        assertThat(guardados.get(0).getUid()).isEqualTo("anonimizado");
        assertThat(guardados.get(0).getAutorNombre()).isEmpty();
    }

    private RequestPostProcessor conductor(String uid, long transportistaId) {
        return jwt()
                .jwt(j -> j.subject(uid).claim("rol", "conductor").claim("transportistaId", transportistaId))
                .authorities(new SimpleGrantedAuthority("ROLE_CONDUCTOR"));
    }

    private RequestPostProcessor guia(String uid, long guiaId) {
        return jwt()
                .jwt(j -> j.subject(uid).claim("rol", "guia").claim("guiaId", guiaId))
                .authorities(new SimpleGrantedAuthority("ROLE_GUIA"));
    }

    private RequestPostProcessor admin() {
        return jwt()
                .jwt(j -> j.subject("uid-admin").claim("rol", "administrador"))
                .authorities(new SimpleGrantedAuthority("ROLE_ADMINISTRADOR"));
    }
}
