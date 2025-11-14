package proyecto2025.charruabus.Dto.Bulk;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class BulkResponseDto {
    private List<BulkLineResult> results = new ArrayList<>();
}