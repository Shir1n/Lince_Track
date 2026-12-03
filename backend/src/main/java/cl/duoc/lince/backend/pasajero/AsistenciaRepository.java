package cl.duoc.lince.backend.pasajero;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AsistenciaRepository extends JpaRepository<AsistenciaPasajero, Long> {

    List<AsistenciaPasajero> findByTramoAndPasajeroIdIn(String tramo, Collection<Long> pasajeroIds);

    Optional<AsistenciaPasajero> findByPasajeroIdAndTramo(long pasajeroId, String tramo);

    @Modifying
    @Query("delete from AsistenciaPasajero a where a.pasajeroId in :ids")
    int borrarDe(@Param("ids") Collection<Long> pasajeroIds);

    /** Derecho de supresión: se conserva que el pasajero subió, pero no quién lo marcó. */
    @Modifying
    @Query("update AsistenciaPasajero a set a.marcadoPor = null where a.marcadoPor = :uid")
    int anonimizar(@Param("uid") String uid);
}
