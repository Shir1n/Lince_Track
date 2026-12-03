package cl.duoc.lince.backend.informe;

import cl.duoc.lince.backend.comun.ErrorNegocio;
import cl.duoc.lince.backend.comun.UsuarioActual;
import cl.duoc.lince.backend.cupo.RolCupo;
import cl.duoc.lince.backend.hito.HitoRepository;
import cl.duoc.lince.backend.hito.TipoHito;
import cl.duoc.lince.backend.lince.LinceClient;
import cl.duoc.lince.backend.lince.ServicioLince;
import cl.duoc.lince.backend.necesidad.NecesidadService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Informes finales post-viaje compartidos por reserva entre el conductor y el guía.
 *
 * Cada rol redacta y puede editar su propio aporte una vez registrado su check-out;
 * ambos ven el aporte del compañero y Coordinación ve el consolidado.
 * Nunca se escriben relatos ni observaciones en el log.
 */
@Service
public class InformeService {

    private static final Logger log = LoggerFactory.getLogger(InformeService.class);

    private final InformeRepository informes;
    private final HitoRepository hitos;
    private final NecesidadService acceso;
    private final LinceClient lince;
    private final EnviadorCorreoInforme correo;
    private final Clock reloj;

    public InformeService(InformeRepository informes, HitoRepository hitos, NecesidadService acceso,
                          LinceClient lince, EnviadorCorreoInforme correo, Clock reloj) {
        this.informes = informes;
        this.hitos = hitos;
        this.acceso = acceso;
        this.lince = lince;
        this.correo = correo;
        this.reloj = reloj;
    }

    @Transactional(readOnly = true)
    public InformesServicioRespuesta listar(UsuarioActual usuario, long servicioId) {
        ServicioLince servicio = servicio(servicioId);
        acceso.verificarAcceso(usuario, servicio);
        String referencia = referencia(servicio);
        boolean puedeRedactar = puedeRedactar(usuario, servicioId);
        return respuestaConsolidada(referencia, puedeRedactar);
    }

