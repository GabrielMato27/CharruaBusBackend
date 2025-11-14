package proyecto2025.charruabus.Repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import proyecto2025.charruabus.Model.Viaje;
import proyecto2025.charruabus.Type.TipoDepartamento;
import proyecto2025.charruabus.Type.TipoEstadoAsiento;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface ViajeRepository extends JpaRepository<Viaje, Long> {
    @Query("""
      SELECT v
      FROM Viaje v
      JOIN v.paradas pOrigen
      JOIN v.paradas pDestino
      LEFT JOIN v.asientos a
      WHERE pOrigen.localidad.id    = :idOrigen
        AND pDestino.localidad.id   = :idDestino
        AND pDestino.orden > pOrigen.orden
        AND v.ventaDisponible = true
        AND v.fechaHoraSalida BETWEEN :inicio AND :fin
      GROUP BY v
      HAVING ( v.cantidadPasajesVendibles
                - COALESCE(
                    SUM(
                      CASE 
                        WHEN a.estado <> :estadoDisponible
                        THEN 1 
                        ELSE 0 
                      END
                    ), 
                    0
                  )
             ) >= :cantidadPasajes
      """)
    Page<Viaje> buscarViajesDisponiblesConFiltros(
        @Param("idOrigen")        Long idOrigen,
        @Param("idDestino")       Long idDestino,
        @Param("inicio")          LocalDateTime inicio,
        @Param("fin")             LocalDateTime fin,
        @Param("cantidadPasajes") int cantidadPasajes,
        @Param("estadoDisponible") TipoEstadoAsiento estadoDisponible,
        Pageable pageable
    );

    @Query("""
      SELECT DISTINCT v
      FROM Viaje v
        LEFT JOIN v.paradas pOrigen
        LEFT JOIN v.paradas pDestino
      WHERE (:omnibusId  IS NULL OR v.movimiento.omnibus.id = :omnibusId)
      AND (
           (:origenId IS NULL AND :destinoId IS NULL)
        OR (
             :origenId   IS NOT NULL
          AND :destinoId  IS NOT NULL
          AND pOrigen.localidad.id  = :origenId
          AND pDestino.localidad.id = :destinoId
          AND pDestino.orden > pOrigen.orden
        )
        OR (
             :origenId  IS NOT NULL
          AND :destinoId IS NULL
          AND pOrigen.localidad.id = :origenId
          AND EXISTS (
              SELECT 1
              FROM Parada p2
              WHERE p2.viaje = v
                AND p2.orden > pOrigen.orden
          )
        )
        OR (
         :origenId IS NULL
          AND :destinoId IS NOT NULL
          AND pDestino.localidad.id = :destinoId
          AND EXISTS (
              SELECT 1
              FROM Parada p2
              WHERE p2.viaje = v
                AND p2.orden < pDestino.orden
          )
        )
      )
      AND v.fechaHoraSalida >= COALESCE(:inicio, v.fechaHoraSalida)
      AND v.fechaHoraSalida <= COALESCE(:fin,    v.fechaHoraSalida)
    """)
    Page<Viaje> buscarViajesConFiltros(
        @Param("omnibusId")      Long omnibusId,
        @Param("origenId")       Long origenId,
        @Param("destinoId")      Long destinoId,
        @Param("inicio")         LocalDateTime inicio,
        @Param("fin")            LocalDateTime fin,
        Pageable pageable
    );

    List<Viaje> findByVentaDisponibleTrueAndFechaHoraSalidaLessThanEqual(LocalDateTime fechaLimite);

    // Estadísticas
    // ====== ENDPOINTS 10–12 ======
    @Query(""" 
    SELECT COUNT(a)
    FROM Viaje v
    JOIN v.asientos a
    WHERE v.fechaHoraSalida BETWEEN :desde AND :hasta
      AND (:origen IS NULL OR v.movimiento.origen.departamento = :origen)
      AND (:destino IS NULL OR v.movimiento.destino.departamento = :destino)""")
    long contarTotalAsientosVendibles(
            @Param("desde") LocalDateTime desde,
            @Param("hasta") LocalDateTime hasta,
            @Param("origen") TipoDepartamento origen,
            @Param("destino") TipoDepartamento destino
    );
}
