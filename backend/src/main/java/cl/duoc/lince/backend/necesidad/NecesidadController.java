package cl.duoc.lince.backend.necesidad;

import cl.duoc.lince.backend.comun.UsuarioActual;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@Tag(name = "Necesidades especiales",
        description = "Pasajeros con movilidad reducida, alergias, idioma u otra atención. Las registra Coordinación, "
                + "las ve quien atiende el servicio y se borran unos días después (datos sensibles, Ley 21.719)")
public class NecesidadController {

    private final NecesidadService servicio;

    public NecesidadController(NecesidadService servicio) {
        this.servicio = servicio;
    }

    @GetMapping("/api/servicios/{servicioId}/necesidades")
    @Operation(summary = "Necesidades vigentes de la reserva del servicio (administrador, o el conductor o guía que lo atiende)")
    List<NecesidadRespuesta> listar(@AuthenticationPrincipal Jwt jwt, @PathVariable long servicioId) {
        return servicio.listar(UsuarioActual.desde(jwt), servicioId);
    }

    @PostMapping("/api/servicios/{servicioId}/necesidades")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @Operation(summary = "Registra la necesidad de un pasajero en la reserva del servicio (solo administrador)")
    NecesidadRespuesta crear(@AuthenticationPrincipal Jwt jwt, @PathVariable long servicioId,
                             @Valid @RequestBody NecesidadSolicitud solicitud) {
        return servicio.crear(UsuarioActual.desde(jwt), servicioId, solicitud);
    }

    @DeleteMapping("/api/necesidades/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @Operation(summary = "Borra una necesidad (solo administrador)")
    void eliminar(@PathVariable long id) {
        servicio.eliminar(id);
    }

    @GetMapping("/api/necesidades/resumen")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @Operation(summary = "Reservas con necesidades vigentes, sin el detalle (solo administrador)")
    List<ResumenNecesidades> resumen() {
        return servicio.resumen();
    }
}
