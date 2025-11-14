package proyecto2025.charruabus.Model;

import jakarta.persistence.*;
import lombok.*;

import java.util.List;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Omnibus {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String matricula;

    @Column(nullable = false)
    private int cantidadAsientos;

    @Column(nullable = false)
    private boolean activo = true;

    @OneToMany(mappedBy = "omnibus")
    private List<MovimientoOmnibus> movimientos;

    @OneToMany(mappedBy = "omnibus")
    private List<Asiento> asientos;
}
