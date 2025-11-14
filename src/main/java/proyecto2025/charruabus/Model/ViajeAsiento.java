package proyecto2025.charruabus.Model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import proyecto2025.charruabus.Type.TipoEstadoAsiento;

@Entity
@Table(name = "VIAJE_ASIENTO")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ViajeAsiento {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "viaje_id", nullable = false)
    private Viaje viaje;

    @ManyToOne
    @JoinColumn(name = "asiento_id", nullable = false)
    private Asiento asiento;

    @Enumerated(EnumType.STRING)
    private TipoEstadoAsiento estado;
}
