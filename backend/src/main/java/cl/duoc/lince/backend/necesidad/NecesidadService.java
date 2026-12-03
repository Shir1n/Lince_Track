package cl.duoc.lince.backend.necesidad;

import cl.duoc.lince.backend.asignacion.Reemplazo;
import cl.duoc.lince.backend.cupo.CupoTomado;
import cl.duoc.lince.backend.cupo.CupoTomadoRepository;
import cl.duoc.lince.backend.cupo.ReglasCupo;
import cl.duoc.lince.backend.cupo.RolCupo;
import cl.duoc.lince.backend.asignacion.AsignacionesClient;
import cl.duoc.lince.backend.comun.ErrorNegocio;
import cl.duoc.lince.backend.comun.UsuarioActual;
import cl.duoc.lince.backend.config.LinceProperties;
import cl.duoc.lince.backend.lince.LinceClient;
import cl.duoc.lince.backend.lince.ServicioLince;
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
import java.util.Optional;
import java.util.Map;

/**
 * Necesidades especiales de los pasajeros de una reserva. Solo CoordinaciÃ³n las registra y borra; el conductor y el
 * guÃ­a las ven mientras atienden ese servicio (mismas reglas de dueÃ±o que los hitos).
 *
 * Nunca se escriben el nombre del pasajero ni el detalle en el log: pueden ser datos de salud.
 */
@Service
public class NecesidadService {

    private static final Logger log = LoggerFactory.getLogger(NecesidadService.class);

    private final NecesidadRepository necesidades;
    private final LinceClient lince;
    private final AsignacionesClient asignaciones;
    private final LinceProperties propiedades;
    private final Clock reloj;
    private final int diasRetencion;
    private final CupoTomadoRepository cupos;

    public NecesidadService(NecesidadRepository necesidades, LinceClient lince, AsignacionesClient asignaciones,
                            LinceProperties propiedades, Clock reloj,
                            @Value("${lince.privacidad.dias-retencion-necesidades:3}") int diasRetencion,
                            CupoTomadoRepository cupos) {
        this.cupos = cupos;
        this.necesidades = necesidades;
        this.lince = lince;
        this.asignaciones = asignaciones;
        this.propiedades = propiedades;
        this.reloj = reloj;
        this.diasRetencion = diasRetencion;
    }

    public List<NecesidadRespuesta> listar(UsuarioActual usuario, long servicioId) {
        ServicioLince servicio = servicio(servicioId);
        RolCupo rol = RolCupo.desdeClaim(usuario.rol());
        boolean cupoExtra = rol != null && rol != ReglasCupo.rolNatural(servicio);
        Optional<Reemplazo> reemplazo = cupoExtra
                ? asignaciones.deCupoExtra(ReglasCupo.cupoId(servicio, rol))
                : asignaciones.de(servicioId);
        Optional<String> tomadoPor = rol == null
                ? Optional.empty()
                : cupos.findByServicioIdAndRol(servicioId, rol).map(CupoTomado::getUid);
        if (!ReglasNecesidad.puedeVer(usuario, servicio, reemplazo, tomadoPor)) {
            throw ErrorNegocio.prohibido("Solo quien atiende este servicio ve las necesidades de sus pasajeros.");
        }
        String referencia = servicio.referenciaReserva();
        if (referencia == null) return List.of();
        return necesidades.findByReferenciaReservaAndVenceElGreaterThanEqualOrderByCreadoEnAsc(referencia, hoy())
                .stream()
                .map(NecesidadRespuesta::de)
                .toList();
    }

    @Transactional
    public NecesidadRespuesta crear(UsuarioActual usuario, long servicioId, NecesidadSolicitud s) {
        String pasajero = ReglasNecesidad.limpiar(s.pasajero());
        String detalle = ReglasNecesidad.limpiar(s.detalle());
        if (pasajero.isEmpty() || detalle.isEmpty()) {
            throw new ErrorNegocio(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Indica el pasajero y el detalle.");
        }
        ServicioLince servicio = servicio(servicioId);
        String referencia = servicio.referenciaReserva();
        if (referencia == null) {
            throw new ErrorNegocio(HttpStatus.UNPROCESSABLE_CONTENT, "SIN_RESERVA",
                    "El servicio no tiene referencia de reserva.");
        }
        LocalDate hoy = hoy();
        borrarVencidas();
        LocalDate vence = ReglasNecesidad.venceEl(servicio.fechaLocal(), diasRetencion);
        if (!ReglasNecesidad.vigente(vence, hoy)) {
            throw new ErrorNegocio(HttpStatus.UNPROCESSABLE_CONTENT, "SERVICIO_PASADO",
                    "El servicio ya pasÃ³: no se registran necesidades de servicios terminados.");
        }
        // Si la reserva tiene otro servicio mÃ¡s adelante, todas duran hasta el Ãºltimo.
        LocalDate ultimo = necesidades.ultimoVencimiento(referencia).orElse(vence);
        if (ultimo.isAfter(vence)) {
            vence = ultimo;
        } else {
            necesidades.extenderVencimiento(referencia, vence);
        }
        NecesidadPasajero guardada = necesidades.save(new NecesidadPasajero(
                referencia, servicioId, pasajero, s.tipo(), detalle, vence, usuario.uid(), Instant.now(reloj)));
        log.info("Necesidad especial registrada: servicio {} tipo {}", servicioId, s.tipo());
        return NecesidadRespuesta.de(guardada);
    }

    @Transactional
    public void eliminar(long id) {
        NecesidadPasajero n = necesidades.findById(id).orElseThrow(() -> ErrorNegocio.noEncontrado("La necesidad"));
        necesidades.delete(n);
    }

    /** Reservas con necesidades vigentes, sin el detalle: para marcar los servicios en el Panel. */
    public List<ResumenNecesidades> resumen() {
        Map<String, List<NecesidadPasajero>> porReserva = new LinkedHashMap<>();
        for (NecesidadPasajero n : necesidades.findByVenceElGreaterThanEqualOrderByReferenciaReservaAscCreadoEnAsc(hoy())) {
            porReserva.computeIfAbsent(n.getReferenciaReserva(), r -> new ArrayList<>()).add(n);
        }
        return porReserva.entrySet().stream()
                .map(e -> new ResumenNecesidades(e.getKey(), e.getValue().size(),
                        e.getValue().stream().map(NecesidadPasajero::getTipo).distinct().sorted().toList()))
                .toList();
    }

    /**
     * Borra las vencidas todos los dÃ­as a las 04:00. En Cloud Run la instancia puede estar apagada a esa hora: por eso
     * tambiÃ©n se llama al registrar una nueva, y las vencidas nunca se muestran aunque sigan en la base.
     */
    @Scheduled(cron = "0 0 4 * * *", zone = "America/Santiago")
    @Transactional
    public long borrarVencidas() {
        long borradas = necesidades.deleteByVenceElBefore(hoy());
        if (borradas > 0) log.info("Necesidades especiales vencidas borradas: {}", borradas);
        return borradas;
    }

    private ServicioLince servicio(long servicioId) {
        return lince.servicio(servicioId).orElseThrow(() -> ErrorNegocio.noEncontrado("El servicio " + servicioId));
    }

    private LocalDate hoy() {
        return LocalDate.now(reloj.withZone(propiedades.reglas().zona()));
    }
}
