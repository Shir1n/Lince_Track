package cl.duoc.lince.backend.informe;

import cl.duoc.lince.backend.comun.UsuarioActual;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@Tag(name = "Informes",
        description = "Informe final post-viaje compartido por reserva: el conductor y el guía redactan sus sucesos "
                + "tras el check-out y Coordinación revisa el consolidado.")
public class InformeController {

    private final InformeService servicio;

    public InformeController(InformeService servicio) {
        this.servicio = servicio;
    }

    @GetMapping("/api/servicios/{servicioId}/informes")
    @Operation(summary = "Informe consolidado del viaje (conductor y guía) para la reserva del servicio")
    InformesServicioRespuesta listar(@AuthenticationPrincipal Jwt jwt, @PathVariable long servicioId) {
        return servicio.listar(UsuarioActual.desde(jwt), servicioId);
    }

    @PutMapping("/api/servicios/{servicioId}/informes")
    @Operation(summary = "Crea o actualiza el informe del rol autenticado (requiere check-out previo)")
    InformesServicioRespuesta guardar(@AuthenticationPrincipal Jwt jwt, @PathVariable long servicioId,
                                      @Valid @RequestBody InformeSolicitud solicitud) {
        return servicio.guardar(UsuarioActual.desde(jwt), servicioId, solicitud);
    }

    @GetMapping("/api/informes")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @Operation(summary = "Todos los informes post-viaje ordenados del más reciente al más antiguo (solo administrador)")
    List<InformeRespuesta> listarTodos() {
        return servicio.listarTodos();
    }

    @GetMapping("/api/informes/resumen")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @Operation(summary = "Cantidad de informes cargados por reserva (solo administrador, sin los textos)")
    List<ResumenInforme> resumen() {
        return servicio.resumen();
    }
}
