package proyecto2025.charruabus.Model;

import jakarta.persistence.*;
import lombok.*;
import proyecto2025.charruabus.Type.TipoTokenVerificacion;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Entity
@Builder
@Table(name = "VERIFICATION_TOKEN",
        indexes = @Index(name = "idx_verification_token", columnList = "token"))
public class VerificationToken {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "token", length = 1000, unique = true)
    private String token;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @ToString.Exclude
    @JoinColumn(name = "usuarioId")
    private Usuario usuario;

    @Column(nullable = false)
    private LocalDateTime fechaExpiracion;

    @Column(nullable = false)
    private boolean usado;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoTokenVerificacion tipo;
}