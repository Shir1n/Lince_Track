package cl.duoc.lince.backend.informe;

/**
 * Vista consolidada del informe final de un viaje (ambos roles comparten la misma referenciaReserva).
 *
 * puedeRedactar es true solo para el conductor o guía asignado al servicio una vez que registró su check-out.
 */
public record InformesServicioRespuesta(
        String referenciaReserva,
        boolean puedeRedactar,
        InformeRespuesta conductor,
        InformeRespuesta guia
) {}
