package cl.duoc.lince.backend.cupo;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CupoPlazoRepository extends JpaRepository<CupoPlazo, Long> {

    Optional<CupoPlazo> findByServicioIdAndRolAndAsignadoA(long servicioId, RolCupo rol, String asignadoA);

    List<CupoPlazo> findByServicioIdIn(Collection<Long> servicioIds);
}
