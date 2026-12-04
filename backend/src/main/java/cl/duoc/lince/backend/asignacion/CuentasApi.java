package cl.duoc.lince.backend.asignacion;

import java.util.Set;

/**
 * IDs de la API de Southbound que tienen una cuenta en la app (usuarios/{uid}.transportistaId y guiaId). Un cupo
 * asignado a alguien que no aparece aquí no lo puede aceptar nadie, así que no se reserva.
 */
public record CuentasApi(Set<Long> transportistas, Set<Long> guias) {

    public CuentasApi {
        transportistas = Set.copyOf(transportistas);
        guias = Set.copyOf(guias);
    }

    /** rol: "conductor" o "guia", como en los custom claims. */
    public boolean tieneCuenta(String rol, long idApi) {
        return "guia".equalsIgnoreCase(rol) ? guias.contains(idApi) : transportistas.contains(idApi);
    }
}
