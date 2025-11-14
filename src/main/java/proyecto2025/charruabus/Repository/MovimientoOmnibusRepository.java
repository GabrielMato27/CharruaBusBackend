package proyecto2025.charruabus.Repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import proyecto2025.charruabus.Dto.Estadisticas.EstadisticaOmnibusDto;
import proyecto2025.charruabus.Dto.Estadisticas.EstadisticaViajePorDepartamentoDto;
import proyecto2025.charruabus.Model.MovimientoOmnibus;
import proyecto2025.charruabus.Type.TipoDepartamento;
import proyecto2025.charruabus.Type.TipoMovimientoOmnibus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface MovimientoOmnibusRepository extends JpaRepository<MovimientoOmnibus, Long> {

    List<MovimientoOmnibus> findByOmnibusIdAndFechaFinGreaterThanEqualAndFechaInicioLessThanEqual(
        Long omnibusId,LocalDateTime inicio,LocalDateTime fin);

    boolean existsByOmnibusIdAndFechaInicioAfter(Long omnibusId, LocalDateTime fecha);

    Optional<MovimientoOmnibus> findFirstByOmnibusIdAndTipoInAndFechaFinBeforeOrderByFechaFinDesc(
        Long omnibusId,List<TipoMovimientoOmnibus> tipos,LocalDateTime fechaFin);

    List<MovimientoOmnibus> findByOmnibusIdAndTipoInAndFechaInicioAfterAndOrigenIdNotOrderByFechaInicioAsc(
        Long omnibusId,List<TipoMovimientoOmnibus> tipos,LocalDateTime fechaInicioAfter,Long expectedOriginId);

    @Query("""
      SELECT m
      FROM MovimientoOmnibus m
      WHERE m.omnibus.id = :omnibusId
        AND m.fechaInicio >= COALESCE(:fechaDesde, m.fechaInicio)
        AND m.fechaInicio    <= COALESCE(:fechaHasta,  m.fechaInicio)
        AND (:tipo  IS NULL OR m.tipo IN :tipo)
        AND (:origenId IS NULL OR m.origen.id = :origenId)
        AND (:destinoId IS NULL OR m.destino.id = :destinoId)
      """)
    Page<MovimientoOmnibus> findViajesPorOmnibusConFiltros(
        @Param("omnibusId") Long omnibusId,
        @Param("fechaDesde") LocalDateTime fechaDesde,
        @Param("fechaHasta") LocalDateTime fechaHasta,
        @Param("tipo") List<TipoMovimientoOmnibus> tipo,
        @Param("origenId") Long origenId,
        @Param("destinoId") Long destinoId,
        Pageable pageable
    );

    // ====== ESTADÍSTICAS =====
    // ====== ENDPOINT 1 - /viajes/departamento (pantalla paginada) ======
    @Query("""
    SELECT new proyecto2025.charruabus.Dto.Estadisticas.EstadisticaViajePorDepartamentoDto(
        CAST(m.destino.departamento AS string), COUNT(m))
    FROM MovimientoOmnibus m
    WHERE m.tipo = 'VIAJE'
      AND m.fechaInicio BETWEEN :desde AND :hasta
      AND (:origen IS NULL OR m.origen.departamento = :origen)
    GROUP BY m.destino.departamento
    ORDER BY 
        CASE WHEN :ordenarPor = 'cantidadViajes' AND :asc = true THEN COUNT(m) END ASC,
        CASE WHEN :ordenarPor = 'cantidadViajes' AND :asc = false THEN COUNT(m) END DESC,
        CASE WHEN :ordenarPor = 'departamento' AND :asc = true THEN CAST(m.destino.departamento AS string) END ASC,
        CASE WHEN :ordenarPor = 'departamento' AND :asc = false THEN CAST(m.destino.departamento AS string) END DESC
    """)
    Page<EstadisticaViajePorDepartamentoDto> contarViajesAgrupadoPorDestinoPageable(
            @Param("desde") LocalDateTime desde,
            @Param("hasta") LocalDateTime hasta,
            @Param("origen") TipoDepartamento origen,
            @Param("ordenarPor") String ordenarPor,
            @Param("asc") boolean asc,
            Pageable pageable
    );

    @Query("""
    SELECT new proyecto2025.charruabus.Dto.Estadisticas.EstadisticaViajePorDepartamentoDto(
        CAST(m.origen.departamento AS string), COUNT(m))
    FROM MovimientoOmnibus m
    WHERE m.tipo = 'VIAJE'
      AND m.fechaInicio BETWEEN :desde AND :hasta
      AND (:destino IS NULL OR m.destino.departamento = :destino)
    GROUP BY m.origen.departamento
    ORDER BY 
        CASE WHEN :ordenarPor = 'cantidadViajes' AND :asc = true THEN COUNT(m) END ASC,
        CASE WHEN :ordenarPor = 'cantidadViajes' AND :asc = false THEN COUNT(m) END DESC,
        CASE WHEN :ordenarPor = 'departamento' AND :asc = true THEN CAST(m.origen.departamento AS string) END ASC,
        CASE WHEN :ordenarPor = 'departamento' AND :asc = false THEN CAST(m.origen.departamento AS string) END DESC
    """)
    Page<EstadisticaViajePorDepartamentoDto> contarViajesAgrupadoPorOrigenPageable(
            @Param("desde") LocalDateTime desde,
            @Param("hasta") LocalDateTime hasta,
            @Param("destino") TipoDepartamento destino,
            @Param("ordenarPor") String ordenarPor,
            @Param("asc") boolean asc,
            Pageable pageable
    );

    @Query("""
    SELECT new proyecto2025.charruabus.Dto.Estadisticas.EstadisticaViajePorDepartamentoDto(
        'TODOS', COUNT(m))
    FROM MovimientoOmnibus m
    WHERE m.tipo = 'VIAJE'
      AND m.fechaInicio BETWEEN :desde AND :hasta
    """)
    Page<EstadisticaViajePorDepartamentoDto> contarViajesTotalesPageable(
            @Param("desde") LocalDateTime desde,
            @Param("hasta") LocalDateTime hasta,
            @Param("ordenarPor") String ordenarPor,
            @Param("asc") boolean asc,
            Pageable pageable
    );

    // ====== ENDPOINTS 2 y 3 - /viajes/departamento/export/csv y /export/pdf ======
    @Query("""
    SELECT COUNT(m)
    FROM MovimientoOmnibus m
    WHERE m.tipo = 'VIAJE'
      AND m.fechaInicio BETWEEN :desde AND :hasta
      AND m.origen.departamento = :origen
      AND m.destino.departamento = :destino
    """)
    long contarViajesEntreDepartamentos(
            @Param("desde") LocalDateTime desde,
            @Param("hasta") LocalDateTime hasta,
            @Param("origen") TipoDepartamento origen,
            @Param("destino") TipoDepartamento destino
    );

    @Query("""
    SELECT new proyecto2025.charruabus.Dto.Estadisticas.EstadisticaViajePorDepartamentoDto(
        CAST(m.destino.departamento AS string), COUNT(m))
    FROM MovimientoOmnibus m
    WHERE m.tipo = 'VIAJE'
      AND m.fechaInicio BETWEEN :desde AND :hasta
      AND (:origen IS NULL OR m.origen.departamento = :origen)
    GROUP BY m.destino.departamento
    ORDER BY 
        CASE WHEN :ordenarPor = 'cantidadViajes' AND :asc = true THEN COUNT(m) END ASC,
        CASE WHEN :ordenarPor = 'cantidadViajes' AND :asc = false THEN COUNT(m) END DESC,
        CASE WHEN :ordenarPor = 'departamento' AND :asc = true THEN CAST(m.destino.departamento AS string) END ASC,
        CASE WHEN :ordenarPor = 'departamento' AND :asc = false THEN CAST(m.destino.departamento AS string) END DESC
    """)
    List<EstadisticaViajePorDepartamentoDto> contarViajesAgrupadoPorDestinoOrdenado(
            @Param("desde") LocalDateTime desde,
            @Param("hasta") LocalDateTime hasta,
            @Param("origen") TipoDepartamento origen,
            @Param("ordenarPor") String ordenarPor,
            @Param("asc") boolean asc
    );

    @Query("""
    SELECT new proyecto2025.charruabus.Dto.Estadisticas.EstadisticaViajePorDepartamentoDto(
        CAST(m.origen.departamento AS string), COUNT(m))
    FROM MovimientoOmnibus m
    WHERE m.tipo = 'VIAJE'
      AND m.fechaInicio BETWEEN :desde AND :hasta
      AND (:destino IS NULL OR m.destino.departamento = :destino)
    GROUP BY m.origen.departamento
    ORDER BY 
        CASE WHEN :ordenarPor = 'cantidadViajes' AND :asc = true THEN COUNT(m) END ASC,
        CASE WHEN :ordenarPor = 'cantidadViajes' AND :asc = false THEN COUNT(m) END DESC,
        CASE WHEN :ordenarPor = 'departamento' AND :asc = true THEN CAST(m.origen.departamento AS string) END ASC,
        CASE WHEN :ordenarPor = 'departamento' AND :asc = false THEN CAST(m.origen.departamento AS string) END DESC
    """)
    List<EstadisticaViajePorDepartamentoDto> contarViajesAgrupadoPorOrigenOrdenado(
            @Param("desde") LocalDateTime desde,
            @Param("hasta") LocalDateTime hasta,
            @Param("destino") TipoDepartamento destino,
            @Param("ordenarPor") String ordenarPor,
            @Param("asc") boolean asc
    );

    @Query("""
    SELECT new proyecto2025.charruabus.Dto.Estadisticas.EstadisticaViajePorDepartamentoDto(
        'TODOS', COUNT(m))
    FROM MovimientoOmnibus m
    WHERE m.tipo = 'VIAJE'
      AND m.fechaInicio BETWEEN :desde AND :hasta
    """)
    List<EstadisticaViajePorDepartamentoDto> contarViajesTotalesOrdenado(
            @Param("desde") LocalDateTime desde,
            @Param("hasta") LocalDateTime hasta
    );

    // ====== ENDPOINT 5 - /omnibus/mantenimientos (pantalla paginada) ======
    @Query("""
    SELECT new proyecto2025.charruabus.Dto.Estadisticas.EstadisticaOmnibusDto(
        m.omnibus.matricula, COUNT(m))
    FROM MovimientoOmnibus m
    WHERE m.tipo = 'MANTENIMIENTO'
      AND m.fechaInicio BETWEEN :desde AND :hasta
    GROUP BY m.omnibus.matricula
    ORDER BY 
        CASE WHEN :ordenarPor = 'cantidad' AND :asc = true THEN COUNT(m) END ASC,
        CASE WHEN :ordenarPor = 'cantidad' AND :asc = false THEN COUNT(m) END DESC,
        CASE WHEN :ordenarPor = 'matricula' AND :asc = true THEN m.omnibus.matricula END ASC,
        CASE WHEN :ordenarPor = 'matricula' AND :asc = false THEN m.omnibus.matricula END DESC
    """)
    Page<EstadisticaOmnibusDto> contarMantenimientosPorOmnibusPageable(
            @Param("desde") LocalDateTime desde,
            @Param("hasta") LocalDateTime hasta,
            @Param("ordenarPor") String ordenarPor,
            @Param("asc") boolean asc,
            Pageable pageable
    );

    // ====== ENDPOINT 4 - /omnibus/viajes (pantalla paginada) ======
    @Query("""
    SELECT new proyecto2025.charruabus.Dto.Estadisticas.EstadisticaOmnibusDto(
        m.omnibus.matricula, COUNT(m))
    FROM MovimientoOmnibus m
    WHERE m.tipo = 'VIAJE'
      AND m.fechaInicio BETWEEN :desde AND :hasta
    GROUP BY m.omnibus.matricula
    ORDER BY 
        CASE WHEN :ordenarPor = 'cantidad' AND :asc = true THEN COUNT(m) END ASC,
        CASE WHEN :ordenarPor = 'cantidad' AND :asc = false THEN COUNT(m) END DESC,
        CASE WHEN :ordenarPor = 'matricula' AND :asc = true THEN m.omnibus.matricula END ASC,
        CASE WHEN :ordenarPor = 'matricula' AND :asc = false THEN m.omnibus.matricula END DESC
    """)
    Page<EstadisticaOmnibusDto> contarViajesPorOmnibusPageable(
            @Param("desde") LocalDateTime desde,
            @Param("hasta") LocalDateTime hasta,
            @Param("ordenarPor") String ordenarPor,
            @Param("asc") boolean asc,
            Pageable pageable
    );

    // ====== ENDPOINTS 6 y 7 - /omnibus/viajes/export/csv y /export/pdf ======
    @Query("""
    SELECT new proyecto2025.charruabus.Dto.Estadisticas.EstadisticaOmnibusDto(
        m.omnibus.matricula, COUNT(m))
    FROM MovimientoOmnibus m
    WHERE m.tipo = 'VIAJE'
      AND m.fechaInicio BETWEEN :desde AND :hasta
    GROUP BY m.omnibus.matricula
    ORDER BY 
        CASE WHEN :ordenarPor = 'cantidad' AND :asc = true THEN COUNT(m) END ASC,
        CASE WHEN :ordenarPor = 'cantidad' AND :asc = false THEN COUNT(m) END DESC,
        CASE WHEN :ordenarPor = 'matricula' AND :asc = true THEN m.omnibus.matricula END ASC,
        CASE WHEN :ordenarPor = 'matricula' AND :asc = false THEN m.omnibus.matricula END DESC
    """)
    List<EstadisticaOmnibusDto> contarViajesPorOmnibusOrdenado(
            @Param("desde") LocalDateTime desde,
            @Param("hasta") LocalDateTime hasta,
            @Param("ordenarPor") String ordenarPor,
            @Param("asc") boolean asc
    );

    // ====== ENDPOINTS 8 y 9 - /omnibus/mantenimientos/export/csv y /export/pdf ======
    @Query("""
    SELECT new proyecto2025.charruabus.Dto.Estadisticas.EstadisticaOmnibusDto(
        m.omnibus.matricula, COUNT(m))
    FROM MovimientoOmnibus m
    WHERE m.tipo = 'MANTENIMIENTO'
      AND m.fechaInicio BETWEEN :desde AND :hasta
    GROUP BY m.omnibus.matricula
    ORDER BY 
        CASE WHEN :ordenarPor = 'cantidad' AND :asc = true THEN COUNT(m) END ASC,
        CASE WHEN :ordenarPor = 'cantidad' AND :asc = false THEN COUNT(m) END DESC,
        CASE WHEN :ordenarPor = 'matricula' AND :asc = true THEN m.omnibus.matricula END ASC,
        CASE WHEN :ordenarPor = 'matricula' AND :asc = false THEN m.omnibus.matricula END DESC
    """)
    List<EstadisticaOmnibusDto> contarMantenimientosPorOmnibusOrdenado(
            @Param("desde") LocalDateTime desde,
            @Param("hasta") LocalDateTime hasta,
            @Param("ordenarPor") String ordenarPor,
            @Param("asc") boolean asc
    );
}

