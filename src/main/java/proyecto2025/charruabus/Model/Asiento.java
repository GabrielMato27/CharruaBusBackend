package proyecto2025.charruabus.Model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "ASIENTO")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Asiento {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private int numero;

    @ManyToOne
    @JoinColumn(name = "omnibus_id")
    private Omnibus omnibus;
}
