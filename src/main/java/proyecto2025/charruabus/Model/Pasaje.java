package proyecto2025.charruabus.Model;

import jakarta.persistence.*;
import lombok.*;
import proyecto2025.charruabus.Type.TipoEstadoPasaje;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name="pasaje")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Pasaje {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "compra_id", nullable = false)
    private Compra compra;

    @ManyToOne(optional = true)
    @JoinColumn(name = "viaje_asiento_id", nullable = true)
    private ViajeAsiento viajeAsiento;

    @ManyToOne(optional = false)
    @JoinColumn(name = "parada_origen_id", nullable = false)
    private Parada paradaOrigen;

    @ManyToOne(optional = false)
    @JoinColumn(name = "parada_destino_id", nullable = false)
    private Parada paradaDestino;

    @Column(nullable = false)
    private BigDecimal precio;

    @Column(nullable = false)
    private BigDecimal descuento;

    @Column(nullable = false)
    private BigDecimal subtotal;

    @Enumerated(EnumType.STRING)
    TipoEstadoPasaje estadoPasaje;

    @OneToOne(mappedBy = "pasaje", cascade = CascadeType.ALL, fetch = FetchType.LAZY, orphanRemoval = true)
    private DevolucionPasaje devolucion;

    @Transient
    public boolean isUsado() {
        // Si el viaje ya salio, o la venta ya cerro, fue usado
        LocalDateTime salida = viajeAsiento.getViaje().getFechaHoraSalida();
        boolean ventaNoDisponible = !viajeAsiento.getViaje().isVentaDisponible();

        return ventaNoDisponible || LocalDateTime.now().isAfter(salida);
    }
}
