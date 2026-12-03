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
 * Desde cuándo corre el plazo de quien tiene asignado un cupo. Las asignaciones de la API de Southbound no traen la
 * hora en que se hicieron (o traen una antigua), así que cuenta desde la primera vez que el backend la vio. Para un
 * reemplazo de Coordinación cuenta desde que se creó.
 *
 * @see ReglasCupo#plazo
 */
@Entity
@Table(name = "cupos_plazos",
        uniqueConstraints = @UniqueConstraint(name = "uk_cupo_plazo", columnNames = {"servicioId", "rol", "asignadoA"}))
public class CupoPlazo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long servicioId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RolCupo rol;

    /** "api:37" (ID de la API) o "uid:..." (reemplazo de Coordinación). */
    @Column(nullable = false, length = 160)
    private String asignadoA;

    @Column(nullable = false)
    private Instant desde;

    /** true cuando ya se avisó que el plazo venció (una sola vez). */
    @Column(nullable = false)
    private boolean avisado;

    protected CupoPlazo() {
    }

    public CupoPlazo(long servicioId, RolCupo rol, String asignadoA, Instant desde) {
        this.servicioId = servicioId;
        this.rol = rol;
        this.asignadoA = asignadoA;
        this.desde = desde;
    }

    static String deApi(long idApi) {
        return "api:" + idApi;
    }

    static String deUid(String uid) {
        return "uid:" + uid;
    }

    public Long getServicioId() {
        return servicioId;
    }

    public RolCupo getRol() {
        return rol;
    }

    public String getAsignadoA() {
        return asignadoA;
    }

    public Instant getDesde() {
        return desde;
    }

    public boolean isAvisado() {
        return avisado;
    }

    void marcarAvisado() {
        this.avisado = true;
    }
}
