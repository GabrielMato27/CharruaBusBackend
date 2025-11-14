package proyecto2025.charruabus.Repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import proyecto2025.charruabus.Model.Parada;

import java.util.List;

@Repository
public interface ParadaRepository extends JpaRepository<Parada, Long> {
    @Query("""
    SELECT DISTINCT p
    FROM Parada p
    WHERE p.viaje.fechaHoraSalida > CURRENT_TIMESTAMP
""")
    List<Parada> findParadasDeViajesFuturos();

    @Query("""
    SELECT pDestino
    FROM Parada pOrigen
    JOIN Parada pDestino ON pOrigen.viaje = pDestino.viaje
    WHERE pOrigen.localidad.id = :idLocalidadOrigen
      AND pOrigen.viaje.fechaHoraSalida > CURRENT_TIMESTAMP
      AND pDestino.orden > pOrigen.orden
""")
    List<Parada> findDestinosPosterioresPorOrigen(@Param("idLocalidadOrigen") Long idLocalidadOrigen);
}
