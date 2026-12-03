package cl.duoc.lince.backend.lince;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Set;

/** Lo que el backend necesita de un servicio de la API de Southbound (el resto del JSON se ignora). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ServicioLince(
        long id,
        String tipo,
        String fecha,
        String horaPickup,
        String pickup,
        String dropoff,
        String estadoServicio,
        Persona guia,
        Persona transportista,
        Asignacion asignacion,
        Reserva reserva,
        Pax pax,
        String descripcion
) {

    /** Sin la descripción: para los tests y usos que no la necesitan. */
    public ServicioLince(long id, String tipo, String fecha, String horaPickup, String pickup, String dropoff,
                         String estadoServicio, Persona guia, Persona transportista, Asignacion asignacion,
                         Reserva reserva, Pax pax) {
        this(id, tipo, fecha, horaPickup, pickup, dropoff, estadoServicio, guia, transportista, asignacion, reserva,
                pax, null);
    }

    /** Sin la cantidad de pasajeros: para los tests y usos que no la necesitan. */
    public ServicioLince(long id, String tipo, String fecha, String horaPickup, String pickup, String dropoff,
                         String estadoServicio, Persona guia, Persona transportista, Asignacion asignacion,
                         Reserva reserva) {
        this(id, tipo, fecha, horaPickup, pickup, dropoff, estadoServicio, guia, transportista, asignacion, reserva,
                null, null);
    }

    /** Sin reserva: para los tests y usos que no la necesitan. */
    public ServicioLince(long id, String tipo, String fecha, String horaPickup, String pickup, String dropoff,
                         String estadoServicio, Persona guia, Persona transportista, Asignacion asignacion) {
        this(id, tipo, fecha, horaPickup, pickup, dropoff, estadoServicio, guia, transportista, asignacion, null, null,
                null);
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Persona(long id, String nombre) {}

    /**
     * Reserva a la que pertenece el servicio. Un tour con traslado propio son dos servicios (EX y GS) de la misma
     * reserva, así que la referencia une al conductor y al guía.
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Reserva(String referencia, String nombre) {
        public Reserva(String referencia) {
            this(referencia, null);
        }
    }

    /** Cuántos pasajeros trae la reserva. La API aún no trae la lista con sus nombres (solo el principal). */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Pax(int adultos, int ninos, int total) {}

    /**
     * Nombre del pasajero principal (BkgName), o null si no viene. La API le agrega el tamaño del grupo ("Oliveira
     * Helen x12"): se quita para proponerlo como nombre.
     */
    public String pasajeroPrincipal() {
        if (reserva == null || reserva.nombre() == null) return null;
        String nombre = reserva.nombre().trim().replaceAll("\\s+[xX]\\d+$", "").trim();
        return nombre.isEmpty() ? null : nombre;
    }

    /** Referencia de la reserva sin espacios, o null si la API no la trae. */
    public String referenciaReserva() {
        if (reserva == null || reserva.referencia() == null || reserva.referencia().isBlank()) return null;
        return reserva.referencia().trim();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Asignacion(String statusPL) {}

    /** statusPL que significan que la persona ya no tiene el servicio. */
    private static final Set<String> STATUS_PL_FUERA = Set.of("DL", "CX");

    public LocalDate fechaLocal() {
        return LocalDate.parse(fecha);
    }

    public LocalTime horaPickupLocal() {
        return LocalTime.parse(horaPickup);
    }

    public String statusPL() {
        return asignacion == null ? null : asignacion.statusPL();
    }

    /** Cancelado (XX) o la asignación fue eliminada o cancelada (DL, CX). */
    public boolean estaCancelado() {
        String statusPL = statusPL();
        // Set.of(...).contains(null) lanza NullPointerException: un servicio sin personal no trae statusPL.
        return "XX".equals(estadoServicio) || (statusPL != null && STATUS_PL_FUERA.contains(statusPL));
    }

    /** El servicio pertenece a esta persona según la API (por su ID de transportista o de guía). */
    public boolean esDe(Long transportistaId, Long guiaId) {
        return (transportistaId != null && transportista != null && transportista.id() == transportistaId)
                || (guiaId != null && guia != null && guia.id() == guiaId);
    }
}
