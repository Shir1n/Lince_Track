package cl.duoc.lince.backend.cupo;

import cl.duoc.lince.backend.asignacion.AsignacionesClient;
import cl.duoc.lince.backend.asignacion.CuentasApi;
import cl.duoc.lince.backend.asignacion.Reemplazo;
import cl.duoc.lince.backend.comun.ErrorNegocio;
import cl.duoc.lince.backend.comun.UsuarioActual;
import cl.duoc.lince.backend.config.LinceProperties;
import cl.duoc.lince.backend.lince.LinceClient;
import cl.duoc.lince.backend.lince.ServicioLince;
import cl.duoc.lince.backend.parametro.Parametros;
import cl.duoc.lince.backend.parametro.ParametrosService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Bolsa de servicios: cada servicio tiene un cupo de conductor y uno de guía. Quien lo tiene asignado (por la API de
 * Southbound o por un reemplazo de Coordinación) tiene un plazo para aceptarlo; si lo rechaza o se le vence, el cupo
 * queda libre y lo toma el primero de ese rol que lo acepte. Lo tomado se publica en Firestore (cupos/{cupoId}) para
 * que todas las cuentas lo vean al instante.
 */
@Service
public class CupoService {

    private static final Logger log = LoggerFactory.getLogger(CupoService.class);
    /** Los servicios de la oficina se guardan un rato para no consultar la API en cada solicitud. */
    private static final Duration DURACION_CACHE = Duration.ofSeconds(60);
    /** Rango máximo que se puede pedir de una vez (la app carga hoy-7 a hoy+30). */
    static final int MAX_DIAS = 45;
    /** 24 horas con AM o PM al lado, como en la app. */
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm a", Locale.US);

    private final LinceClient lince;
    private final AsignacionesClient asignaciones;
    private final CupoTomadoRepository tomados;
    private final CupoRechazoRepository rechazos;
    private final CupoPlazoRepository plazos;
    private final ParametrosService parametros;
    private final PublicadorCupos publicador;
    private final ZoneId zona;
    private final Clock reloj;

    private record Guardado(Instant en, List<ServicioLince> servicios) {}

    private final Map<String, Guardado> cache = new ConcurrentHashMap<>();

    public CupoService(LinceClient lince, AsignacionesClient asignaciones, CupoTomadoRepository tomados,
                       CupoRechazoRepository rechazos, CupoPlazoRepository plazos, ParametrosService parametros,
                       PublicadorCupos publicador, LinceProperties propiedades, Clock reloj) {
        this.lince = lince;
        this.asignaciones = asignaciones;
        this.tomados = tomados;
        this.rechazos = rechazos;
        this.plazos = plazos;
        this.parametros = parametros;
        this.publicador = publicador;
        this.zona = propiedades.reglas().zona();
        this.reloj = reloj;
    }

    // ---------- Listar ----------

    /** Todos los cupos de la oficina entre esas fechas. De paso avisa los plazos que vencieron (una vez cada uno). */
    @Transactional
    public List<CupoVista> listar(LocalDate desde, LocalDate hasta) {
        if (hasta.isBefore(desde)) {
            throw new ErrorNegocio(HttpStatus.BAD_REQUEST, "RANGO_INVALIDO",
                    "La fecha final es anterior a la inicial.");
        }
        if (ChronoUnit.DAYS.between(desde, hasta) > MAX_DIAS) {
            throw new ErrorNegocio(HttpStatus.BAD_REQUEST, "RANGO_INVALIDO",
                    "El rango puede ser de a lo más " + MAX_DIAS + " días.");
        }
        List<ServicioLince> oficina = oficina(desde, hasta);
        List<Long> ids = oficina.stream().map(ServicioLince::id).toList();
        Map<String, Reemplazo> reemplazos = asignaciones.entre(desde, hasta).stream()
                .collect(Collectors.toMap(r -> clave(r.servicioId(), RolCupo.desdeClaim(r.rol())), Function.identity(),
                        (a, b) -> b));
        Contexto ctx = new Contexto(
                tomados.findByServicioIdIn(ids).stream()
                        .collect(Collectors.toMap(t -> clave(t.getServicioId(), t.getRol()), Function.identity())),
                rechazos.findByServicioIdIn(ids),
                plazos.findByServicioIdIn(ids).stream()
                        .collect(Collectors.toMap(p -> p.getServicioId() + "|" + p.getRol() + "|" + p.getAsignadoA(),
                                Function.identity(), (a, b) -> a)),
                (s, rol) -> reemplazos.get(clave(s.id(), rol)),
                cuentas());

        List<CupoVista> resultado = new ArrayList<>();
        for (ServicioLince s : oficina) {
            for (RolCupo rol : RolCupo.values()) {
                if (!ReglasCupo.tieneCupo(s, rol, oficina)) continue;
                Calculo c = calcular(s, rol, ctx);
                avisarSiVencio(s, rol, c);
                resultado.add(c.vista());
            }
        }
        return resultado;
    }

