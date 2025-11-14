package proyecto2025.charruabus.Model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "DEVOLUCION_PASAJE")
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class DevolucionPasaje {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private BigDecimal montoReintegrado;
    private LocalDateTime fechaDevolucion;
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pasaje_id", nullable = false, unique = true)
    private Pasaje pasaje;
}