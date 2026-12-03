package cl.duoc.lince.backend.necesidad;

import cl.duoc.lince.backend.asignacion.ReglasDueno;
import cl.duoc.lince.backend.asignacion.Reemplazo;
import cl.duoc.lince.backend.comun.UsuarioActual;
import cl.duoc.lince.backend.lince.ServicioLince;

import java.time.LocalDate;
import java.util.Optional;

/** Quién ve las necesidades especiales y cuánto duran. Sin Spring, para probarla sola. */
public final class ReglasNecesidad {

    private ReglasNecesidad() {
    }

    /**
     * Coordinación ve todas. Un conductor o guía, solo las del servicio que atiende hoy: si se lo reasignaron a otra
     * persona o el servicio se canceló, ya no (minimización de datos sensibles).
     */
    public static boolean puedeVer(UsuarioActual usuario, ServicioLince servicio, Optional<Reemplazo> reemplazo) {
        return puedeVer(usuario, servicio, reemplazo, Optional.empty());
    }

    /** @param tomadoPor quien aceptó en la bolsa el cupo del rol del usuario, si alguien lo aceptó */
    public static boolean puedeVer(UsuarioActual usuario, ServicioLince servicio, Optional<Reemplazo> reemplazo,
                                   Optional<String> tomadoPor) {
        if (usuario.esAdministrador()) return true;
        return ReglasDueno.esDueno(servicio, reemplazo, tomadoPor, usuario)
                && !ReglasDueno.estaCerrado(servicio, reemplazo, tomadoPor);
    }

    /** Último día en que se muestra: la fecha del servicio más los días de retención. */
    public static LocalDate venceEl(LocalDate fechaServicio, int diasRetencion) {
        return fechaServicio.plusDays(Math.max(0, diasRetencion));
    }

    /** Vigente hasta el final del día en que vence. */
    public static boolean vigente(LocalDate venceEl, LocalDate hoy) {
        return !hoy.isAfter(venceEl);
    }

    /** Quita espacios de los extremos y junta los repetidos (lo que escribe Coordinación a mano). */
    public static String limpiar(String texto) {
        return texto == null ? "" : texto.trim().replaceAll("\\s+", " ");
    }
}