    // ---------- Aceptar y rechazar ----------

    @Transactional
    public CupoVista aceptar(UsuarioActual usuario, CupoSolicitud solicitud) {
        RolCupo rol = rolDe(usuario, solicitud);
        ServicioLince s = servicio(solicitud.servicioId());
        List<ServicioLince> delDia = oficina(s.fechaLocal(), s.fechaLocal());
        if (!ReglasCupo.tieneCupo(s, rol, delDia)) {
            throw ErrorNegocio.noEncontrado("El cupo de " + rol.claim() + " del servicio " + s.id());
        }
        if (rechazos.existsByServicioIdAndRolAndUid(s.id(), rol, usuario.uid())) {
            throw ErrorNegocio.conflicto("YA_RECHAZADO", "Ya rechazaste este servicio.");
        }
        Contexto ctx = contextoDe(s, rol);
        Calculo c = calcular(s, rol, ctx);
        CupoTomado previo = ctx.tomados().get(clave(s.id(), rol));
        Long miIdApi = ReglasCupo.idApiDe(rol, usuario.transportistaId(), usuario.guiaId());
        boolean esElAsignado = usuario.uid().equals(c.asignadoUid())
                || (c.asignadoUid() == null && c.asignadoIdApi() != null && c.asignadoIdApi().equals(miIdApi));

        switch (c.estado()) {
            case CERRADO -> throw ErrorNegocio.conflicto("SERVICIO_CERRADO",
                    "El servicio está cancelado o ya partió.");
            case TOMADO -> {
                if (previo != null && usuario.uid().equals(previo.getUid())) return c.vista();
                // Confirmado en la API (CF) para esta persona: aceptarlo en la app solo lo registra.
                if (!(previo == null && esElAsignado)) {
                    throw ErrorNegocio.conflicto("CUPO_TOMADO", "Otra persona ya tomó este servicio.");
                }
            }
            case RESERVADO -> {
                if (!esElAsignado) {
                    throw ErrorNegocio.conflicto("CUPO_RESERVADO", "El servicio está reservado para quien lo tiene "
                            + "asignado hasta las " + HORA.format(c.plazo().atZone(zona)) + ".");
                }
            }
            case LIBRE -> { }
        }

        exigirHorarioLibre(usuario, rol, s, delDia, miIdApi);

        // Quien lo tenía antes de un reemplazo de Coordinación deja de tenerlo.
        if (previo != null) {
            tomados.delete(previo);
            tomados.flush();
        }
        PublicadorCupos.Persona persona = persona(usuario.uid());
        CupoTomado nuevo;
        try {
            nuevo = tomados.saveAndFlush(new CupoTomado(s.id(), rol, usuario.uid(), persona.nombre(),
                    Instant.now(reloj)));
        } catch (DataIntegrityViolationException e) {
            throw ErrorNegocio.conflicto("CUPO_TOMADO", "Otra persona ya tomó este servicio.");
        }
        String cupoId = ReglasCupo.cupoId(s, rol);
        try {
            publicador.publicarTomado(cupoId, s.id(), rol, usuario.uid(), persona, s.fecha(),
                    companeroUid(s, rol, delDia));
        } catch (RuntimeException e) {
            log.warn("No se pudo publicar el cupo {} en Firestore: {}", cupoId, e.getMessage());
        }
        return new CupoVista(cupoId, s.id(), rol.claim(), ReglasCupo.Estado.TOMADO.name(), nuevo.getUid(),
                nuevo.getNombre(), c.asignadoIdApi(), c.asignadoUid(), c.plazo());
    }

