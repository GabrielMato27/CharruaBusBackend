package proyecto2025.charruabus.Model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "PARADA")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Parada {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private int orden;

    @Column(nullable = false)
    private LocalDateTime horaProgramada;

    @ManyToOne(optional = false)
    @JoinColumn(name = "viaje_id")
    private Viaje viaje;

    @ManyToOne(optional = false)
    @JoinColumn(name = "localidad_id")
    private Localidad localidad;
}
