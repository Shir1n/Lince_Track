package cl.duoc.lince.backend.necesidad;

import java.util.List;

/**
 * Para la lista del Panel: qué reservas tienen pasajeros con atención especial, sin el detalle (que se ve al abrir
 * el servicio).
 */
public record ResumenNecesidades(String referenciaReserva, int cantidad, List<TipoNecesidad> tipos) {}
