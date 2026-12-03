package cl.duoc.lince.backend.cupo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** Aceptar o rechazar un cupo: el servicio (línea de la API) y el rol de quien lo pide. */
public record CupoSolicitud(
        @Schema(example = "3272")
        @NotNull(message = "es obligatorio") Long servicioId,
        @Schema(example = "guia")
        @NotBlank(message = "es obligatorio")
        @Pattern(regexp = "conductor|guia", message = "debe ser conductor o guia") String rol
) {}
