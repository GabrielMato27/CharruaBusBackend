package proyecto2025.charruabus.Repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import proyecto2025.charruabus.Model.Compra;
import proyecto2025.charruabus.Type.TipoEstadoCompra;
import proyecto2025.charruabus.Type.TipoEstadoPasaje;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CompraRepository extends JpaRepository<Compra, Long> {
    Optional<Compra> findByOrderId(String orderId);

    @EntityGraph(attributePaths = {
            "cliente",
            "pasajes",
            "pasajes.paradaOrigen.localidad",
            "pasajes.paradaDestino.localidad",
            "pasajes.viajeAsiento.asiento",
    })
    @Query("""
        SELECT c 
        FROM Compra c 
        WHERE c.cliente.id = :clienteId
          AND (:estados  IS NULL OR c.estado IN :estados)
          AND CAST(c.fechaCompra as date) >= COALESCE(:fechaDesde, CAST(c.fechaCompra AS date))
          AND CAST(c.fechaCompra as date) <= COALESCE(:fechaHasta, CAST(c.fechaCompra AS date))
          AND (:montoMin IS NULL OR c.precioActual >= :montoMin)
          AND (:montoMax IS NULL OR c.precioActual <= :montoMax)
        """)
    Page<Compra> buscarPorClienteConFiltros(
            @Param("clienteId") Long clienteId,
            @Param("estados") List<TipoEstadoCompra> estados,
            @Param("fechaDesde") LocalDate fechaDesde,
            @Param("fechaHasta") LocalDate fechaHasta,
            @Param("montoMin") BigDecimal montoMin,
            @Param("montoMax") BigDecimal montoMax,
            Pageable pageable
    );

    @Query("""
        SELECT c 
        FROM Compra c 
        WHERE c.cliente.id = :clienteId
          AND (:estados  IS NULL OR c.estado IN :estados)
          AND (:montoMin IS NULL OR c.precioActual >= :montoMin)
          AND (:montoMax IS NULL OR c.precioActual <= :montoMax)
        """)
    Page<Compra> buscarPorClienteConFiltrosSinFechas(
            @Param("clienteId") Long clienteId,
            @Param("estados") List<TipoEstadoCompra> estados,
            @Param("montoMin") BigDecimal montoMin,
            @Param("montoMax") BigDecimal montoMax,
            Pageable pageable
    );

    @Query("""
        SELECT c 
        FROM Compra c 
        WHERE (:estados  IS NULL OR c.estado IN :estados)
          AND CAST(c.fechaCompra as date) >= COALESCE(:fechaDesde, CAST(c.fechaCompra AS date))
          AND CAST(c.fechaCompra as date) <= COALESCE(:fechaHasta, CAST(c.fechaCompra AS date))
          AND (:montoMin IS NULL OR c.precioActual >= :montoMin)
          AND (:montoMax IS NULL OR c.precioActual <= :montoMax)
        """)
    Page<Compra> buscaConFiltros(
            @Param("estados") List<TipoEstadoCompra> estados,
            @Param("fechaDesde") LocalDate fechaDesde,
            @Param("fechaHasta") LocalDate fechaHasta,
            @Param("montoMin") BigDecimal montoMin,
            @Param("montoMax") BigDecimal montoMax,
            Pageable pageable
    );

    @Query("""
        SELECT c 
        FROM Compra c 
        WHERE (:estados  IS NULL OR c.estado IN :estados)
          AND (:montoMin IS NULL OR c.precioActual >= :montoMin)
          AND (:montoMax IS NULL OR c.precioActual <= :montoMax)
        """)
    Page<Compra> buscarConFiltrosSinFechas(
            @Param("estados") List<TipoEstadoCompra> estados,
            @Param("montoMin") BigDecimal montoMin,
            @Param("montoMax") BigDecimal montoMax,
            Pageable pageable
    );

    @Query("""
      SELECT DISTINCT c
      FROM Compra c
      JOIN c.pasajes p
      JOIN p.viajeAsiento va
      WHERE c.estado = :estado
        AND va.viaje.id IN :viajeIds
    """)
    List<Compra> findPendientesPorViajes(
            @Param("estado") TipoEstadoCompra estado,
            @Param("viajeIds") Collection<Long> viajeIds
    );

    @Query("""
      SELECT DISTINCT c
      FROM Compra c
      JOIN c.pasajes p
      JOIN p.viajeAsiento va
      WHERE c.estado = :compraEstado
        AND p.estadoPasaje = :pasajeEstado
        AND va.viaje.id IN :viajeIds
    """)
        List<Compra> findComprasConPasajesConfirmados(
                @Param("compraEstado") TipoEstadoCompra compraEstado,
                @Param("pasajeEstado") TipoEstadoPasaje pasajeEstado,
                @Param("viajeIds")      Collection<Long>   viajeIds
        );

    @Query("""
        SELECT c FROM Compra c
        WHERE c.estado = 'PENDIENTE'
          AND c.fechaCompra <= :fechaLimite
    """)
    List<Compra> findComprasPendientesExpiradas(@Param("fechaLimite") LocalDateTime fechaLimite);

    // Estadísticas
    // ====== ENDPOINT 17, 20 y 21 - Estadísticas de compras por cliente y Exportar compras por Cliente CSV y PDF ======
    @Query("""
        SELECT c.cliente.email, COUNT(p), SUM(p.subtotal)
        FROM Compra c
        JOIN c.pasajes p
        WHERE c.fechaCompra BETWEEN :desde AND :hasta
          AND p.estadoPasaje = 'CONFIRMADO'
        GROUP BY c.cliente.email
        ORDER BY SUM(p.subtotal) DESC""")
    List<Object[]> obtenerEstadisticasComprasClientes(
        @Param("desde") LocalDateTime desde,
        @Param("hasta") LocalDateTime hasta
    );
}

