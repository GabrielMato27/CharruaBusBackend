package proyecto2025.charruabus.Dto.Bulk;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class BulkLineResult {
    private int fila;
    private boolean creado;
    private String mensaje;
}