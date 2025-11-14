package proyecto2025.charruabus.Model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import proyecto2025.charruabus.Type.TipoDispositivo;
import proyecto2025.charruabus.Type.TipoToken;

import java.time.LocalDateTime;

@Builder
@Data
@AllArgsConstructor
@NoArgsConstructor
@Entity
@Table(name = "TOKEN",
        indexes = @Index(name = "idx_token", columnList = "token"))
public class Token {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "token", length = 500)
    private String token;

    private boolean revocado;
    private boolean esTokenRefresco;

    @Column(nullable = false, updatable = false)
    private LocalDateTime fechaEmision;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuarioId")
    private Usuario usuario;

    @Enumerated(EnumType.STRING)
    @Builder.Default
    private TipoToken tokenType = TipoToken.BEARER;

    @Enumerated(EnumType.STRING)
    private TipoDispositivo tipoDispositivo;

    @PrePersist
    private void prePersist() {
        this.fechaEmision = LocalDateTime.now();
    }
}
