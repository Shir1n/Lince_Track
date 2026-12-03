package cl.duoc.lince.backend.pasajero;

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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@Tag(name = "Pasajeros",
        description = "Lista de pasajeros de cada reserva y quién subió. La carga Coordinación mientras la API de "
                + "Southbound no la traiga; se borra unos días después del servicio (Ley 21.719)")
public class PasajeroController {

    private final PasajeroService servicio;

    public PasajeroController(PasajeroService servicio) {
        this.servicio = servicio;
    }

    @GetMapping("/api/servicios/{servicioId}/pasajeros")
    @Operation(summary = "Pasajeros de la reserva del servicio, con sus necesidades y si subieron "
            + "(administrador, o el conductor o guía que lo atiende)")
    ListaPasajeros listar(@AuthenticationPrincipal Jwt jwt, @PathVariable long servicioId) {
        return servicio.listar(UsuarioActual.desde(jwt), servicioId);
    }

    @PostMapping("/api/servicios/{servicioId}/pasajeros")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @Operation(summary = "Agrega un pasajero a la reserva (solo administrador; 409 SIN_CUPO si ya están todos)")
    PasajeroRespuesta crear(@AuthenticationPrincipal Jwt jwt, @PathVariable long servicioId,
                            @Valid @RequestBody PasajeroSolicitud solicitud) {
        return servicio.crear(UsuarioActual.desde(jwt), servicioId, solicitud);
    }

    @PutMapping("/api/pasajeros/{id}")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @Operation(summary = "Cambia nombre, tipo o nota de un pasajero (solo administrador)")
    PasajeroRespuesta actualizar(@PathVariable long id, @Valid @RequestBody PasajeroSolicitud solicitud) {
        return servicio.actualizar(id, solicitud);
    }

    @DeleteMapping("/api/pasajeros/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @Operation(summary = "Borra un pasajero con sus necesidades (solo administrador)")
    void eliminar(@PathVariable long id) {
        servicio.eliminar(id);
    }

    @PutMapping("/api/servicios/{servicioId}/pasajeros/{pasajeroId}/asistencia")
    @Operation(summary = "Marca si el pasajero subió (el día del servicio; quien lo atiende o el administrador)")
    ListaPasajeros asistencia(@AuthenticationPrincipal Jwt jwt, @PathVariable long servicioId,
                              @PathVariable long pasajeroId, @RequestBody AsistenciaSolicitud solicitud) {
        return servicio.marcarAsistencia(UsuarioActual.desde(jwt), servicioId, pasajeroId, solicitud.subio());
    }

    @GetMapping("/api/pasajeros/resumen")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @Operation(summary = "Cuántos pasajeros hay cargados por reserva, sin nombres (solo administrador)")
    List<ResumenPasajeros> resumen() {
        return servicio.resumen();
    }
}
