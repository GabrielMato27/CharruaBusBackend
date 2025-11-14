package proyecto2025.charruabus.Model;

import jakarta.persistence.Entity;
import jakarta.persistence.PrimaryKeyJoinColumn;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

@Data
@SuperBuilder
@AllArgsConstructor
@Entity
@Table(name = "VENDEDOR")
@PrimaryKeyJoinColumn(name = "usuarioId")
@EqualsAndHashCode(callSuper = true)
public class Vendedor extends Usuario {
}
