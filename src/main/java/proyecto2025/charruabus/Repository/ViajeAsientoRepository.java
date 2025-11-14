package proyecto2025.charruabus.Repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import proyecto2025.charruabus.Model.ViajeAsiento;

import java.util.List;

public interface ViajeAsientoRepository extends JpaRepository<ViajeAsiento, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
      SELECT va
      FROM ViajeAsiento va
      WHERE va.viaje.id = :viajeId
        AND va.asiento.numero IN :numeros
        AND va.estado = 'DISPONIBLE'
    """)
    List<ViajeAsiento> findAndLockDisponibles(
            @Param("viajeId")  Long viajeId,
            @Param("numeros")  List<Integer> numeros
    );

    @Query("""
      SELECT va
      FROM ViajeAsiento va
      WHERE va.viaje.id = :viajeId
        AND va.asiento.omnibus.id = :omnibusId
    """)
    List<ViajeAsiento> findByViajeIdAndOmnibusId(
            @Param("viajeId") Long viajeId,
            @Param("omnibusId") Long omnibusId
    );
}
