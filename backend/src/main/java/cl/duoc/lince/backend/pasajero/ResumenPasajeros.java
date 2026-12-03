package cl.duoc.lince.backend.pasajero;

/** Cuántos pasajeros hay cargados en una reserva, sin nombres: para el Panel. */
public record ResumenPasajeros(String referenciaReserva, int cargados) {}
