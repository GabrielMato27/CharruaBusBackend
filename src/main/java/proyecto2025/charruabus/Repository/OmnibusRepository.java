package proyecto2025.charruabus.Repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import proyecto2025.charruabus.Model.Omnibus;
import proyecto2025.charruabus.Type.TipoMovimientoOmnibus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface OmnibusRepository extends JpaRepository<Omnibus, Long> {
    Optional<Omnibus> findByIdAndActivoTrue(Long id);

    boolean existsByMatricula(String matricula);

    @Query(
            value = """
        SELECT o
        FROM Omnibus o
        JOIN MovimientoOmnibus m
          ON m.omnibus = o
         AND m.tipo IN :tiposViaje
         AND m.fechaFin = (
             SELECT MAX(m2.fechaFin)
             FROM MovimientoOmnibus m2
             WHERE m2.omnibus = o
               AND m2.tipo    IN :tiposViaje
               AND m2.fechaFin <= :fechaSalida
         )
        WHERE o.activo = TRUE
          AND o.cantidadAsientos >= :minAsientos
          AND m.destino.id     = :origenId
          AND NOT EXISTS (
            SELECT 1
            FROM MovimientoOmnibus mo2
            WHERE mo2.omnibus    = o
              AND mo2.fechaInicio <= :fechaLlegada
              AND mo2.fechaFin    >= :fechaSalida
          )
      """,
            countQuery = """
        SELECT COUNT(o)
        FROM Omnibus o
        JOIN MovimientoOmnibus m
          ON m.omnibus = o
         AND m.tipo IN :tiposViaje
         AND m.fechaFin = (
             SELECT MAX(m2.fechaFin)
             FROM MovimientoOmnibus m2
             WHERE m2.omnibus = o
               AND m2.tipo    IN :tiposViaje
               AND m2.fechaFin <= :fechaSalida
         )
        WHERE o.activo = TRUE
          AND o.cantidadAsientos >= :minAsientos
          AND m.destino.id     = :origenId
          AND NOT EXISTS (
            SELECT 1
            FROM MovimientoOmnibus mo2
            WHERE mo2.omnibus    = o
              AND mo2.fechaInicio <= :fechaLlegada
              AND mo2.fechaFin    >= :fechaSalida
          )
      """
    )
    Page<Omnibus> findDisponibles(
            @Param("origenId") Long origenId,
            @Param("fechaSalida") LocalDateTime fechaSalida,
            @Param("fechaLlegada") LocalDateTime fechaLlegada,
            @Param("tiposViaje") List<TipoMovimientoOmnibus> tiposViaje,
            @Param("minAsientos") int minAsientos,
            Pageable pageable
    );

    @Query(
            value = """
        SELECT o
        FROM Omnibus o
        WHERE 
          (:matricula   IS NULL OR LOWER(o.matricula)      LIKE LOWER(CONCAT('%',CAST(:matricula AS string),'%')))
          AND o.cantidadAsientos BETWEEN :minAsientos AND :maxAsientos
          AND (:activo      IS NULL OR o.activo             = :activo)
      """,
            countQuery = """
        SELECT COUNT(o)
        FROM Omnibus o
        WHERE 
          (:matricula   IS NULL OR LOWER(o.matricula)      LIKE LOWER(CONCAT('%',CAST(:matricula AS string),'%')))
          AND o.cantidadAsientos BETWEEN :minAsientos AND :maxAsientos
          AND (:activo      IS NULL OR o.activo             = :activo)
      """
    )
    Page<Omnibus> filtrarOmnibusSinFechas(
        @Param("matricula")   String matricula,
        @Param("minAsientos") Integer minAsientos,
        @Param("maxAsientos") Integer maxAsientos,
        @Param("activo")      Boolean activo,
        Pageable pageable
    );

    @Query(
            value = """
        SELECT o
        FROM Omnibus o
        WHERE (:matricula       IS NULL    OR LOWER(o.matricula) LIKE LOWER(CONCAT('%',CAST(:matricula AS string),'%')))
          AND o.cantidadAsientos BETWEEN :minAsientos AND :maxAsientos
          AND (:activo          IS NULL    OR o.activo = :activo)
          AND o.activo = TRUE
          AND EXISTS (
            SELECT m
            FROM MovimientoOmnibus m
            WHERE m.omnibus   = o
              AND m.tipo      IN :tiposViaje
              AND m.fechaFin  = (
                SELECT MAX(m2.fechaFin)
                FROM MovimientoOmnibus m2
                WHERE m2.omnibus  = o
                  AND m2.tipo     IN :tiposViaje
                  AND m2.fechaFin <= :fechaHoraSalida
              )
              AND (:localidadId IS NULL OR m.destino.id = :localidadId)
          )
          AND NOT EXISTS (
            SELECT mo2
            FROM MovimientoOmnibus mo2
            WHERE mo2.omnibus    = o
              AND mo2.fechaInicio <= :fechaHoraLlegada
              AND mo2.fechaFin    >= :fechaHoraSalida
          )
      """,
            countQuery = """
        SELECT COUNT(o)
        FROM Omnibus o
        WHERE (:matricula       IS NULL    OR LOWER(o.matricula) LIKE LOWER(CONCAT('%',CAST(:matricula AS string),'%')))
          AND o.cantidadAsientos BETWEEN :minAsientos AND :maxAsientos
          AND (:activo          IS NULL    OR o.activo = :activo)
          AND o.activo = TRUE
          AND EXISTS (
            SELECT m
            FROM MovimientoOmnibus m
            WHERE m.omnibus   = o
              AND m.tipo      IN :tiposViaje
              AND m.fechaFin  = (
                SELECT MAX(m2.fechaFin)
                FROM MovimientoOmnibus m2
                WHERE m2.omnibus  = o
                  AND m2.tipo     IN :tiposViaje
                  AND m2.fechaFin <= :fechaHoraSalida
              )
              AND (:localidadId IS NULL OR m.destino.id = :localidadId)
          )
          AND NOT EXISTS (
            SELECT mo2
            FROM MovimientoOmnibus mo2
            WHERE mo2.omnibus    = o
              AND mo2.fechaInicio <= :fechaHoraLlegada
              AND mo2.fechaFin    >= :fechaHoraSalida
          )
      """
    )
    Page<Omnibus> filtrarOmnibusConFechas(
        @Param("matricula")        String matricula,
        @Param("minAsientos")      Integer minAsientos,
        @Param("maxAsientos")      Integer maxAsientos,
        @Param("activo")           Boolean activo,
        @Param("localidadId")      Long localidadId,
        @Param("fechaHoraSalida")  LocalDateTime fechaHoraSalida,
        @Param("fechaHoraLlegada") LocalDateTime fechaHoraLlegada,
        @Param("tiposViaje")       List<TipoMovimientoOmnibus> tiposViaje,
        Pageable pageable
    );

    @Query("""
      SELECT o
      FROM Omnibus o
      LEFT JOIN FETCH o.asientos a
      WHERE o.id = :id
    """)
    Optional<Omnibus> findByIdFetchAsientos(Long id);

}