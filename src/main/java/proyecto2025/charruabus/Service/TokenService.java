package proyecto2025.charruabus.Service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.util.Collections;
import java.util.Comparator;
import proyecto2025.charruabus.Dto.Estadisticas.EstadisticaLogueosDto;
import proyecto2025.charruabus.Repository.TokenRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class TokenService {

    private final TokenRepository tokenRepository;

    // Estadísticas
    // 22 - Paginar logueos
    public Page<EstadisticaLogueosDto> obtenerEstadisticaLogueosPageable(
            LocalDate fechaInicio, LocalDate fechaFin,
            String ordenarPor, boolean ascendente,
            Pageable pageable
    ) {
        LocalDateTime desde = (fechaInicio != null) ? fechaInicio.atStartOfDay() : LocalDate.of(2000, 1, 1).atStartOfDay();
        LocalDateTime hasta = (fechaFin != null) ? fechaFin.atTime(LocalTime.MAX) : LocalDate.now().atTime(LocalTime.MAX);

        List<EstadisticaLogueosDto> lista = tokenRepository
                .contarLogueosPorUsuario(desde, hasta)
                .stream()
                .map(obj -> new EstadisticaLogueosDto(
                        (String) obj[0],
                        ((Number) obj[1]).longValue()
                ))
                .toList();

        Comparator<EstadisticaLogueosDto> comparator;
        switch (ordenarPor) {
            case "cantidadLogueos" -> comparator = Comparator.comparing(EstadisticaLogueosDto::getCantidadLogueos);
            case "email" -> comparator = Comparator.comparing(EstadisticaLogueosDto::getEmail, String.CASE_INSENSITIVE_ORDER);
            default -> comparator = Comparator.comparing(EstadisticaLogueosDto::getEmail, String.CASE_INSENSITIVE_ORDER);
        }

        if (!ascendente) {
            comparator = comparator.reversed();
        }

        List<EstadisticaLogueosDto> ordenada = lista.stream()
                .sorted(comparator)
                .toList();

        int start = (int) pageable.getOffset();
        int end = Math.min(start + pageable.getPageSize(), ordenada.size());

        if (start >= ordenada.size()) {
            return new PageImpl<>(Collections.emptyList(), pageable, ordenada.size());
        }

        List<EstadisticaLogueosDto> subLista = ordenada.subList(start, end);

        return new PageImpl<>(subLista, pageable, ordenada.size());
    }

    // 23, 24 - Exportar lista completa
    public List<EstadisticaLogueosDto> obtenerEstadisticaLogueos(
            LocalDate fechaInicio, LocalDate fechaFin
    ) {
        LocalDateTime desde = (fechaInicio != null) ? fechaInicio.atStartOfDay() : LocalDate.of(2000, 1, 1).atStartOfDay();
        LocalDateTime hasta = (fechaFin != null) ? LocalDateTime.of(fechaFin, LocalTime.MAX) : LocalDateTime.now().with(LocalTime.MAX);

        return tokenRepository.contarLogueosPorUsuario(desde, hasta).stream()
                .map(obj -> new EstadisticaLogueosDto(
                        (String) obj[0],
                        ((Number) obj[1]).longValue()
                ))
                .toList();
    }
}
