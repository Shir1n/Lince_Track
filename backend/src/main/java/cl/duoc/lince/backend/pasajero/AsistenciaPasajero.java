package cl.duoc.lince.backend.pasajero;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

/**
 * Un pasajero subió al vehículo en un tramo de la reserva. El tramo es la fecha y hora del pickup: el conductor (EX)
 * y el guía (GS) de un tour comparten la hora, así que lo que marca uno lo ve el otro.
 */
@Entity
@Table(name = "asistencias_pasajero", uniqueConstraints =
        @UniqueConstraint(name = "uk_asistencia_tramo", columnNames = {"pasajeroId", "tramo"}))
public class AsistenciaPasajero {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long pasajeroId;

    /** {@code AAAA-MM-DDTHH:mm} del pickup. */
    @Column(nullable = false, length = 20)
    private String tramo;

    /** uid de quien lo marcó; queda null si esa persona pidió borrar sus datos. */
    private String marcadoPor;

    @Column(nullable = false)
    private Instant marcadoEn;

    protected AsistenciaPasajero() {
    }

    public AsistenciaPasajero(long pasajeroId, String tramo, String marcadoPor, Instant marcadoEn) {
        this.pasajeroId = pasajeroId;
        this.tramo = tramo;
        this.marcadoPor = marcadoPor;
        this.marcadoEn = marcadoEn;
    }

    public Long getId() {
        return id;
    }

    public Long getPasajeroId() {
        return pasajeroId;
    }

    public String getTramo() {
        return tramo;
    }

    public String getMarcadoPor() {
        return marcadoPor;
    }

    public Instant getMarcadoEn() {
        return marcadoEn;
    }
}
