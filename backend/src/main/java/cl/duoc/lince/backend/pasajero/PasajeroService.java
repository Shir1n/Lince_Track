package cl.duoc.lince.backend.pasajero;

import cl.duoc.lince.backend.comun.ErrorNegocio;
import cl.duoc.lince.backend.comun.UsuarioActual;
import cl.duoc.lince.backend.config.LinceProperties;
import cl.duoc.lince.backend.lince.LinceClient;
import cl.duoc.lince.backend.lince.ServicioLince;
import cl.duoc.lince.backend.necesidad.NecesidadPasajero;
import cl.duoc.lince.backend.necesidad.NecesidadRepository;
import cl.duoc.lince.backend.necesidad.NecesidadRespuesta;
import cl.duoc.lince.backend.necesidad.NecesidadService;
import cl.duoc.lince.backend.necesidad.ReglasNecesidad;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Lista de pasajeros de cada reserva y quién subió. Coordinación la carga mientras la API de Southbound no la traiga;
 * el conductor y el guía la ven y marcan la asistencia el día del servicio.
 *
 * Nunca se escriben nombres ni notas en el log.
 */
@Service
public class PasajeroService {

    private static final Logger log = LoggerFactory.getLogger(PasajeroService.class);

    static final String FUENTE_API = "API";
    static final String FUENTE_COORDINACION = "COORDINACION";

    private final PasajeroRepository pasajeros;
    private final AsistenciaRepository asistencias;
    private final NecesidadRepository necesidades;
    private final NecesidadService acceso;
    private final FuentePasajerosApi api;
    private final LinceClient lince;
    private final LinceProperties propiedades;
    private final Clock reloj;
    private final int diasRetencion;

    public PasajeroService(PasajeroRepository pasajeros, AsistenciaRepository asistencias,
                           NecesidadRepository necesidades, NecesidadService acceso, FuentePasajerosApi api,
                           LinceClient lince, LinceProperties propiedades, Clock reloj,
                           @Value("${lince.privacidad.dias-retencion-necesidades:3}") int diasRetencion) {
        this.pasajeros = pasajeros;
        this.asistencias = asistencias;
        this.necesidades = necesidades;
        this.acceso = acceso;
        this.api = api;
        this.lince = lince;
        this.propiedades = propiedades;
        this.reloj = reloj;
        this.diasRetencion = diasRetencion;
    }

    @Transactional
    public ListaPasajeros listar(UsuarioActual usuario, long servicioId) {
        ServicioLince servicio = servicio(servicioId);
        acceso.verificarAcceso(usuario, servicio);
        return lista(servicio, acceso.soloLasDelConductor(usuario, servicio));
    }

