package cl.duoc.lince.backend.necesidad;

import java.time.LocalDate;

/** Lo que recibe la app: sin el uid de quien la registró ni la fecha de creación. */
public record NecesidadRespuesta(long id, String pasajero, TipoNecesidad tipo, String detalle, LocalDate venceEl,
                                 Long pasajeroId) {

    public static NecesidadRespuesta de(NecesidadPasajero n) {
        return new NecesidadRespuesta(n.getId(), n.getPasajero(), n.getTipo(), n.getDetalle(), n.getVenceEl(),
                n.getPasajeroId());
    }
}
