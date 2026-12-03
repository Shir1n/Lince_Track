package cl.duoc.lince.backend.cupo;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CupoTomadoRepository extends JpaRepository<CupoTomado, Long> {

    Optional<CupoTomado> findByServicioIdAndRol(long servicioId, RolCupo rol);

    List<CupoTomado> findByServicioIdIn(Collection<Long> servicioIds);

    List<CupoTomado> findByUid(String uid);

    long deleteByUid(String uid);
}
