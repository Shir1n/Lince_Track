package cl.duoc.lince.backend.pasajero;

import cl.duoc.lince.backend.lince.ServicioLince;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/** La API todavía no trae la lista de pasajeros. */
@Component
class SinListaEnApi implements FuentePasajerosApi {

    @Override
    public Optional<List<PasajeroApi>> de(ServicioLince servicio) {
        return Optional.empty();
    }
}
