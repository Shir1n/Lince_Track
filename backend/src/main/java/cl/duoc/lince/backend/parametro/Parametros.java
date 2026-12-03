package cl.duoc.lince.backend.parametro;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * Reglas que coordinación puede cambiar sin tocar código. Hay una sola fila (id 1); la primera vez se crea con
 * los valores de application.yml (lince.reglas).
 */
@Entity
@Table(name = "parametros")
public class Parametros {

    public static final long ID_UNICO = 1L;

    @Id
    private Long id = ID_UNICO;

    /** El check-in vale si se hace a más tardar estos minutos antes del pickup. */
    @Column(nullable = false)
    private int anticipacionMinutos;

    /** Sobre esta precisión (metros) el GPS se considera impreciso. */
    @Column(nullable = false)
    private int precisionMaximaMetros;

    /** Radio con que se crean las geocercas nuevas (las existentes conservan el suyo). */
    @Column(nullable = false)
    private int radioPorDefectoMetros;

    /** Un día se puede bloquear solo con esta anticipación. */
    @Column(nullable = false)
    private int diasAnticipacionBloqueo;

    /**
     * Minutos que tiene quien recibe un servicio asignado para aceptarlo antes de que pase a la bolsa. Puede ser
     * null en una base creada antes de la bolsa: ParametrosService lo completa con el valor de application.yml.
     */
    private Integer plazoAceptarMinutos;

    /** El plazo para aceptar vence a más tardar estas horas antes del servicio. */
    private Integer topeAceptarHoras;

    private Instant actualizadoEn;

    /** uid de Firebase de quien hizo el último cambio. */
    private String actualizadoPor;

    protected Parametros() {
    }

    public Parametros(int anticipacionMinutos, int precisionMaximaMetros, int radioPorDefectoMetros,
                      int diasAnticipacionBloqueo) {
        this.anticipacionMinutos = anticipacionMinutos;
        this.precisionMaximaMetros = precisionMaximaMetros;
        this.radioPorDefectoMetros = radioPorDefectoMetros;
        this.diasAnticipacionBloqueo = diasAnticipacionBloqueo;
    }

    public Parametros(int anticipacionMinutos, int precisionMaximaMetros, int radioPorDefectoMetros,
                      int diasAnticipacionBloqueo, int plazoAceptarMinutos, int topeAceptarHoras) {
        this(anticipacionMinutos, precisionMaximaMetros, radioPorDefectoMetros, diasAnticipacionBloqueo);
        this.plazoAceptarMinutos = plazoAceptarMinutos;
        this.topeAceptarHoras = topeAceptarHoras;
    }

    /** Completa los valores que faltan en una fila antigua. Devuelve true si cambió algo. */
    boolean completar(int plazoAceptarMinutos, int topeAceptarHoras) {
        boolean cambio = false;
        if (this.plazoAceptarMinutos == null) {
            this.plazoAceptarMinutos = plazoAceptarMinutos;
            cambio = true;
        }
        if (this.topeAceptarHoras == null) {
            this.topeAceptarHoras = topeAceptarHoras;
            cambio = true;
        }
        return cambio;
    }

    void actualizar(ParametrosSolicitud s, String uid, Instant cuando) {
        this.anticipacionMinutos = s.anticipacionMinutos();
        this.precisionMaximaMetros = s.precisionMaximaMetros();
        this.radioPorDefectoMetros = s.radioPorDefectoMetros();
        this.diasAnticipacionBloqueo = s.diasAnticipacionBloqueo();
        // Opcionales: la app antigua no los manda y se conservan.
        if (s.plazoAceptarMinutos() != null) this.plazoAceptarMinutos = s.plazoAceptarMinutos();
        if (s.topeAceptarHoras() != null) this.topeAceptarHoras = s.topeAceptarHoras();
        this.actualizadoPor = uid;
        this.actualizadoEn = cuando;
    }

    public Long getId() {
        return id;
    }

    public int getAnticipacionMinutos() {
        return anticipacionMinutos;
    }

    public int getPrecisionMaximaMetros() {
        return precisionMaximaMetros;
    }

    public int getRadioPorDefectoMetros() {
        return radioPorDefectoMetros;
    }

    public int getDiasAnticipacionBloqueo() {
        return diasAnticipacionBloqueo;
    }

    public int getPlazoAceptarMinutos() {
        return plazoAceptarMinutos == null ? 0 : plazoAceptarMinutos;
    }

    public int getTopeAceptarHoras() {
        return topeAceptarHoras == null ? 0 : topeAceptarHoras;
    }

    public Instant getActualizadoEn() {
        return actualizadoEn;
    }

    public String getActualizadoPor() {
        return actualizadoPor;
    }
}
