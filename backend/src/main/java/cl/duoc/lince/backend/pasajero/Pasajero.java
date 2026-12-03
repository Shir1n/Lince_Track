package cl.duoc.lince.backend.pasajero;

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
 * Un pasajero de una reserva. La API de Southbound por ahora solo trae cuántos son y el nombre del principal, así que
 * Coordinación carga la lista aquí. Cuando la API traiga la lista, sus pasajeros se copian con {@code idExterno} y ya
 * no se editan a mano (ver {@link FuentePasajerosApi}).
 *
 * Como las necesidades, se guarda por reserva (el conductor y el guía de un tour ven la misma lista) y se borra unos
 * días después del último servicio de la reserva (Ley 21.719).
 */
@Entity
@Table(name = "pasajeros", indexes = {
        @Index(name = "ix_pasajero_referencia", columnList = "referenciaReserva"),
        @Index(name = "ix_pasajero_vence", columnList = "venceEl")
})
public class Pasajero {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 40)
    private String referenciaReserva;

    /** Servicio desde el que se cargó. */
    @Column(nullable = false)
    private Long servicioId;

    @Column(nullable = false, length = 80)
    private String nombre;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private TipoPasajero tipo;

    /** Algo corto para quien atiende ("viene con coche de guagua"). Lo de salud va en las necesidades. */
    @Column(length = 200)
    private String nota;

    /** Id del pasajero en la API de Southbound, si vino de ahí. */
    @Column(length = 60)
    private String idExterno;

    @Column(nullable = false)
    private LocalDate venceEl;

    @Column(nullable = false)
    private String creadoPor;

    @Column(nullable = false)
    private Instant creadoEn;

    protected Pasajero() {
    }

    public Pasajero(String referenciaReserva, long servicioId, String nombre, TipoPasajero tipo, String nota,
                    String idExterno, LocalDate venceEl, String creadoPor, Instant creadoEn) {
        this.referenciaReserva = referenciaReserva;
        this.servicioId = servicioId;
        this.nombre = nombre;
        this.tipo = tipo;
        this.nota = nota;
        this.idExterno = idExterno;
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

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public TipoPasajero getTipo() {
        return tipo;
    }

    public void setTipo(TipoPasajero tipo) {
        this.tipo = tipo;
    }

    public String getNota() {
        return nota;
    }

    public void setNota(String nota) {
        this.nota = nota;
    }

    public String getIdExterno() {
        return idExterno;
    }

    public boolean esDeLaApi() {
        return idExterno != null;
    }

    public LocalDate getVenceEl() {
        return venceEl;
    }

    public void setVenceEl(LocalDate venceEl) {
        this.venceEl = venceEl;
    }

    public String getCreadoPor() {
        return creadoPor;
    }

    public Instant getCreadoEn() {
        return creadoEn;
    }
}
