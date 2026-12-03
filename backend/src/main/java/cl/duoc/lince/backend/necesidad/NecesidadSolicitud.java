package cl.duoc.lince.backend.necesidad;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record NecesidadSolicitud(
        @Schema(example = "Pasajero 2")
        @NotBlank(message = "es obligatorio")
        @Size(max = 80, message = "debe tener a lo más 80 caracteres") String pasajero,
        @Schema(example = "ALERGIA")
        @NotNull(message = "es obligatorio") TipoNecesidad tipo,
        @Schema(example = "Alérgico al maní: no ofrecer snacks con frutos secos")
        @NotBlank(message = "es obligatorio")
        @Size(max = 200, message = "debe tener a lo más 200 caracteres") String detalle,
        @Schema(description = "Pasajero de la lista al que pertenece (opcional); si viene, manda su nombre")
        Long pasajeroId
) {
    public NecesidadSolicitud(String pasajero, TipoNecesidad tipo, String detalle) {
        this(pasajero, tipo, detalle, null);
    }
}
