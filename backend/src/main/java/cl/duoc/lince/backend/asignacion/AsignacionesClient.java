package cl.duoc.lince.backend.asignacion;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Lectura de los reemplazos guardados en Firestore. Es una interfaz para reemplazarla en los tests. */
public interface AsignacionesClient {

    /** Reemplazo del servicio, si el administrador lo reasignó. */
    Optional<Reemplazo> de(long servicioId);

    /**
     * Reemplazo del cupo extra de una línea sin compañera ("3272-G": el guía de un transfer solo). El cupo del
     * tipo de la línea se lee con {@link #de(long)}.
     */
    Optional<Reemplazo> deCupoExtra(String cupoId);

    /** Todos los reemplazos de servicios entre esas fechas (ambas incluidas), para la bolsa. */
    List<Reemplazo> entre(LocalDate desde, LocalDate hasta);

    /** Servicios de esa fecha que se le reasignaron a esta cuenta. */
    List<Reemplazo> recibidos(String uid, LocalDate fecha);

    /**
     * Quiénes de la API tienen cuenta en la app. Vacío si no se puede saber (sin Firebase o si falla la lectura):
     * entonces todos cuentan como si la tuvieran y la bolsa funciona como antes.
     */
    default Optional<CuentasApi> cuentas() {
        return Optional.empty();
    }

    /** false si el backend corre sin credenciales de Firebase y no puede ver los reemplazos. */
    boolean activo();
}
