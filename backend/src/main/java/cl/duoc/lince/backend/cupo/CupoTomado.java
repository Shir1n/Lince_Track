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
 * Quien aceptó un cupo. La restricción única (servicio, rol) hace que, si dos personas aceptan a la vez, solo una
 * quede: el primero que llega gana.
 */
@Entity
@Table(name = "cupos_tomados",
        uniqueConstraints = @UniqueConstraint(name = "uk_cupo_tomado", columnNames = {"servicioId", "rol"}))
public class CupoTomado {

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

    @Column(nullable = false, length = 120)
    private String nombre;

    @Column(nullable = false)
    private Instant tomadoEn;

    protected CupoTomado() {
    }

    public CupoTomado(long servicioId, RolCupo rol, String uid, String nombre, Instant tomadoEn) {
        this.servicioId = servicioId;
        this.rol = rol;
        this.uid = uid;
        this.nombre = nombre;
        this.tomadoEn = tomadoEn;
    }

    public Long getId() {
        return id;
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

    public String getNombre() {
        return nombre;
    }

    public Instant getTomadoEn() {
        return tomadoEn;
    }
}
