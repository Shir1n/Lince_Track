package cl.duoc.lince.backend.necesidad;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface NecesidadRepository extends JpaRepository<NecesidadPasajero, Long> {

    /** Las vigentes de una reserva (las vencidas nunca se muestran, aunque todavía no se hayan borrado). */
    List<NecesidadPasajero> findByReferenciaReservaAndVenceElGreaterThanEqualOrderByCreadoEnAsc(
            String referenciaReserva, LocalDate hoy);

    List<NecesidadPasajero> findByVenceElGreaterThanEqualOrderByReferenciaReservaAscCreadoEnAsc(LocalDate hoy);

    @Query("select max(n.venceEl) from NecesidadPasajero n where n.referenciaReserva = :referencia")
    Optional<LocalDate> ultimoVencimiento(@Param("referencia") String referenciaReserva);

    /** Una reserva con varios servicios: todas sus necesidades vencen después del último. */
    @Modifying
    @Query("update NecesidadPasajero n set n.venceEl = :vence where n.referenciaReserva = :referencia and n.venceEl < :vence")
    int extenderVencimiento(@Param("referencia") String referenciaReserva, @Param("vence") LocalDate vence);

    @Transactional
    long deleteByVenceElBefore(LocalDate hoy);

    List<NecesidadPasajero> findByPasajeroId(long pasajeroId);

    @Modifying
    @Query("update NecesidadPasajero n set n.pasajero = :nombre where n.pasajeroId = :pasajeroId")
    int renombrar(@Param("pasajeroId") long pasajeroId, @Param("nombre") String nombre);

    @Modifying
    @Query("delete from NecesidadPasajero n where n.pasajeroId = :pasajeroId")
    int borrarDelPasajero(@Param("pasajeroId") long pasajeroId);
}
