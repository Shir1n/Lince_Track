package cl.duoc.lince.backend.informe;

import cl.duoc.lince.backend.cupo.RolCupo;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;

/**
 * Aporte de un conductor o guía al informe final de un viaje.
 *
 * Ambos roles comparten la misma reserva (referenciaReserva), aunque en la API de Southbound tengan
 * servicioId distinto (EX/TR para conductor y GS para guía). Cada rol mantiene un registro único por reserva.
 */
@Entity
@Table(
        name = "informes_viaje",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_informe_reserva_rol",
                columnNames = {"referencia_reserva", "rol"}
        ),
        indexes = {
                @Index(name = "idx_informe_reserva", columnList = "referencia_reserva"),
                @Index(name = "idx_informe_uid", columnList = "uid")
        }
)
public class InformeViaje {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "referencia_reserva", nullable = false, length = 60)
    private String referenciaReserva;

    @Column(name = "servicio_id", nullable = false)
    private long servicioId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private RolCupo rol;

    @Column(nullable = false, length = 128)
    private String uid;

    @Column(name = "autor_nombre", nullable = false, length = 120)
    private String autorNombre;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private ResultadoViaje resultado;

    /** Etiquetas separadas por coma (ej. "RETRASO_TRAFICO,CLIMA_ADVERSO"). */
    @Column(nullable = false, length = 240)
    private String etiquetas = "";

    @Column(nullable = false, length = 1000)
    private String sucesos;

    @Column(length = 500)
    private String observaciones;

    @Column(name = "creado_en", nullable = false)
    private Instant creadoEn;

    @Column(name = "actualizado_en", nullable = false)
    private Instant actualizadoEn;

    protected InformeViaje() {}

    public InformeViaje(String referenciaReserva, long servicioId, RolCupo rol, String uid, String autorNombre,
                        ResultadoViaje resultado, List<EtiquetaInforme> etiquetas, String sucesos,
                        String observaciones, Instant ahora) {
        this.referenciaReserva = referenciaReserva;
        this.servicioId = servicioId;
        this.rol = rol;
        this.uid = uid;
        this.autorNombre = autorNombre;
        this.resultado = resultado;
        this.etiquetas = serializarEtiquetas(etiquetas);
        this.sucesos = sucesos;
        this.observaciones = observaciones;
        this.creadoEn = ahora;
        this.actualizadoEn = ahora;
    }

    public void actualizar(String autorNombre, ResultadoViaje resultado, List<EtiquetaInforme> etiquetas,
                           String sucesos, String observaciones, Instant ahora) {
        this.autorNombre = autorNombre;
        this.resultado = resultado;
        this.etiquetas = serializarEtiquetas(etiquetas);
        this.sucesos = sucesos;
        this.observaciones = observaciones;
        this.actualizadoEn = ahora;
    }

    public void anonimizar() {
        this.uid = "anonimizado";
        this.autorNombre = "";
    }

    public List<EtiquetaInforme> listaEtiquetas() {
        if (etiquetas == null || etiquetas.isBlank()) return List.of();
        return Arrays.stream(etiquetas.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(EtiquetaInforme::valueOf)
                .toList();
    }

    private static String serializarEtiquetas(List<EtiquetaInforme> lista) {
        if (lista == null || lista.isEmpty()) return "";
        return lista.stream().map(Enum::name).distinct().reduce((a, b) -> a + "," + b).orElse("");
    }

    public Long getId() { return id; }
    public String getReferenciaReserva() { return referenciaReserva; }
    public long getServicioId() { return servicioId; }
    public RolCupo getRol() { return rol; }
    public String getUid() { return uid; }
    public String getAutorNombre() { return autorNombre; }
    public ResultadoViaje getResultado() { return resultado; }
    public String getSucesos() { return sucesos; }
    public String getObservaciones() { return observaciones; }
    public Instant getCreadoEn() { return creadoEn; }
    public Instant getActualizadoEn() { return actualizadoEn; }
}
