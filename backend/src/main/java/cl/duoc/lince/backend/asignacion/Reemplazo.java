package cl.duoc.lince.backend.asignacion;

import java.time.Instant;

/**
 * Documento asignaciones/{cupoId} de Firestore: el administrador envió a otra persona al servicio.
 * Lo escribe la app (AsignacionRepository) y manda sobre la persona que trae la API de Southbound.
 * El id del documento es el del cupo: el del servicio, o con sufijo "-G"/"-C" si es el cupo del otro rol de una
 * línea sin compañera (ver ReglasCupo).
 *
 * @param uid        cuenta de Firebase que recibió el servicio
 * @param rol        "conductor" o "guia"
 * @param fecha      fecha del servicio (AAAA-MM-DD)
 * @param asignadoEn cuándo se creó (null en documentos antiguos): desde ahí corre su plazo para aceptar
 */
public record Reemplazo(long servicioId, String uid, String rol, String fecha, Instant asignadoEn) {

    public Reemplazo(long servicioId, String uid, String rol, String fecha) {
        this(servicioId, uid, rol, fecha, null);
    }
}