    /** No se puede tomar un servicio que choque con otro que la persona ya tiene ese día (409 TOPE_HORARIO). */
    private void exigirHorarioLibre(UsuarioActual usuario, RolCupo rol, ServicioLince s, List<ServicioLince> delDia,
                                    Long miIdApi) {
        delDia.stream()
                .filter(o -> o.id() != s.id() && ReglasCupo.seCruzan(s, o))
                .filter(o -> ReglasCupo.tieneCupo(o, rol, delDia) && !o.estaCancelado())
                .filter(o -> loTiene(usuario.uid(), miIdApi, o, rol))
                .findFirst()
                .ifPresent(o -> {
                    throw ErrorNegocio.conflicto("TOPE_HORARIO", "Tope de horario: ya tienes otro servicio ese día "
                            + "a las " + HORA.format(ReglasCupo.inicio(o)) + ".");
                });
    }

    /** true si la persona lo tomó en la bolsa, o la API se lo trae confirmado (CF) y no lo rechazó ni se reasignó. */
    private boolean loTiene(String uid, Long miIdApi, ServicioLince s, RolCupo rol) {
        Optional<CupoTomado> tomado = tomados.findByServicioIdAndRol(s.id(), rol);
        if (tomado.isPresent()) return tomado.get().getUid().equals(uid);
        return miIdApi != null && miIdApi.equals(ReglasCupo.asignadoApi(s, rol)) && ReglasCupo.confirmadoApi(s)
                && !rechazos.existsByServicioIdAndRolAndUid(s.id(), rol, uid)
                && reemplazoDe(s, rol) == null;
    }

    /** Rechazar es definitivo para esa persona. Si lo tenía tomado o asignado, el cupo vuelve a la bolsa. */
    @Transactional
    public CupoVista rechazar(UsuarioActual usuario, CupoSolicitud solicitud) {
        RolCupo rol = rolDe(usuario, solicitud);
        ServicioLince s = servicio(solicitud.servicioId());
        if (!rechazos.existsByServicioIdAndRolAndUid(s.id(), rol, usuario.uid())) {
            rechazos.save(new CupoRechazo(s.id(), rol, usuario.uid(),
                    ReglasCupo.idApiDe(rol, usuario.transportistaId(), usuario.guiaId()), Instant.now(reloj)));
        }
        Optional<CupoTomado> tomado = tomados.findByServicioIdAndRol(s.id(), rol)
                .filter(t -> t.getUid().equals(usuario.uid()));
        String cupoId = ReglasCupo.cupoId(s, rol);
        if (tomado.isPresent()) {
            tomados.delete(tomado.get());
            try {
                publicador.quitar(cupoId);
            } catch (RuntimeException e) {
                log.warn("No se pudo quitar el cupo {} de Firestore: {}", cupoId, e.getMessage());
            }
        }
        tomados.flush();
        rechazos.flush();
        return calcular(s, rol, contextoDe(s, rol)).vista();
    }

    // ---------- Cálculo ----------

    /** Lo ya leído de la base y de Firestore para calcular varios cupos sin repetir consultas. */
    private record Contexto(
            Map<String, CupoTomado> tomados,
            List<CupoRechazo> rechazos,
            Map<String, CupoPlazo> plazos,
            java.util.function.BiFunction<ServicioLince, RolCupo, Reemplazo> reemplazo,
            CuentasApi cuentas
    ) {
        /** false solo si se sabe que esa persona de la API no tiene cuenta en la app (null = no se sabe). */
        boolean tieneCuenta(RolCupo rol, long idApi) {
            return cuentas == null || cuentas.tieneCuenta(rol.claim(), idApi);
        }

        boolean rechazoDe(long servicioId, RolCupo rol, String uid, Long idApi) {
            return rechazos.stream().anyMatch(r -> r.getServicioId() == servicioId && r.getRol() == rol
                    && ((uid != null && uid.equals(r.getUid())) || (idApi != null && idApi.equals(r.getIdApi()))));
        }
    }

    private Contexto contextoDe(ServicioLince s, RolCupo rol) {
        Map<String, CupoTomado> t = new HashMap<>();
        tomados.findByServicioIdAndRol(s.id(), rol).ifPresent(x -> t.put(clave(s.id(), rol), x));
        Map<String, CupoPlazo> p = plazos.findByServicioIdIn(List.of(s.id())).stream()
                .collect(Collectors.toMap(x -> x.getServicioId() + "|" + x.getRol() + "|" + x.getAsignadoA(),
                        Function.identity(), (a, b) -> a));
        return new Contexto(t, rechazos.findByServicioIdIn(List.of(s.id())), p, this::reemplazoDe, cuentas());
    }

