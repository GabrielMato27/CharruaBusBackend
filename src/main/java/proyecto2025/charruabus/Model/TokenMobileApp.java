package proyecto2025.charruabus.Model;

import jakarta.persistence.*;
import lombok.*;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Entity
@Builder
@Table(name = "TOKEN_MOBILE_APP",
        indexes = @Index(name = "idx_token_mob", columnList = "token"))
public class TokenMobileApp {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "token", length = 1000, unique = true)
    private String token;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @ToString.Exclude
    @JoinColumn(name = "clienteId")
    private Cliente cliente;
}
