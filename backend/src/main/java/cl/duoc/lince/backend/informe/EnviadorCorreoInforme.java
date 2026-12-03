package cl.duoc.lince.backend.informe;

/**
 * Envío opcional del informe post-viaje por correo electrónico a Operaciones de Southbound.
 * Si no está configurado (sin API key), no hace nada y nunca bloquea el guardado del informe.
 */
public interface EnviadorCorreoInforme {

    void notificarInforme(InformeViaje informe, String nombreServicio);
}
