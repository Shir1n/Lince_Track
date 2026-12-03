package cl.duoc.lince.backend.cupo;

import cl.duoc.lince.backend.lince.ServicioLince;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.Locale;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Reglas de la bolsa de servicios, sin Spring ni Firebase (igual que ReglasBolsa en la app).
 *
 * Un tour con traslado propio son dos líneas de la API (EX con el transportista y GS con el guía, misma reserva y
 * horario cruzado): cada línea lleva el cupo de su rol. Una línea sola (un transfer sin guía, o un guiado sin
 * transporte) lleva los dos cupos; el que no es de su tipo se identifica con un sufijo ("3272-G").
 */
public final class ReglasCupo {

    private ReglasCupo() {
    }

    /** Duración estimada en minutos (la API solo trae la hora de pickup), la misma de la app. */
    static long duracionMinutos(String tipo) {
        if (tipo == null) return 60;
        return switch (tipo) {
            case "GUIDED_SERVICE" -> 180;
            case "EXCURSION" -> 240;
            default -> 60;
        };
    }

    /** "Excursión Chiloé (día completo)": ocupa el día, aunque la duración estimada de su tipo sea menor. */
    static boolean diaCompleto(ServicioLince s) {
        if (s.descripcion() == null) return false;
        String texto = s.descripcion().toLowerCase(Locale.ROOT);
        return texto.contains("día completo") || texto.contains("dia completo") || texto.contains("full day");
    }

    /**
     * Tope de horario: una persona no puede hacer los dos. Los horarios que apenas se tocan (uno termina a las 11:30 y
     * el otro empieza a las 11:30) también son tope, y un día completo choca con cualquier otro de esa fecha. Las
     * mismas reglas de ReglasTope en la app.
     */
    static boolean seCruzan(ServicioLince a, ServicioLince b) {
        if (!Objects.equals(a.fecha(), b.fecha())) return false;
        if (diaCompleto(a) || diaCompleto(b)) return true;
        return !inicio(a).isAfter(fin(b)) && !inicio(b).isAfter(fin(a));
    }

    /** El rol que trae la línea según su tipo: los guiados son del guía; el resto, del conductor. */
    public static RolCupo rolNatural(ServicioLince s) {
        return "GUIDED_SERVICE".equals(s.tipo()) ? RolCupo.GUIA : RolCupo.CONDUCTOR;
    }

    static LocalDateTime inicio(ServicioLince s) {
        return LocalDateTime.of(s.fechaLocal(), s.horaPickupLocal());
    }

    private static LocalDateTime fin(ServicioLince s) {
        return inicio(s).plusMinutes(duracionMinutos(s.tipo()));
    }

    /** La otra línea del mismo tour: misma reserva y fecha, el otro rol y horario cruzado. */
    public static Optional<ServicioLince> companero(ServicioLince s, List<ServicioLince> oficina) {
        String referencia = s.referenciaReserva();
        if (referencia == null) return Optional.empty();
        return oficina.stream()
                .filter(o -> o.id() != s.id())
                .filter(o -> referencia.equals(o.referenciaReserva()))
                .filter(o -> Objects.equals(o.fecha(), s.fecha()))
                .filter(o -> rolNatural(o) != rolNatural(s))
                .filter(o -> !inicio(o).isAfter(fin(s)) && !inicio(s).isAfter(fin(o)))
                .min(Comparator.comparingLong(o -> Math.abs(Duration.between(inicio(s), inicio(o)).toMinutes())));
    }

    /** true si el cupo de ese rol vive en esta línea: es su rol, o la línea no tiene compañera. */
    public static boolean tieneCupo(ServicioLince s, RolCupo rol, List<ServicioLince> oficina) {
        return rol == rolNatural(s) || companero(s, oficina).isEmpty();
    }

    /** Identificador del cupo: el id de la línea, con sufijo si el cupo no es del tipo de la línea. */
    public static String cupoId(long servicioId, RolCupo rol, RolCupo natural) {
        return rol == natural ? String.valueOf(servicioId) : servicioId + rol.sufijo();
    }

    public static String cupoId(ServicioLince s, RolCupo rol) {
        return cupoId(s.id(), rol, rolNatural(s));
    }

    /** Lo menos que tiene quien recibe un servicio cuando ya pasó el tope (asignado a última hora). */
    static final Duration PLAZO_MINIMO = Duration.ofHours(2);
    /** El plazo mínimo nunca llega tan cerca del servicio: tiene que quedar tiempo para que otra persona lo tome. */
    static final Duration MARGEN_ANTES_DEL_SERVICIO = Duration.ofHours(1);