    /** Quiénes de la API tienen cuenta; null si no se puede saber (la bolsa sigue como antes). */
    private CuentasApi cuentas() {
        try {
            return asignaciones.cuentas().orElse(null);
        } catch (RuntimeException e) {
            log.warn("No se pudieron leer las cuentas de la app: {}", e.getMessage());
            return null;
        }
    }

    private Reemplazo reemplazoDe(ServicioLince s, RolCupo rol) {
        Optional<Reemplazo> r = rol == ReglasCupo.rolNatural(s)
                ? asignaciones.de(s.id())
                : asignaciones.deCupoExtra(ReglasCupo.cupoId(s, rol));
        return r.orElse(null);
    }

    /** Resultado de calcular un cupo, con lo que hace falta para aceptar y avisar. */
    private record Calculo(CupoVista vista, ReglasCupo.Estado estado, String asignadoUid, Long asignadoIdApi,
                           Instant plazo, CupoPlazo filaPlazo, boolean yaPartio) {}

    private Calculo calcular(ServicioLince s, RolCupo rol, Contexto ctx) {
        Instant ahora = Instant.now(reloj);
        Parametros p = parametros.actuales();
        LocalDateTime inicio = ReglasCupo.inicio(s);
        boolean yaPartio = !ahora.isBefore(inicio.atZone(zona).toInstant());

        CupoTomado tomado = ctx.tomados().get(clave(s.id(), rol));
        Reemplazo reemplazo = ctx.reemplazo().apply(s, rol);
        String asignadoUid = reemplazo == null ? null : reemplazo.uid();
        Long asignadoIdApi = reemplazo == null ? ReglasCupo.asignadoApi(s, rol) : null;
        boolean rechazo = (asignadoUid != null || asignadoIdApi != null)
                && ctx.rechazoDe(s.id(), rol, asignadoUid, asignadoIdApi);

        // Si Southbound se lo asignó a alguien sin cuenta en la app, nadie puede aceptarlo: no se reserva y queda
        // libre al tiro (salvo que la API ya lo traiga confirmado).
        boolean sinCuenta = asignadoIdApi != null && !ctx.tieneCuenta(rol, asignadoIdApi);
        Instant plazo = null;
        CupoPlazo fila = null;
        if ((asignadoUid != null || asignadoIdApi != null) && !rechazo && !sinCuenta) {
            String asignadoA = asignadoUid != null ? CupoPlazo.deUid(asignadoUid) : CupoPlazo.deApi(asignadoIdApi);
            String clavePlazo = s.id() + "|" + rol + "|" + asignadoA;
            fila = ctx.plazos().get(clavePlazo);
            if (fila == null) {
                Instant desde = reemplazo != null && reemplazo.asignadoEn() != null ? reemplazo.asignadoEn() : ahora;
                fila = plazos.save(new CupoPlazo(s.id(), rol, asignadoA, desde));
                ctx.plazos().put(clavePlazo, fila);
            }
            plazo = ReglasCupo.plazo(fila.getDesde(), inicio, zona, p.getPlazoAceptarMinutos(), p.getTopeAceptarHoras());
        }

        ReglasCupo.Estado estado = ReglasCupo.estado(new ReglasCupo.Datos(
                "XX".equals(s.estadoServicio()), yaPartio, tomado == null ? null : tomado.getUid(), asignadoUid,
                asignadoIdApi, ReglasCupo.confirmadoApi(s), rechazo, plazo, ahora));

        String uid = null;
        String nombre = asignadoIdApi != null ? ReglasCupo.nombreApi(s, rol) : "";
        if (estado == ReglasCupo.Estado.TOMADO && tomado != null
                && (asignadoUid == null || asignadoUid.equals(tomado.getUid()))) {
            uid = tomado.getUid();
            nombre = tomado.getNombre();
        }
        CupoVista vista = new CupoVista(ReglasCupo.cupoId(s, rol), s.id(), rol.claim(), estado.name(), uid, nombre,
                asignadoIdApi, asignadoUid, plazo);
        return new Calculo(vista, estado, asignadoUid, asignadoIdApi, plazo, fila, yaPartio);
    }

