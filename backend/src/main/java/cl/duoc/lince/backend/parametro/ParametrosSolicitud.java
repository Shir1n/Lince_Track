package cl.duoc.lince.backend.parametro;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Nuevos valores de las reglas. Los cuatro primeros son obligatorios; los de la bolsa, opcionales. */
public record ParametrosSolicitud(
        @NotNull(message = "es obligatoria")
        @Min(value = 0, message = "no puede ser negativa")
        @Max(value = 240, message = "debe ser de a lo más 240 minutos") Integer anticipacionMinutos,
        @NotNull(message = "es obligatoria")
        @Min(value = 5, message = "debe ser de al menos 5 m")
        @Max(value = 500, message = "debe ser de a lo más 500 m") Integer precisionMaximaMetros,
        @NotNull(message = "es obligatorio")
        @Min(value = 10, message = "debe ser de al menos 10 m")
        @Max(value = 5000, message = "debe ser de a lo más 5000 m") Integer radioPorDefectoMetros,
        @NotNull(message = "es obligatoria")
        @Min(value = 0, message = "no puede ser negativa")
        @Max(value = 60, message = "debe ser de a lo más 60 días") Integer diasAnticipacionBloqueo,
        // Opcionales: si no vienen, se conservan los actuales.
        @Min(value = 5, message = "debe ser de al menos 5 minutos")
        @Max(value = 2880, message = "debe ser de a lo más 2880 minutos (2 días)") Integer plazoAceptarMinutos,
        @Min(value = 0, message = "no puede ser negativo")
        @Max(value = 168, message = "debe ser de a lo más 168 horas (7 días)") Integer topeAceptarHoras
) {

    /** Sin los campos de la bolsa (como los manda la app antigua). */
    public ParametrosSolicitud(Integer anticipacionMinutos, Integer precisionMaximaMetros,
                               Integer radioPorDefectoMetros, Integer diasAnticipacionBloqueo) {
        this(anticipacionMinutos, precisionMaximaMetros, radioPorDefectoMetros, diasAnticipacionBloqueo, null, null);
    }
}
