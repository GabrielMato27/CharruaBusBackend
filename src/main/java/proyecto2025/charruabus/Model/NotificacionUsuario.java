package proyecto2025.charruabus.Model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import proyecto2025.charruabus.Type.TipoNotificacion;

import java.time.LocalDateTime;

@Entity
@Table(name = "NOTIFICACION_USUARIO")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(exclude = "cliente")
public class NotificacionUsuario {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @ToString.Exclude
    @JoinColumn(name = "clienteId")
    private Cliente cliente;

    private Long compraId;

    @Column(nullable = false)
    private String titulo;

    @Column(nullable = false)
    private String mensaje;

    @CreationTimestamp
    @Column(nullable = false)
    private LocalDateTime fecha;

    @Column(name = "timestamp", nullable = false, updatable = false)
    private Long timestamp;

    @Column(nullable = false)
    @Builder.Default
    private boolean leido = false;

    @Enumerated(EnumType.STRING)
    private TipoNotificacion tipo;

    @PrePersist
    private void onPersist() {
        if (timestamp == null) {
            timestamp = System.currentTimeMillis();
        }
    }
}
