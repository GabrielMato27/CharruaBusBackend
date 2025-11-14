package proyecto2025.charruabus.Model;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import proyecto2025.charruabus.Type.TipoCategoriaCliente;

import java.util.List;

@Getter
@Setter
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@Entity
@Table(name = "CLIENTE")
@PrimaryKeyJoinColumn(name = "usuarioId")
@EqualsAndHashCode(callSuper = true)
public class Cliente extends Usuario {
    @Enumerated(EnumType.STRING)
    private TipoCategoriaCliente situacionLaboral;

    @OneToMany
    private List<TokenMobileApp> tokensMobile;

    @OneToMany
    private List<NotificacionUsuario> notificaciones;
}
