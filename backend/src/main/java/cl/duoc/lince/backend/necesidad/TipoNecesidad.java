package cl.duoc.lince.backend.necesidad;

/**
 * Qué atención especial necesita un pasajero. La app muestra un ícono por tipo.
 *
 * Cada tipo dice si lo ve el conductor cuando el tour tiene guía: la comida y el idioma los atiende el guía, así que
 * el conductor no los recibe (minimización de datos de salud, Ley 21.719). Sin guía, el conductor los ve todos.
 */
public enum TipoNecesidad {
    /** Silla de ruedas, bastón, no puede subir escaleras, etc. */
    MOVILIDAD_REDUCIDA(true),
    /** Alergia a un alimento (maní, mariscos, gluten...). */
    ALERGIA(false),
    /** Dieta: vegetariano, celíaco, sin lactosa, etc. */
    ALIMENTACION(false),
    /** Habla un idioma distinto al del grupo. */
    IDIOMA(false),
    /** Condición que puede ser una emergencia: alergia a un medicamento o picadura, diabetes, epilepsia, etc. */
    SALUD(true),
    OTRO(true);

    private final boolean paraConductorConGuia;

    TipoNecesidad(boolean paraConductorConGuia) {
        this.paraConductorConGuia = paraConductorConGuia;
    }

    /** true si el conductor la necesita aunque el tour tenga guía (subir al vehículo, emergencias). */
    public boolean paraConductorConGuia() {
        return paraConductorConGuia;
    }
}
