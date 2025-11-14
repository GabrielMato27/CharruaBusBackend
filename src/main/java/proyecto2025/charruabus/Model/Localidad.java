package proyecto2025.charruabus.Model;

import jakarta.persistence.*;
import lombok.*;
import proyecto2025.charruabus.Type.TipoDepartamento;

@Entity
@Table(name = "LOCALIDAD")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Localidad {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nombre;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private TipoDepartamento departamento;

    public String getNombreDepartamento() {
        return this.departamento.name().replace('_', ' ') + " - " + this.nombre;
    }

    public String getDepartamentoSinGuion() {
        return this.departamento.name().replace('_', ' ');
    }
}
