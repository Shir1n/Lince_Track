package cl.duoc.lince.backend.cupo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

/**
 * Alguien rechazó un cupo: es definitivo para esa persona. Si lo tenía asignado, el cupo pasa a la bolsa sin esperar
 * el plazo. Se guarda también su ID de la API, porque la asignación de Southbound viene por ese ID y no por uid.
 */
@Entity
@Table(name = "cupos_rechazos",
        uniqueConstraints = @UniqueConstraint(name = "uk_cupo_rechazo", columnNames = {"servicioId", "rol", "uid"}))
public class CupoRechazo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long servicioId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RolCupo rol;

    @Column(nullable = false)
    private String uid;

    /** transportistaId o guiaId de quien rechazó (null si su cuenta no está vinculada). */
    private Long idApi;

    @Column(nullable = false)
    private Instant rechazadoEn;

    protected CupoRechazo() {
    }

    public CupoRechazo(long servicioId, RolCupo rol, String uid, Long idApi, Instant rechazadoEn) {
        this.servicioId = servicioId;
        this.rol = rol;
        this.uid = uid;
        this.idApi = idApi;
        this.rechazadoEn = rechazadoEn;
    }

    public Long getServicioId() {
        return servicioId;
    }

    public RolCupo getRol() {
        return rol;
    }

    public String getUid() {
        return uid;
    }

    public Long getIdApi() {
        return idApi;
    }

    public Instant getRechazadoEn() {
        return rechazadoEn;
    }
}