    /**
     * Hasta cuándo el cupo es solo de quien lo tiene asignado: [plazoMinutos] desde que se le asignó, pero nunca
     * después de [topeHoras] antes del servicio. Si el tope lo deja más corto, igual tiene [PLAZO_MINIMO] (o
     * [plazoMinutos], si es menor), salvo que eso pase de [MARGEN_ANTES_DEL_SERVICIO] antes del inicio: un servicio
     * asignado con menos de una hora queda libre al tiro.
     */
    public static Instant plazo(Instant asignado, LocalDateTime inicio, ZoneId zona, int plazoMinutos, int topeHoras) {
        Instant empieza = inicio.atZone(zona).toInstant();
        Instant porPlazo = asignado.plus(Duration.ofMinutes(plazoMinutos));
        Instant tope = empieza.minus(Duration.ofHours(topeHoras));
        Instant plazo = porPlazo.isBefore(tope) ? porPlazo : tope;

        Duration minimo = Duration.ofMinutes(plazoMinutos).compareTo(PLAZO_MINIMO) < 0
                ? Duration.ofMinutes(plazoMinutos) : PLAZO_MINIMO;
        Instant conMinimo = asignado.plus(minimo);
        Instant limite = empieza.minus(MARGEN_ANTES_DEL_SERVICIO);
        Instant piso = conMinimo.isBefore(limite) ? conMinimo : limite;
        if (plazo.isBefore(piso)) plazo = piso;
        return plazo.isBefore(asignado) ? asignado : plazo;
    }

    /**
     * ID en la API de quien trae asignado el cupo: solo el cupo del tipo de la línea, y no si la API lo marca
     * eliminado o cancelado (DL, CX, XX).
     */
    public static Long asignadoApi(ServicioLince s, RolCupo rol) {
        if (rol != rolNatural(s) || s.estaCancelado()) return null;
        ServicioLince.Persona persona = rol == RolCupo.GUIA ? s.guia() : s.transportista();
        return persona == null ? null : persona.id();
    }

    /** Nombre en la API de quien trae asignado el cupo (vacío si no hay). */
    static String nombreApi(ServicioLince s, RolCupo rol) {
        if (asignadoApi(s, rol) == null) return "";
        ServicioLince.Persona persona = rol == RolCupo.GUIA ? s.guia() : s.transportista();
        return persona.nombre() == null ? "" : persona.nombre();
    }

    /** La API ya lo confirmó (CF): ese cupo es de esa persona, no pasa a la bolsa. */
    static boolean confirmadoApi(ServicioLince s) {
        return "CF".equals(s.statusPL());
    }

    /** ID de la persona en la API para ese rol, según su token. */
    static Long idApiDe(RolCupo rol, Long transportistaId, Long guiaId) {
        return rol == RolCupo.GUIA ? guiaId : transportistaId;
    }

    /** Estado de un cupo para la bolsa. */
    public enum Estado {
        /** Cualquiera de ese rol lo puede tomar. */
        LIBRE,
        /** Solo lo puede aceptar quien lo tiene asignado, hasta el plazo. */
        RESERVADO,
        /** Alguien lo aceptó. */
        TOMADO,
        /** Cancelado o ya partió sin nadie: no se puede tomar. */
        CERRADO
    }

    /** Lo que se sabe de un cupo para calcular su estado. Los campos nulos significan "no hay". */
    public record Datos(
            boolean cancelado,
            boolean yaPartio,
            String tomadoPor,
            String reemplazoUid,
            Long asignadoIdApi,
            boolean confirmadoApi,
            boolean asignadoRechazo,
            Instant plazo,
            Instant ahora
    ) {}

    /**
     * Estado del cupo, en este orden: cancelado → tomado (el reemplazo manda sobre quien lo tenía) → confirmado en
     * la API → reservado mientras corre el plazo de quien lo tiene asignado (si no lo rechazó) → libre, salvo que el
     * servicio ya haya partido.
     */
    public static Estado estado(Datos d) {
        if (d.cancelado()) return Estado.CERRADO;
        if (d.tomadoPor() != null && (d.reemplazoUid() == null || d.reemplazoUid().equals(d.tomadoPor()))) {
            return Estado.TOMADO;
        }
        boolean asignado = d.reemplazoUid() != null || d.asignadoIdApi() != null;
        if (d.reemplazoUid() == null && d.asignadoIdApi() != null && d.confirmadoApi()) return Estado.TOMADO;
        if (d.yaPartio()) return Estado.CERRADO;
        if (asignado && !d.asignadoRechazo() && d.plazo() != null && d.ahora().isBefore(d.plazo())) {
            return Estado.RESERVADO;
        }
        return Estado.LIBRE;
    }
}
