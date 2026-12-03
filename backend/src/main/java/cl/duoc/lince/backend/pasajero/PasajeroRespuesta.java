package cl.duoc.lince.backend.pasajero;

import cl.duoc.lince.backend.necesidad.NecesidadRespuesta;

import java.util.List;

/**
 * Un pasajero con sus necesidades y si subió en el tramo del servicio consultado. {@code origen} es {@code API} o
 * {@code COORDINACION}; los de la API no se editan (salvo la nota).
 */
public record PasajeroRespuesta(long id, String nombre, TipoPasajero tipo, String nota, String origen, boolean subio,
                                List<NecesidadRespuesta> necesidades) {}
