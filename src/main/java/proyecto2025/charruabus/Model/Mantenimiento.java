package proyecto2025.charruabus.Model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "MANTENIMIENTO")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Mantenimiento {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String motivo;

    @OneToOne(mappedBy = "mantenimiento")
    private MovimientoOmnibus movimiento;
}