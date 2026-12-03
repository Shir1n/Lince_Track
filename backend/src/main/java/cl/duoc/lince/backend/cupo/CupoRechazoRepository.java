package cl.duoc.lince.backend.cupo;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface CupoRechazoRepository extends JpaRepository<CupoRechazo, Long> {

    boolean existsByServicioIdAndRolAndUid(long servicioId, RolCupo rol, String uid);

    List<CupoRechazo> findByServicioIdIn(Collection<Long> servicioIds);

    List<CupoRechazo> findByUid(String uid);

    long deleteByUid(String uid);
}
