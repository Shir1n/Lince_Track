package cl.duoc.lince.backend.asignacion;

import cl.duoc.lince.backend.comun.UsuarioActual;
import cl.duoc.lince.backend.lince.ServicioLince;

import java.util.Optional;

/**
 * Quién tiene un servicio, igual que en la app: el reemplazo de Coordinación manda; después, quien tomó el cupo en
 * la bolsa; si nadie lo tomó, la persona que trae la API. Sin Spring ni Firebase, para probarla sola.
 */
public final class ReglasDueno {

    private ReglasDueno() {
    }

    public static boolean esDueno(ServicioLince servicio, Optional<Reemplazo> reemplazo, UsuarioActual usuario) {
        return esDueno(servicio, reemplazo, Optional.empty(), usuario);
    }

    /** @param tomadoPor uid de quien aceptó el cupo del rol del usuario en la bolsa, si alguien lo aceptó */
    public static boolean esDueno(ServicioLince servicio, Optional<Reemplazo> reemplazo, Optional<String> tomadoPor,
                                  UsuarioActual usuario) {
        if (reemplazo.isPresent()) return reemplazo.get().uid().equals(usuario.uid());
        if (tomadoPor.isPresent()) return tomadoPor.get().equals(usuario.uid());
        return servicio.esDe(usuario.transportistaId(), usuario.guiaId());
    }

    public static boolean estaCerrado(ServicioLince servicio, Optional<Reemplazo> reemplazo) {
        return estaCerrado(servicio, reemplazo, Optional.empty());
    }

    /**
     * Con reemplazo o con el cupo tomado en la bolsa solo lo bloquea la cancelación del servicio (XX): el DL o CX de
     * la API es de la persona anterior, que suele ser justamente el motivo del cambio.
     */
    public static boolean estaCerrado(ServicioLince servicio, Optional<Reemplazo> reemplazo, Optional<String> tomadoPor) {
        return reemplazo.isPresent() || tomadoPor.isPresent()
                ? "XX".equals(servicio.estadoServicio())
                : servicio.estaCancelado();
    }
}
