package cl.duoc.lince.backend.pasajero;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record PasajeroSolicitud(
        @Schema(example = "María González")
        @NotBlank(message = "es obligatorio")
        @Size(max = 80, message = "debe tener a lo más 80 caracteres") String nombre,
        @Schema(example = "ADULTO")
        @NotNull(message = "es obligatorio") TipoPasajero tipo,
        @Schema(example = "Viaja con coche de guagua")
        @Size(max = 200, message = "debe tener a lo más 200 caracteres") String nota
) {}
