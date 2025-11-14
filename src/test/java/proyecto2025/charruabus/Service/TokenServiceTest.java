package proyecto2025.charruabus.Service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import proyecto2025.charruabus.Dto.Estadisticas.EstadisticaLogueosDto;
import proyecto2025.charruabus.Repository.TokenRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TokenServiceTest {

    @Mock
    private TokenRepository tokenRepository;

    @InjectMocks
    private TokenService tokenService;

    private List<Object[]> datosMock;

    @BeforeEach
    void setUp() {
        datosMock = List.of(
                new Object[]{"alice@example.com", 3L},
                new Object[]{"bob@example.com",   5L},
                new Object[]{"carlos@example.com",1L}
        );
    }

    @Test
    void testObtenerEstadisticaLogueosRetornaListaCompleta() {
        LocalDate inicio = LocalDate.of(2025, 6, 1);
        LocalDate fin    = LocalDate.of(2025, 6, 30);

        when(tokenRepository.contarLogueosPorUsuario(
                eq(inicio.atStartOfDay()),
                eq(LocalDateTime.of(fin, LocalTime.MAX))
        )).thenReturn(datosMock);

        List<EstadisticaLogueosDto> resultado =
                tokenService.obtenerEstadisticaLogueos(inicio, fin);

        assertThat(resultado).hasSize(3);
        assertThat(resultado).extracting("email", "cantidadLogueos")
                .containsExactly(
                        tuple("alice@example.com", 3L),
                        tuple("bob@example.com",   5L),
                        tuple("carlos@example.com",1L)
                );
    }

    @Test
    void testObtenerEstadisticaLogueosPageableAplicaPaginacion() {
        when(tokenRepository.contarLogueosPorUsuario(any(), any()))
                .thenReturn(datosMock);

        Pageable pageable = PageRequest.of(0, 2, Sort.by("cantidadLogueos").descending());
        Page<EstadisticaLogueosDto> page =
                tokenService.obtenerEstadisticaLogueosPageable(
                        LocalDate.of(2025, 6, 1),
                        LocalDate.of(2025, 6, 30),
                        "cantidadLogueos",
                        true,
                        pageable
                );

        assertThat(page.getContent()).hasSize(2);
        assertThat(page.getTotalElements()).isEqualTo(3);
        assertThat(page.getPageable().getPageSize()).isEqualTo(2);
    }

    @Test
    void testObtenerEstadisticaLogueosPorEmailPageableAplicaPaginacion() {
        when(tokenRepository.contarLogueosPorUsuario(any(), any()))
                .thenReturn(datosMock);

        Pageable pageable = PageRequest.of(0, 2, Sort.by("cantidadLogueos").descending());
        Page<EstadisticaLogueosDto> page =
                tokenService.obtenerEstadisticaLogueosPageable(
                        LocalDate.of(2025, 6, 1),
                        LocalDate.of(2025, 6, 30),
                        "email",
                        true,
                        pageable
                );

        assertThat(page.getContent()).hasSize(2);
        assertThat(page.getTotalElements()).isEqualTo(3);
        assertThat(page.getPageable().getPageSize()).isEqualTo(2);
    }

    @Test
    void testObtenerEstadisticaLogueosEmptyPageableAplicaPaginacion() {
        when(tokenRepository.contarLogueosPorUsuario(any(), any()))
                .thenReturn(datosMock);

        Pageable pageable = PageRequest.of(1, 3, Sort.by("cantidadLogueos").descending());
        Page<EstadisticaLogueosDto> page =
                tokenService.obtenerEstadisticaLogueosPageable(
                        LocalDate.of(2025, 6, 1),
                        LocalDate.of(2025, 6, 30),
                        "email",
                        true,
                        pageable
                );

        assertThat(page.getContent()).hasSize(0);
        assertThat(page.getTotalElements()).isEqualTo(3);
        assertThat(page.getPageable().getPageSize()).isEqualTo(3);
    }

    @Test
    void testObtenerEstadisticaLogueosDefaultPageableAplicaPaginacion() {
        when(tokenRepository.contarLogueosPorUsuario(any(), any()))
                .thenReturn(datosMock);

        Pageable pageable = PageRequest.of(0, 2, Sort.by("cantidadLogueos").descending());
        Page<EstadisticaLogueosDto> page =
                tokenService.obtenerEstadisticaLogueosPageable(
                        LocalDate.of(2025, 6, 1),
                        LocalDate.of(2025, 6, 30),
                        "inexistente",
                        false,
                        pageable
                );

        assertThat(page.getContent()).hasSize(2);
        assertThat(page.getTotalElements()).isEqualTo(3);
        assertThat(page.getPageable().getPageSize()).isEqualTo(2);
    }


    @Test
    void testObtenerEstadisticaLogueosConFechasNullUsaDefaults() {
        when(tokenRepository.contarLogueosPorUsuario(any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(datosMock);

        tokenService.obtenerEstadisticaLogueos(null, null);

        ArgumentCaptor<LocalDateTime> captorDesde = ArgumentCaptor.forClass(LocalDateTime.class);
        ArgumentCaptor<LocalDateTime> captorHasta = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(tokenRepository).contarLogueosPorUsuario(captorDesde.capture(), captorHasta.capture());

        LocalDateTime esperadoDesde = LocalDate.of(2000, 1, 1).atStartOfDay();
        assertThat(captorDesde.getValue()).isEqualTo(esperadoDesde);

        LocalDateTime realHasta = captorHasta.getValue();
        assertThat(realHasta.toLocalDate()).isEqualTo(LocalDate.now());
        assertThat(realHasta.toLocalTime()).isAfterOrEqualTo(LocalTime.MAX.minusSeconds(1));
    }
}