package cl.duoc.lince.backend.necesidad;

/** Qué atención especial necesita un pasajero. La app muestra un ícono por tipo. */
public enum TipoNecesidad {
    /** Silla de ruedas, bastón, no puede subir escaleras, etc. */
    MOVILIDAD_REDUCIDA,
    /** Alergia a un alimento, medicamento, picadura, etc. */
    ALERGIA,
    /** Dieta: vegetariano, celíaco, sin lactosa, etc. */
    ALIMENTACION,
    /** Habla un idioma distinto al del grupo. */
    IDIOMA,
    OTRO
}
