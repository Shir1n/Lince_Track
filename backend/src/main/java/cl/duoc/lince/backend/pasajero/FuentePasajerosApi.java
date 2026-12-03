package cl.duoc.lince.backend.pasajero;

import cl.duoc.lince.backend.lince.ServicioLince;

import java.util.List;
import java.util.Optional;

/**
 * La lista de pasajeros que entregaría la API de Southbound. Hoy no la trae (solo {@code pax} y el nombre del
 * principal), así que {@link SinListaEnApi} responde vacío y Coordinación la carga a mano. El día que la API la
 * entregue basta con otra implementación: el backend copia esa lista y deja de permitir cambios a mano.
 */
public interface FuentePasajerosApi {

    /** Vacío si la API no trae la lista de esa reserva. */
    Optional<List<PasajeroApi>> de(ServicioLince servicio);
}
