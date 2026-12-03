package cl.duoc.lince.backend.pasajero;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface PasajeroRepository extends JpaRepository<Pasajero, Long> {

    List<Pasajero> findByReferenciaReservaAndVenceElGreaterThanEqualOrderByCreadoEnAscIdAsc(String referenciaReserva,
                                                                                            LocalDate hoy);

    List<Pasajero> findByVenceElGreaterThanEqual(LocalDate hoy);

    @Query("select max(p.venceEl) from Pasajero p where p.referenciaReserva = :referencia")
    Optional<LocalDate> ultimoVencimiento(@Param("referencia") String referenciaReserva);

    @Modifying
    @Query("update Pasajero p set p.venceEl = :vence where p.referenciaReserva = :referencia and p.venceEl < :vence")
    int extenderVencimiento(@Param("referencia") String referenciaReserva, @Param("vence") LocalDate vence);

    @Query("select p.id from Pasajero p where p.venceEl < :hoy")
    List<Long> idsVencidos(@Param("hoy") LocalDate hoy);
}
