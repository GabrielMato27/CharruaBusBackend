package proyecto2025.charruabus.Model;

import jakarta.persistence.*;
import lombok.*;
import proyecto2025.charruabus.Type.TipoEstadoCompra;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(name="COMPRA")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Compra {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String paymentIntentId;
    private String orderId;
    private BigDecimal precioActual;
    private BigDecimal precioOriginal;
    private LocalDateTime fechaCompra;

    @ManyToOne(optional=false)
    private Cliente cliente;

    @ManyToOne
    private Vendedor vendedor;

    @OneToMany(mappedBy="compra", cascade=CascadeType.ALL)
    private List<Pasaje> pasajes;

    @Enumerated(EnumType.STRING)
    private TipoEstadoCompra estado;

    @Transient
    public boolean containsPasajesUsados() {
        if (pasajes == null) {
            return false;
        }
        return pasajes.stream().anyMatch(Pasaje::isUsado);
    }
}
