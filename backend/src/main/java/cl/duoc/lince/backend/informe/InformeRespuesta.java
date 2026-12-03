package cl.duoc.lince.backend.informe;

import cl.duoc.lince.backend.cupo.RolCupo;

import java.time.Instant;
import java.util.List;

public record InformeRespuesta(
        long id,
        String referenciaReserva,
        long servicioId,
        RolCupo rol,
        String autorNombre,
        ResultadoViaje resultado,
        List<EtiquetaInforme> etiquetas,
        String sucesos,
        String observaciones,
        Instant creadoEn,
        Instant actualizadoEn
) {
    public static InformeRespuesta de(InformeViaje i) {
        return new InformeRespuesta(
                i.getId(),
                i.getReferenciaReserva(),
                i.getServicioId(),
                i.getRol(),
                i.getAutorNombre(),
                i.getResultado(),
                i.listaEtiquetas(),
                i.getSucesos(),
                i.getObservaciones(),
                i.getCreadoEn(),
                i.getActualizadoEn()
        );
    }
}
