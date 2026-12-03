package cl.duoc.lince.backend.informe;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record InformeSolicitud(
        @NotNull(message = "Indica el resultado general del viaje.")
        ResultadoViaje resultado,
        List<EtiquetaInforme> etiquetas,
        @NotBlank(message = "Redacta los sucesos del viaje.")
        @Size(max = ReglasInforme.MAX_SUCESOS, message = "El relato no puede superar los 1000 caracteres.")
        String sucesos,
        @Size(max = ReglasInforme.MAX_OBSERVACIONES, message = "Las observaciones no pueden superar los 500 caracteres.")
        String observaciones,
        @Size(max = ReglasInforme.MAX_AUTOR)
        String autorNombre
) {}
