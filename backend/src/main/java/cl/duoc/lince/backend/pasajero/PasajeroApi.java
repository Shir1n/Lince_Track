package cl.duoc.lince.backend.pasajero;

/** Un pasajero tal como lo entregaría la API de Southbound. */
public record PasajeroApi(String idExterno, String nombre, TipoPasajero tipo) {}