    /**
     * Si el plazo de quien tenía asignado el cupo venció sin que lo aceptara, se le avisa (y a Coordinación) una sola
     * vez. No se avisa cuando el plazo venció en el mismo momento de asignarse (se asignó con menos anticipación que
     * el tope): ahí nunca tuvo tiempo y el aviso solo sería ruido.
     */
    private void avisarSiVencio(ServicioLince s, RolCupo rol, Calculo c) {
        CupoPlazo fila = c.filaPlazo();
        if (fila == null || fila.isAvisado() || c.estado() != ReglasCupo.Estado.LIBRE || c.yaPartio()) return;
        if (c.plazo() == null || !c.plazo().isAfter(fila.getDesde())) return;
        fila.marcarAvisado();
        plazos.save(fila);
        try {
            String uid = c.asignadoUid() != null
                    ? c.asignadoUid()
                    : publicador.uidDe(rol, c.asignadoIdApi()).orElse(null);
            publicador.avisarPlazoVencido(ReglasCupo.cupoId(s, rol), s.id(), rol, uid, s.fecha());
        } catch (RuntimeException e) {
            log.warn("No se pudo avisar el plazo vencido del servicio {}: {}", s.id(), e.getMessage());
        }
    }

    /** Quién tiene el otro cupo del tour, para avisarle que ya tiene compañero. */
    private String companeroUid(ServicioLince s, RolCupo rol, List<ServicioLince> delDia) {
        RolCupo otro = rol.otro();
        ServicioLince linea = otro == ReglasCupo.rolNatural(s) ? s : ReglasCupo.companero(s, delDia).orElse(s);
        Optional<CupoTomado> tomado = tomados.findByServicioIdAndRol(linea.id(), otro);
        if (tomado.isPresent()) return tomado.get().getUid();
        Long idApi = ReglasCupo.asignadoApi(linea, otro);
        if (idApi != null && ReglasCupo.confirmadoApi(linea)) {
            try {
                return publicador.uidDe(otro, idApi).orElse(null);
            } catch (RuntimeException e) {
                return null;
            }
        }
        return null;
    }

    // ---------- Apoyo ----------

    private RolCupo rolDe(UsuarioActual usuario, CupoSolicitud solicitud) {
        RolCupo rol = RolCupo.desdeClaim(usuario.rol());
        if (rol == null) {
            throw ErrorNegocio.prohibido("Solo conductores y guías toman servicios.");
        }
        if (rol != RolCupo.desdeClaim(solicitud.rol())) {
            throw ErrorNegocio.prohibido("Solo puedes tomar el cupo de tu rol (" + rol.claim() + ").");
        }
        return rol;
    }

    private ServicioLince servicio(long id) {
        return lince.servicio(id).orElseThrow(() -> ErrorNegocio.noEncontrado("El servicio " + id));
    }

    private PublicadorCupos.Persona persona(String uid) {
        try {
            return publicador.persona(uid).orElse(new PublicadorCupos.Persona("", ""));
        } catch (RuntimeException e) {
            log.warn("No se pudo leer el nombre de la cuenta: {}", e.getMessage());
            return new PublicadorCupos.Persona("", "");
        }
    }

    private List<ServicioLince> oficina(LocalDate desde, LocalDate hasta) {
        String clave = desde + "|" + hasta;
        Instant ahora = Instant.now(reloj);
        Guardado g = cache.get(clave);
        if (g != null && g.en().plus(DURACION_CACHE).isAfter(ahora)) return g.servicios();
        List<ServicioLince> servicios = lince.serviciosOficina(desde, hasta);
        if (cache.size() > 20) cache.clear();
        cache.put(clave, new Guardado(ahora, servicios));
        return servicios;
    }

    /** Olvida lo guardado de la API (los tests cambian los servicios entre un caso y otro). */
    void limpiarCache() {
        cache.clear();
    }

    private static String clave(long servicioId, RolCupo rol) {
        return servicioId + "|" + rol;
    }

    /** Para la eliminación de datos (Ley 21.719): lo que la persona tomó o rechazó. */
    @Transactional
    public long borrarDe(String uid) {
        List<CupoTomado> suyos = tomados.findByUid(uid);
        for (CupoTomado t : suyos) {
            try {
                ServicioLince s = lince.servicio(t.getServicioId()).orElse(null);
                if (s != null) publicador.quitar(ReglasCupo.cupoId(s, t.getRol()));
            } catch (RuntimeException e) {
                log.warn("No se pudo quitar un cupo de Firestore: {}", e.getMessage());
            }
        }
        return tomados.deleteByUid(uid) + rechazos.deleteByUid(uid);
    }
}
