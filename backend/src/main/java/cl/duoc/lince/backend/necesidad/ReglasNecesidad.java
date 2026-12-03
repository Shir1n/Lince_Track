package cl.duoc.lince.backend.necesidad;

import cl.duoc.lince.backend.asignacion.ReglasDueno;
import cl.duoc.lince.backend.asignacion.Reemplazo;
import cl.duoc.lince.backend.comun.UsuarioActual;
import cl.duoc.lince.backend.cupo.ReglasCupo;
import cl.duoc.lince.backend.cupo.RolCupo;
import cl.duoc.lince.backend.lince.ServicioLince;

import java.time.LocalDate;
import java.util.List;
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

    /**
     * true si el tour tiene guía: la línea es el guiado, tiene una línea guiada compañera (mismo tour) o un guía tomó
     * su cupo de guía en la bolsa.
     */
    public static boolean tourConGuia(ServicioLince servicio, List<ServicioLince> delDia, boolean cupoGuiaTomado) {
        return ReglasCupo.rolNatural(servicio) == RolCupo.GUIA
                || cupoGuiaTomado
                || ReglasCupo.companero(servicio, delDia).isPresent();
    }

    /** Si a esta persona se le ocultan las necesidades que atiende el guía: solo al conductor de un tour con guía. */
    public static boolean soloLasDelConductor(UsuarioActual usuario, boolean tourConGuia) {
        return !usuario.esAdministrador() && RolCupo.desdeClaim(usuario.rol()) == RolCupo.CONDUCTOR && tourConGuia;
    }

    /** Si la ve quien tiene ese filtro. */
    public static boolean visible(TipoNecesidad tipo, boolean soloLasDelConductor) {
        return !soloLasDelConductor || tipo.paraConductorConGuia();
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
