package cl.duoc.lince.backend.cupo;

import cl.duoc.lince.backend.comun.UsuarioActual;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/cupos")
@Tag(name = "Bolsa de servicios",
        description = "Cada servicio tiene un cupo de conductor y uno de guía. Quien lo tiene asignado tiene un plazo "
                + "para aceptarlo (plazoAceptarMinutos, con tope topeAceptarHoras antes del servicio); si lo rechaza "
                + "o se le vence, lo toma el primero de ese rol que lo acepte")
public class CupoController {

    private final CupoService servicio;

    public CupoController(CupoService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    @Operation(summary = "Cupos de la oficina entre dos fechas (AAAA-MM-DD, ambas incluidas, a lo más 45 días)",
            description = "Estado de cada cupo: LIBRE, RESERVADO (con su plazo), TOMADO o CERRADO.")
    List<CupoVista> listar(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return servicio.listar(desde, hasta);
    }

    @PostMapping("/aceptar")
    @PreAuthorize("hasAnyRole('CONDUCTOR', 'GUIA')")
    @Operation(summary = "Acepta el cupo de tu rol en un servicio",
            description = "409 CUPO_TOMADO si otra persona llegó antes, CUPO_RESERVADO si aún corre el plazo de quien "
                    + "lo tiene asignado, YA_RECHAZADO o SERVICIO_CERRADO. Aceptar dos veces lo mismo no es error.")
    CupoVista aceptar(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CupoSolicitud solicitud) {
        return servicio.aceptar(UsuarioActual.desde(jwt), solicitud);
    }

    @PostMapping("/rechazar")
    @PreAuthorize("hasAnyRole('CONDUCTOR', 'GUIA')")
    @Operation(summary = "Rechaza el cupo de tu rol en un servicio (definitivo); si era tuyo, vuelve a la bolsa")
    CupoVista rechazar(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CupoSolicitud solicitud) {
        return servicio.rechazar(UsuarioActual.desde(jwt), solicitud);
    }
}
