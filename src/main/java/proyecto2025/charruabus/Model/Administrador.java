package proyecto2025.charruabus.Model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

@Data
@SuperBuilder
@AllArgsConstructor
@Entity
@Table(name = "ADMINISTRADOR")
@PrimaryKeyJoinColumn(name = "usuarioId")
@EqualsAndHashCode(callSuper = true)
public class Administrador extends Usuario {
}