    @Transactional
    public PasajeroRespuesta crear(UsuarioActual usuario, long servicioId, PasajeroSolicitud s) {
        ServicioLince servicio = servicio(servicioId);
        String referencia = referencia(servicio);
        if (api.de(servicio).isPresent()) throw listaDeLaApi();
        String nombre = ReglasPasajeros.limpiar(s.nombre());
        if (nombre.isEmpty()) {
            throw new ErrorNegocio(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Indica el nombre del pasajero.");
        }
        LocalDate hoy = hoy();
        List<Pasajero> cargados = pasajeros.findByReferenciaReservaAndVenceElGreaterThanEqualOrderByCreadoEnAscIdAsc(
                referencia, hoy);
        if (!ReglasPasajeros.hayCupo(servicio.pax(), s.tipo(), cargados.stream().map(Pasajero::getTipo).toList())) {
            throw sinCupo(servicio.pax());
        }
        LocalDate vence = vencimiento(servicio, referencia, hoy);
        Pasajero guardado = pasajeros.save(new Pasajero(referencia, servicioId, nombre, s.tipo(), nota(s.nota()), null,
                vence, usuario.uid(), Instant.now(reloj)));
        log.info("Pasajero cargado: servicio {} tipo {}", servicioId, s.tipo());
        return respuesta(guardado, false, List.of());
    }

    @Transactional
    public PasajeroRespuesta actualizar(long id, PasajeroSolicitud s) {
        Pasajero p = pasajeros.findById(id).orElseThrow(() -> ErrorNegocio.noEncontrado("El pasajero"));
        String nombre = ReglasPasajeros.limpiar(s.nombre());
        if (nombre.isEmpty()) {
            throw new ErrorNegocio(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Indica el nombre del pasajero.");
        }
        boolean cambiaNombre = !nombre.equals(p.getNombre());
        boolean cambiaTipo = s.tipo() != p.getTipo();
        if (p.esDeLaApi() && (cambiaNombre || cambiaTipo)) throw listaDeLaApi();
        if (cambiaTipo) {
            ServicioLince servicio = servicio(p.getServicioId());
            List<TipoPasajero> otros = pasajeros
                    .findByReferenciaReservaAndVenceElGreaterThanEqualOrderByCreadoEnAscIdAsc(
                            p.getReferenciaReserva(), hoy())
                    .stream().filter(o -> !o.getId().equals(p.getId())).map(Pasajero::getTipo).toList();
            if (!ReglasPasajeros.hayCupo(servicio.pax(), s.tipo(), otros)) throw sinCupo(servicio.pax());
            p.setTipo(s.tipo());
        }
        if (cambiaNombre) {
            p.setNombre(nombre);
            necesidades.renombrar(p.getId(), nombre);
        }
        p.setNota(nota(s.nota()));
        return respuesta(p, false, necesidades.findByPasajeroId(p.getId()).stream()
                .map(NecesidadRespuesta::de).toList());
    }

    @Transactional
    public void eliminar(long id) {
        Pasajero p = pasajeros.findById(id).orElseThrow(() -> ErrorNegocio.noEncontrado("El pasajero"));
        if (p.esDeLaApi()) throw listaDeLaApi();
        borrar(List.of(p));
    }

    /** Marca o desmarca que el pasajero subió. Solo el día del servicio, y solo quien lo atiende o Coordinación. */
    @Transactional
    public ListaPasajeros marcarAsistencia(UsuarioActual usuario, long servicioId, long pasajeroId, boolean subio) {
        ServicioLince servicio = servicio(servicioId);
        acceso.verificarAcceso(usuario, servicio);
        String referencia = referencia(servicio);
        Pasajero p = pasajeros.findById(pasajeroId)
                .filter(o -> referencia.equals(o.getReferenciaReserva()))
                .orElseThrow(() -> ErrorNegocio.noEncontrado("El pasajero"));
        if (!puedeMarcar(servicio)) {
            throw new ErrorNegocio(HttpStatus.UNPROCESSABLE_CONTENT, "FUERA_DE_FECHA",
                    "La asistencia se marca el día del servicio.");
        }
        String tramo = ReglasPasajeros.tramo(servicio);
        Optional<AsistenciaPasajero> marcada = asistencias.findByPasajeroIdAndTramo(p.getId(), tramo);
        if (subio && marcada.isEmpty()) {
            asistencias.save(new AsistenciaPasajero(p.getId(), tramo, usuario.uid(), Instant.now(reloj)));
        } else if (!subio) {
            marcada.ifPresent(asistencias::delete);
        }
        return lista(servicio, acceso.soloLasDelConductor(usuario, servicio));
    }

    /** Reservas con pasajeros cargados, sin nombres: para el Panel. */
    public List<ResumenPasajeros> resumen() {
        Map<String, Integer> porReserva = new LinkedHashMap<>();
        for (Pasajero p : pasajeros.findByVenceElGreaterThanEqual(hoy())) {
            porReserva.merge(p.getReferenciaReserva(), 1, Integer::sum);
        }
        return porReserva.entrySet().stream().map(e -> new ResumenPasajeros(e.getKey(), e.getValue())).toList();
    }

    /** Igual que las necesidades: todos los días a las 04:00, y nunca se muestran los vencidos. */
    @Scheduled(cron = "0 5 4 * * *", zone = "America/Santiago")
    @Transactional
    public long borrarVencidos() {
        List<Long> ids = pasajeros.idsVencidos(hoy());
        if (ids.isEmpty()) return 0;
        asistencias.borrarDe(ids);
        pasajeros.deleteAllByIdInBatch(ids);
        log.info("Pasajeros vencidos borrados: {}", ids.size());
        return ids.size();
    }

    /** Derecho de supresión de un conductor o guía: deja de figurar como quien marcó la asistencia. */
    @Transactional
    public long borrarDe(String uid) {
        return asistencias.anonimizar(uid);
    }

    private ListaPasajeros lista(ServicioLince servicio, boolean soloLasDelConductor) {
        ServicioLince.Pax pax = servicio.pax();
        int adultos = pax == null ? 0 : pax.adultos();
        int ninos = pax == null ? 0 : pax.ninos();
        int total = pax == null ? 0 : pax.total();
        String referencia = servicio.referenciaReserva();
        boolean puedeMarcar = puedeMarcar(servicio);
        if (referencia == null) {
            return new ListaPasajeros(FUENTE_COORDINACION, adultos, ninos, total, servicio.pasajeroPrincipal(),
                    List.of(), List.of(), false, 0);
        }
        LocalDate hoy = hoy();
        Optional<List<PasajeroApi>> deLaApi = api.de(servicio);
        deLaApi.ifPresent(lista -> copiarDeLaApi(servicio, referencia, lista, hoy));

        List<Pasajero> guardados = pasajeros.findByReferenciaReservaAndVenceElGreaterThanEqualOrderByCreadoEnAscIdAsc(
                referencia, hoy);
        Set<Long> ids = guardados.stream().map(Pasajero::getId).collect(Collectors.toSet());
        Set<Long> subieron = ids.isEmpty() ? Set.of() : asistencias
                .findByTramoAndPasajeroIdIn(ReglasPasajeros.tramo(servicio), ids)
                .stream().map(AsistenciaPasajero::getPasajeroId).collect(Collectors.toSet());

        Map<Long, List<NecesidadRespuesta>> porPasajero = new LinkedHashMap<>();
        List<NecesidadRespuesta> sinPasajero = new ArrayList<>();
        int ocultas = 0;
        for (NecesidadPasajero n : necesidades.findByReferenciaReservaAndVenceElGreaterThanEqualOrderByCreadoEnAsc(
                referencia, hoy)) {
            if (!ReglasNecesidad.visible(n.getTipo(), soloLasDelConductor)) {
                ocultas++;
                continue;
            }
            if (n.getPasajeroId() != null && ids.contains(n.getPasajeroId())) {
                porPasajero.computeIfAbsent(n.getPasajeroId(), k -> new ArrayList<>()).add(NecesidadRespuesta.de(n));
            } else {
                sinPasajero.add(NecesidadRespuesta.de(n));
            }
        }
        List<PasajeroRespuesta> lista = guardados.stream()
                .map(p -> respuesta(p, subieron.contains(p.getId()), porPasajero.getOrDefault(p.getId(), List.of())))
                .toList();
        return new ListaPasajeros(deLaApi.isPresent() ? FUENTE_API : FUENTE_COORDINACION, adultos, ninos, total,
                servicio.pasajeroPrincipal(), lista, sinPasajero, puedeMarcar, ocultas);
    }

    private void copiarDeLaApi(ServicioLince servicio, String referencia, List<PasajeroApi> lista, LocalDate hoy) {
        List<Pasajero> guardados = pasajeros.findByReferenciaReservaAndVenceElGreaterThanEqualOrderByCreadoEnAscIdAsc(
                referencia, hoy);
        ReglasPasajeros.Cambios cambios = ReglasPasajeros.copiar(lista, guardados);
        if (cambios.nuevos().isEmpty() && cambios.actualizados().isEmpty() && cambios.sobran().isEmpty()) return;
        borrar(cambios.sobran());
        for (Pasajero p : cambios.actualizados()) necesidades.renombrar(p.getId(), p.getNombre());
        if (!cambios.nuevos().isEmpty()) {
            LocalDate vence = vencimiento(servicio, referencia, hoy);
            Instant ahora = Instant.now(reloj);
            for (PasajeroApi p : cambios.nuevos()) {
                pasajeros.save(new Pasajero(referencia, servicio.id(), ReglasPasajeros.limpiar(p.nombre()), p.tipo(),
                        null, p.idExterno(), vence, "api", ahora));
            }
        }
        log.info("Lista de pasajeros copiada de la API: servicio {} ({} nuevos, {} cambiados, {} borrados)",
                servicio.id(), cambios.nuevos().size(), cambios.actualizados().size(), cambios.sobran().size());
    }

    private void borrar(List<Pasajero> lista) {
        if (lista.isEmpty()) return;
        List<Long> ids = lista.stream().map(Pasajero::getId).filter(Objects::nonNull).toList();
        for (Long id : ids) necesidades.borrarDelPasajero(id);
        asistencias.borrarDe(ids);
        pasajeros.deleteAll(lista);
    }

    /** Como las necesidades: unos días después del servicio, o del último servicio de la reserva. */
    private LocalDate vencimiento(ServicioLince servicio, String referencia, LocalDate hoy) {
        LocalDate vence = ReglasNecesidad.venceEl(servicio.fechaLocal(), diasRetencion);
        if (!ReglasNecesidad.vigente(vence, hoy)) {
            throw new ErrorNegocio(HttpStatus.UNPROCESSABLE_CONTENT, "SERVICIO_PASADO",
                    "El servicio ya pasó: no se cargan pasajeros de servicios terminados.");
        }
        LocalDate ultimo = pasajeros.ultimoVencimiento(referencia).orElse(vence);
        if (ultimo.isAfter(vence)) return ultimo;
        pasajeros.extenderVencimiento(referencia, vence);
        return vence;
    }

    private boolean puedeMarcar(ServicioLince servicio) {
        return hoy().equals(servicio.fechaLocal()) && !servicio.estaCancelado();
    }

    private static PasajeroRespuesta respuesta(Pasajero p, boolean subio, List<NecesidadRespuesta> necesidades) {
        return new PasajeroRespuesta(p.getId(), p.getNombre(), p.getTipo(), p.getNota(),
                p.esDeLaApi() ? FUENTE_API : FUENTE_COORDINACION, subio, necesidades);
    }

    private static String nota(String texto) {
        String limpia = ReglasPasajeros.limpiar(texto);
        return limpia.isEmpty() ? null : limpia;
    }

    private static ErrorNegocio listaDeLaApi() {
        return ErrorNegocio.conflicto("LISTA_DE_LA_API",
                "La lista de pasajeros viene de Southbound: no se cambia a mano.");
    }

    private static ErrorNegocio sinCupo(ServicioLince.Pax pax) {
        return ErrorNegocio.conflicto("SIN_CUPO", "La reserva es de " + pax.total() + " pasajeros ("
                + pax.adultos() + " adultos y " + pax.ninos() + " niños) y ya están todos.");
    }

    private String referencia(ServicioLince servicio) {
        String referencia = servicio.referenciaReserva();
        if (referencia == null) {
            throw new ErrorNegocio(HttpStatus.UNPROCESSABLE_CONTENT, "SIN_RESERVA",
                    "El servicio no tiene referencia de reserva.");
        }
        return referencia;
    }

    private ServicioLince servicio(long servicioId) {
        return lince.servicio(servicioId).orElseThrow(() -> ErrorNegocio.noEncontrado("El servicio " + servicioId));
    }

    private LocalDate hoy() {
        return LocalDate.now(reloj.withZone(propiedades.reglas().zona()));
    }
}
