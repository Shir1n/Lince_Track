package cl.duoc.lince.backend.informe;

/** Resumen compacto para el panel del administrador, sin incluir los textos redactados. */
public record ResumenInforme(
        String referenciaReserva,
        int total,
        boolean tieneConductor,
        boolean tieneGuia
) {}
