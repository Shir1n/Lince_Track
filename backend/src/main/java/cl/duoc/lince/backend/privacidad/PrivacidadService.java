package cl.duoc.lince.backend.privacidad;

import cl.duoc.lince.backend.cupo.CupoService;
import cl.duoc.lince.backend.bloqueo.BloqueoRepository;
import cl.duoc.lince.backend.hito.HitoRepository;
import cl.duoc.lince.backend.informe.InformeService;
import cl.duoc.lince.backend.pasajero.PasajeroService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PrivacidadService {

    private static final Logger log = LoggerFactory.getLogger(PrivacidadService.class);

    private final HitoRepository hitos;
    private final BloqueoRepository bloqueos;

    private final CupoService cupos;
    private final PasajeroService pasajeros;
    private final InformeService informes;

    public PrivacidadService(HitoRepository hitos, BloqueoRepository bloqueos, CupoService cupos,
                             PasajeroService pasajeros, InformeService informes) {
        this.pasajeros = pasajeros;
        this.informes = informes;
        this.hitos = hitos;
        this.bloqueos = bloqueos;
        this.cupos = cupos;
    }

    public DatosPersona datosDe(String uid) {
        return new DatosPersona(uid, hitos.findByUidOrderByRegistradoEnAsc(uid), bloqueos.findByUidOrderByFechaAsc(uid));
    }

    @Transactional
    public DatosBorrados borrar(String uid) {
        long cantidadHitos = hitos.deleteByUid(uid);
        long cantidadBloqueos = bloqueos.deleteByUid(uid);
        long cantidadCupos = cupos.borrarDe(uid);
        long asistencias = pasajeros.borrarDe(uid);
        long informesAnonimizados = informes.anonimizarDe(uid);
        // Sin coordenadas ni nombres en el log: solo cuántos registros se borraron.
        log.info("Datos borrados por solicitud de privacidad: {} hitos, {} bloqueos, {} cupos, {} asistencias y {} informes anonimizados",
                cantidadHitos, cantidadBloqueos, cantidadCupos, asistencias, informesAnonimizados);
        return new DatosBorrados(uid, cantidadHitos, cantidadBloqueos);
    }
}
