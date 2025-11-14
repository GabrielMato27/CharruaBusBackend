package proyecto2025.charruabus.Model;

import jakarta.persistence.*;
import lombok.*;
import proyecto2025.charruabus.Type.TipoMovimientoOmnibus;

import java.time.LocalDateTime;

@Entity
@Table(name = "MOVIMIENTO_OMNIBUS")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class MovimientoOmnibus {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "omnibus_id")
    private Omnibus omnibus;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoMovimientoOmnibus tipo;

    @Column(nullable = false)
    private LocalDateTime fechaInicio;

    @Column(nullable = false)
    private LocalDateTime fechaFin;

    @ManyToOne
    @JoinColumn(name = "origen_id")
    private Localidad origen;

    @ManyToOne
    @JoinColumn(name = "destino_id")
    private Localidad destino;

    @OneToOne(cascade = CascadeType.ALL, orphanRemoval=true)
    @JoinColumn(name = "mantenimiento_id")
    private Mantenimiento mantenimiento;

    @OneToOne(mappedBy = "movimiento")
    private Viaje viaje;
}
