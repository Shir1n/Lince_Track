package cl.duoc.lince.backend.cupo;

/** Cada servicio tiene un cupo de conductor (piloto) y uno de guía; ninguno es obligatorio. */
public enum RolCupo {
    CONDUCTOR("conductor", "-C"),
    GUIA("guia", "-G");

    private final String claim;
    private final String sufijo;

    RolCupo(String claim, String sufijo) {
        this.claim = claim;
        this.sufijo = sufijo;
    }

    /** Como se escribe en los custom claims y en Firestore ("conductor" o "guia"). */
    public String claim() {
        return claim;
    }

    /** Se agrega al id del servicio cuando el cupo no es el del tipo de la línea (ver ReglasCupo.cupoId). */
    String sufijo() {
        return sufijo;
    }

    /** El rol del token; null si es administrador o no es un rol con cupo. */
    public static RolCupo desdeClaim(String rol) {
        if (rol == null) return null;
        for (RolCupo r : values()) {
            if (r.claim.equalsIgnoreCase(rol.trim())) return r;
        }
        return null;
    }

    public RolCupo otro() {
        return this == CONDUCTOR ? GUIA : CONDUCTOR;
    }
}
