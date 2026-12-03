package cl.duoc.lince.backend.necesidad;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Atención especial de un pasajero (movilidad reducida, alergia, idioma...). La API de Southbound no trae la lista
 * de pasajeros, así que Coordinación la registra aquí.
 *
 * Se guarda por referencia de la reserva y no por servicio: el conductor (EX) y el guía (GS) de un mismo tour son
 * dos servicios de la misma reserva y los dos deben verla. Puede ser un dato de salud (dato sensible, Ley 21.719):
 * vence unos días después del servicio y se borra (ver {@link NecesidadService#borrarVencidas()}).
 */
@Entity
@Table(name = "necesidades_pasajero", indexes = {
        @Index(name = "ix_necesidad_referencia", columnList = "referenciaReserva"),
        @Index(name = "ix_necesidad_vence", columnList = "venceEl")
})
public class NecesidadPasajero {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 40)
    private String referenciaReserva;

    /** Servicio desde el que Coordinación la registró. */
    @Column(nullable = false)
    private Long servicioId;

    /** Nombre o una descripción ("Pasajero 2"): la API solo trae el nombre del pasajero principal. */
    @Column(nullable = false, length = 80)
    private String pasajero;

    /** Pasajero de la lista ({@code pasajeros}) al que pertenece; null en las registradas antes de la lista. */
    private Long pasajeroId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TipoNecesidad tipo;

    @Column(nullable = false, length = 200)
    private String detalle;

    /** Último día en que se muestra; después se borra. */
    @Column(nullable = false)
    private LocalDate venceEl;

    /** uid de quien la registró (un administrador). No se envía a la app. */
    @Column(nullable = false)
    private String creadoPor;

    @Column(nullable = false)
    private Instant creadoEn;

    protected NecesidadPasajero() {
    }

    public NecesidadPasajero(String referenciaReserva, long servicioId, String pasajero, TipoNecesidad tipo,
                             String detalle, LocalDate venceEl, String creadoPor, Instant creadoEn) {
        this.referenciaReserva = referenciaReserva;
        this.servicioId = servicioId;
        this.pasajero = pasajero;
        this.tipo = tipo;
        this.detalle = detalle;
        this.venceEl = venceEl;
        this.creadoPor = creadoPor;
        this.creadoEn = creadoEn;
    }

    public Long getId() {
        return id;
    }

    public String getReferenciaReserva() {
        return referenciaReserva;
    }

    public Long getServicioId() {
        return servicioId;
    }

    public String getPasajero() {
        return pasajero;
    }

    public void setPasajero(String pasajero) {
        this.pasajero = pasajero;
    }

    public Long getPasajeroId() {
        return pasajeroId;
    }

    public void setPasajeroId(Long pasajeroId) {
        this.pasajeroId = pasajeroId;
    }

    public TipoNecesidad getTipo() {
        return tipo;
    }

    public String getDetalle() {
        return detalle;
    }

    public LocalDate getVenceEl() {
        return venceEl;
    }

    public String getCreadoPor() {
        return creadoPor;
    }

    public Instant getCreadoEn() {
        return creadoEn;
    }
}