    @Transactional
    public InformesServicioRespuesta guardar(UsuarioActual usuario, long servicioId, InformeSolicitud s) {
        RolCupo rol = RolCupo.desdeClaim(usuario.rol());
        if (rol == null) {
            throw ErrorNegocio.prohibido("Solo el conductor o el guía asignado puede redactar un informe.");
        }
        ServicioLince servicio = servicio(servicioId);
        acceso.verificarAcceso(usuario, servicio);
        if (!tieneCheckOut(servicioId, usuario.uid())) {
            throw new ErrorNegocio(HttpStatus.CONFLICT, "CHECKOUT_PENDIENTE",
                    "Debes registrar el check-out antes de redactar el informe del viaje.");
        }
        String referencia = referencia(servicio);
        if (s.resultado() == null) {
            throw new ErrorNegocio(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Indica el resultado general del viaje.");
        }
        String sucesos = ReglasInforme.limpiar(s.sucesos());
        if (!ReglasInforme.sucesosValidos(sucesos)) {
            throw new ErrorNegocio(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Redacta los sucesos del viaje (máximo 1000 caracteres).");
        }
        String observaciones = ReglasInforme.limpiar(s.observaciones());
        if (!ReglasInforme.observacionesValidas(observaciones)) {
            throw new ErrorNegocio(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Las observaciones no pueden superar los 500 caracteres.");
        }
        String obsGuardadas = observaciones.isEmpty() ? null : observaciones;
        List<EtiquetaInforme> etiquetas = ReglasInforme.normalizarEtiquetas(s.etiquetas());
        String autor = ReglasInforme.limpiarAutor(s.autorNombre(), rol);
        Instant ahora = Instant.now(reloj);

        Optional<InformeViaje> existente = informes.findByReferenciaReservaAndRol(referencia, rol);
        InformeViaje guardado;
        if (existente.isPresent()) {
            InformeViaje actual = existente.get();
            if (!actual.getUid().equals(usuario.uid())) {
                throw ErrorNegocio.prohibido("Solo quien redactó este informe puede editarlo.");
            }
            actual.actualizar(autor, s.resultado(), etiquetas, sucesos, obsGuardadas, ahora);
            guardado = informes.save(actual);
        } else {
            guardado = informes.save(new InformeViaje(
                    referencia, servicioId, rol, usuario.uid(), autor, s.resultado(), etiquetas,
                    sucesos, obsGuardadas, ahora));
        }

        log.info("Informe post-viaje guardado: servicio {} rol {} resultado {}", servicioId, rol, s.resultado());
        String nombreServicio = (servicio.pickup() != null && servicio.dropoff() != null)
                ? servicio.pickup() + " - " + servicio.dropoff()
                : referencia;
        correo.notificarInforme(guardado, nombreServicio);
        return respuestaConsolidada(referencia, true);
    }

    @Transactional(readOnly = true)
    public List<InformeRespuesta> listarTodos() {
        return informes.findAllByOrderByActualizadoEnDesc()
                .stream()
                .map(InformeRespuesta::de)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ResumenInforme> resumen() {
        Map<String, List<RolCupo>> porReserva = new LinkedHashMap<>();
        for (InformeViaje i : informes.findAll()) {
            porReserva.computeIfAbsent(i.getReferenciaReserva(), k -> new ArrayList<>()).add(i.getRol());
        }
        List<ResumenInforme> salida = new ArrayList<>(porReserva.size());
        for (Map.Entry<String, List<RolCupo>> e : porReserva.entrySet()) {
            List<RolCupo> roles = e.getValue();
            boolean conductor = roles.contains(RolCupo.CONDUCTOR);
            boolean guia = roles.contains(RolCupo.GUIA);
            salida.add(new ResumenInforme(e.getKey(), roles.size(), conductor, guia));
        }
        return salida;
    }

    /** Ley 21.719: conserva el registro operativo pero borra uid y nombre del autor. */
    @Transactional
    public long anonimizarDe(String uid) {
        List<InformeViaje> propios = informes.findByUid(uid);
        for (InformeViaje i : propios) {
            i.anonimizar();
        }
        if (!propios.isEmpty()) {
            informes.saveAll(propios);
        }
        return propios.size();
    }

    private boolean puedeRedactar(UsuarioActual usuario, long servicioId) {
        if (RolCupo.desdeClaim(usuario.rol()) == null) return false;
        return tieneCheckOut(servicioId, usuario.uid());
    }

    private boolean tieneCheckOut(long servicioId, String uid) {
        return hitos.existsByServicioIdAndUidAndTipo(servicioId, uid, TipoHito.CHECK_OUT);
    }

    private InformesServicioRespuesta respuestaConsolidada(String referencia, boolean puedeRedactar) {
        InformeRespuesta conductor = null;
        InformeRespuesta guia = null;
        for (InformeViaje i : informes.findByReferenciaReservaOrderByCreadoEnAsc(referencia)) {
            if (i.getRol() == RolCupo.CONDUCTOR) {
                conductor = InformeRespuesta.de(i);
            } else if (i.getRol() == RolCupo.GUIA) {
                guia = InformeRespuesta.de(i);
            }
        }
        return new InformesServicioRespuesta(referencia, puedeRedactar, conductor, guia);
    }

    private ServicioLince servicio(long servicioId) {
        return lince.servicio(servicioId)
                .orElseThrow(() -> new ErrorNegocio(HttpStatus.NOT_FOUND, "SERVICIO_NO_ENCONTRADO",
                        "No se encontró el servicio " + servicioId + "."));
    }

    private String referencia(ServicioLince servicio) {
        String ref = servicio.referenciaReserva();
        return ref != null ? ref : "SERV-" + servicio.id();
    }
}
