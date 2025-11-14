package proyecto2025.charruabus.Model;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(name = "VIAJE")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class Viaje {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private LocalDateTime fechaHoraSalida;

    @Column(nullable = false)
    private LocalDateTime fechaHoraLlegada;

    @Column(nullable = false)
    private BigDecimal precio;

    @Column(nullable = false)
    private int cantidadPasajesVendibles;

    @Column(nullable = false)
    private boolean ventaDisponible;

    @OneToOne(optional = false)
    @JoinColumn(name = "movimiento_id")
    private MovimientoOmnibus movimiento;

    @OneToMany(mappedBy = "viaje", cascade = CascadeType.ALL)
    @OrderBy("orden ASC")
    private List<Parada> paradas;

    @OneToMany(mappedBy = "viaje", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ViajeAsiento> asientos;

    @Transient
    public BigDecimal getPrecioPorTramo() {
        if (paradas == null || paradas.size() < 2) {
            return BigDecimal.ZERO;
        }

        int totalTramos = paradas.size() - 1;

        return precio
                .divide(BigDecimal.valueOf(totalTramos), 2, RoundingMode.HALF_UP);
    }

    @Transient
    public BigDecimal calcularPrecioEntre(Parada origen, Parada destino) {
        int ordenOrigen  = origen.getOrden();
        int ordenDestino = destino.getOrden();
        int tramos = ordenDestino - ordenOrigen;
        if (tramos <= 0) {
            return BigDecimal.ZERO;
        }
        return getPrecioPorTramo()
                .multiply(BigDecimal.valueOf(tramos))
                .setScale(2, RoundingMode.HALF_UP);
    }
}
