package cl.duoc.lince.backend.informe;

import cl.duoc.lince.backend.cupo.RolCupo;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface InformeRepository extends JpaRepository<InformeViaje, Long> {

    List<InformeViaje> findByReferenciaReservaOrderByCreadoEnAsc(String referenciaReserva);

    Optional<InformeViaje> findByReferenciaReservaAndRol(String referenciaReserva, RolCupo rol);

    List<InformeViaje> findByUid(String uid);

    List<InformeViaje> findAllByOrderByActualizadoEnDesc();
}
