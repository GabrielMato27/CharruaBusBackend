package proyecto2025.charruabus.Repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import proyecto2025.charruabus.Dto.Estadisticas.EstadisticaPasajeDto;
import proyecto2025.charruabus.Model.Pasaje;
import proyecto2025.charruabus.Type.TipoDepartamento;
import proyecto2025.charruabus.Type.TipoEstadoPasaje;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public interface PasajeRepository extends JpaRepository<Pasaje, Long> {

    List<Pasaje> findByCompraId(Long compraId);

    @Query("""
        SELECT p
        FROM Pasaje p
        WHERE p.compra.cliente.id = :clienteId
          AND (:estadosPasaje IS NULL OR p.estadoPasaje IN :estadosPasaje)
          AND CAST(p.viajeAsiento.viaje.fechaHoraSalida as date) >= COALESCE(:fechaSalidaDesde, CAST(p.viajeAsiento.viaje.fechaHoraSalida AS date))
          AND CAST(p.viajeAsiento.viaje.fechaHoraLlegada as date) <= COALESCE(:fechaSalidaHasta, CAST(p.viajeAsiento.viaje.fechaHoraLlegada AS date))
          AND (:origen IS NULL OR p.paradaOrigen.localidad.id = :origen)
          AND (:destino IS NULL OR p.paradaDestino.localidad.id = :destino)
        ORDER BY p.viajeAsiento.viaje.fechaHoraSalida ASC""")
    Page<Pasaje> buscarPorClienteConFiltros(
        @Param("clienteId") Long clienteId,
        @Param("estadosPasaje") List<TipoEstadoPasaje> estadosPasaje,
        @Param("fechaSalidaDesde") LocalDate fechaSalidaDesde,
        @Param("fechaSalidaHasta") LocalDate fechaSalidaHasta,
        @Param("origen") Long origenId,
        @Param("destino") Long destinoId,
        Pageable pageable
    );

    @Query("""
        SELECT p
        FROM Pasaje p
        WHERE p.viajeAsiento.viaje.id = :viajeId
          AND CAST(p.compra.fechaCompra AS date) >= COALESCE(:fechaDesde, CAST(p.compra.fechaCompra AS date))
          AND CAST(p.compra.fechaCompra AS date) <= COALESCE(:fechaHasta, CAST(p.compra.fechaCompra AS date))
          AND (:origenId IS NULL OR p.paradaOrigen.localidad.id = :origenId)
          AND (:destinoId IS NULL OR p.paradaDestino.localidad.id = :destinoId)
        AND (:numeroAsiento IS NULL OR p.viajeAsiento.asiento.numero = :numeroAsiento)
        AND (:estadosPasaje IS NULL OR p.estadoPasaje IN :estadosPasaje)""")
    Page<Pasaje> findByViajeIdConFiltros(
        @Param("viajeId") Long viajeId,
        @Param("numeroAsiento") Integer numeroAsiento,
        @Param("estadosPasaje") List<TipoEstadoPasaje> estadosPasaje,
        @Param("fechaDesde") LocalDate fechaDesde,
        @Param("fechaHasta") LocalDate fechaHasta,
        @Param("origenId") Long origenId,
        @Param("destinoId") Long destinoId,
        Pageable pageable
    );

    @Query("""
        SELECT p
        FROM Pasaje p
        WHERE p.viajeAsiento.viaje.id = :viajeId
    """)
    List<Pasaje> findByViajeId(@Param("viajeId") Long viajeId);

    @Query("""
        SELECT p 
        FROM Pasaje p 
        JOIN p.viajeAsiento.viaje v 
        WHERE p.compra.cliente.id = :clienteId
          AND p.estadoPasaje  = 'CONFIRMADO'
          AND v.fechaHoraSalida > :ahora""")
    List<Pasaje> findPasajesFuturosByCliente(
        @Param("clienteId") Long clienteId,
        @Param("ahora") LocalDateTime ahora
    );

    // Estadísticas
    // ====== ENDPOINTS 10–12 ======
    @Query(""" 
    SELECT COUNT(p)
    FROM Pasaje p
    JOIN p.viajeAsiento va
    JOIN va.viaje v
    WHERE p.estadoPasaje = 'CONFIRMADO'
      AND v.fechaHoraSalida BETWEEN :desde AND :hasta
      AND (:origen IS NULL OR v.movimiento.origen.departamento = :origen)
      AND (:destino IS NULL OR v.movimiento.destino.departamento = :destino)""")
    long contarTotalPasajesVendidos(
        @Param("desde") LocalDateTime desde,
        @Param("hasta") LocalDateTime hasta,
        @Param("origen") TipoDepartamento origen,
        @Param("destino") TipoDepartamento destino
    );

    @Query(""" 
    SELECT COUNT(p)
    FROM Pasaje p
    JOIN p.viajeAsiento va
    JOIN va.viaje v
    WHERE p.estadoPasaje = 'DEVUELTO'
      AND v.fechaHoraSalida BETWEEN :desde AND :hasta
      AND (:origen IS NULL OR v.movimiento.origen.departamento = :origen)
      AND (:destino IS NULL OR v.movimiento.destino.departamento = :destino)""")
    long contarTotalPasajesDevueltos(
        @Param("desde") LocalDateTime desde,
        @Param("hasta") LocalDateTime hasta,
        @Param("origen") TipoDepartamento origen,
        @Param("destino") TipoDepartamento destino
    );

    // ====== ENDPOINT 13 ======
    @Query("""
    SELECT new proyecto2025.charruabus.Dto.Estadisticas.EstadisticaPasajeDto(
        CAST(v.movimiento.destino.departamento AS string), COUNT(p), 0L, null, null
    )
    FROM Pasaje p
    JOIN p.viajeAsiento va
    JOIN va.viaje v
    WHERE p.estadoPasaje = 'CONFIRMADO'
      AND v.fechaHoraSalida BETWEEN :desde AND :hasta
      AND (:origen IS NULL OR v.movimiento.origen.departamento = :origen)
    GROUP BY v.movimiento.destino.departamento
    ORDER BY 
        CASE WHEN :ordenarPor = 'vendidos' AND :asc = true THEN COUNT(p) END ASC,
        CASE WHEN :ordenarPor = 'vendidos' AND :asc = false THEN COUNT(p) END DESC,
        CASE WHEN :ordenarPor = 'destino' AND :asc = true THEN CAST(v.movimiento.destino.departamento AS string) END ASC,
        CASE WHEN :ordenarPor = 'destino' AND :asc = false THEN CAST(v.movimiento.destino.departamento AS string) END DESC""")
    Page<EstadisticaPasajeDto> contarAgrupadoPorDestinoPageable(
        @Param("desde") LocalDateTime desde,
        @Param("hasta") LocalDateTime hasta,
        @Param("origen") TipoDepartamento origen,
        @Param("ordenarPor") String ordenarPor,
        @Param("asc") boolean asc,
        Pageable pageable
    );

    // ====== ENDPOINTS 14 y 15 ======
    @Query("""
    SELECT new proyecto2025.charruabus.Dto.Estadisticas.EstadisticaPasajeDto(
        CAST(v.movimiento.destino.departamento AS string), COUNT(p), 0L, null, null
    )
    FROM Pasaje p
    JOIN p.viajeAsiento va
    JOIN va.viaje v
    WHERE p.estadoPasaje = 'CONFIRMADO'
      AND v.fechaHoraSalida BETWEEN :desde AND :hasta
      AND (:origen IS NULL OR v.movimiento.origen.departamento = :origen)
    GROUP BY v.movimiento.destino.departamento
    ORDER BY 
        CASE WHEN :ordenarPor = 'vendidos' AND :asc = true THEN COUNT(p) END ASC,
        CASE WHEN :ordenarPor = 'vendidos' AND :asc = false THEN COUNT(p) END DESC,
        CASE WHEN :ordenarPor = 'destino' AND :asc = true THEN CAST(v.movimiento.destino.departamento AS string) END ASC,
        CASE WHEN :ordenarPor = 'destino' AND :asc = false THEN CAST(v.movimiento.destino.departamento AS string) END DESC""")
    List<EstadisticaPasajeDto> contarAgrupadoPorDestinoOrdenado(
        @Param("desde") LocalDateTime desde,
        @Param("hasta") LocalDateTime hasta,
        @Param("origen") TipoDepartamento origen,
        @Param("ordenarPor") String ordenarPor,
        @Param("asc") boolean asc
    );
}

