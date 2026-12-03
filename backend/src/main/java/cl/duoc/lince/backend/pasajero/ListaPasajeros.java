package cl.duoc.lince.backend.pasajero;

import cl.duoc.lince.backend.necesidad.NecesidadRespuesta;

import java.util.List;

/**
 * Pasajeros de la reserva del servicio.
 *
 * @param fuente       {@code API} si la lista viene de Southbound; {@code COORDINACION} si se carga a mano
 * @param adultos      lo que dice la API en {@code pax} (0 si no viene)
 * @param principal    nombre del pasajero principal según la API, para sugerirlo al cargar
 * @param sinPasajero  necesidades registradas antes de que existiera la lista
 * @param puedeMarcar  si hoy es el día del servicio (solo entonces se marca quién subió)
 * @param ocultas      necesidades que atiende el guía y no se le envían al conductor (solo la cantidad)
 */
public record ListaPasajeros(String fuente, int adultos, int ninos, int total, String principal,
                             List<PasajeroRespuesta> pasajeros, List<NecesidadRespuesta> sinPasajero,
                             boolean puedeMarcar, int ocultas) {}
