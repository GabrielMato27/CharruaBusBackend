package proyecto2025.charruabus.Controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.data.domain.*;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.test.web.servlet.MockMvc;
import proyecto2025.charruabus.Dto.Notificacion.NotificacionDto;
import proyecto2025.charruabus.Dto.Notificacion.NotificacionUsuarioDto;
import proyecto2025.charruabus.Filter.JwtTokenValidatorFilter;
import proyecto2025.charruabus.Service.NotificacionUsuarioService;
import proyecto2025.charruabus.Type.TipoNotificacion;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

import java.time.LocalDate;
import java.util.Arrays;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = NotificacionController.class, excludeFilters = {
        @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = JwtTokenValidatorFilter.class)
})
@AutoConfigureMockMvc(addFilters = false)
public class NotificacionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private NotificacionUsuarioService service;

    @Autowired
    private WebTestClient webTestClient;

    @Test
    @WithMockUser(username = "actor@test.com", roles = "ADMIN")
    void testListar() throws Exception {
        NotificacionUsuarioDto n1 = new NotificacionUsuarioDto(1L, 21L, "Título1", "Mensaje1", LocalDate.of(2025,6,25).atStartOfDay(), 1254125L, false, TipoNotificacion.COMPRA);
        NotificacionUsuarioDto n2 = new NotificacionUsuarioDto(2L, 22L, "Título2", "Mensaje2", LocalDate.of(2025,6,24).atStartOfDay(), 1254125L, true,  TipoNotificacion.COMPRA);

        Pageable esperado = PageRequest.of(0, 10, Sort.by(Sort.Order.desc("fecha")));

        Page<NotificacionUsuarioDto> page = new PageImpl<>(
                Arrays.asList(n1, n2),
                esperado,
                2
        );

        when(service.listar(eq(1L), anyString(), eq(esperado))).thenReturn(page);

        mockMvc.perform(get("/notificaciones/all")
                        .param("clienteId", "1")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].titulo").value("Título1"))
                .andExpect(jsonPath("$.content[1].leido").value(true))
                .andExpect(jsonPath("$.page.number").value(0))
                .andExpect(jsonPath("$.page.size").value(10));

        verify(service).listar(1L, "actor@test.com", PageRequest.of(0, 10,
                Sort.by(Sort.Order.desc("fecha"))));
    }

    @Test
    @WithMockUser(username = "actor@test.com", roles = "ADMIN")
    void testMarcarLeidas() throws Exception {
        mockMvc.perform(patch("/notificaciones/marcar-leidas")
                        .param("clienteId", "42")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Notificaciones actualizadas correctamente."))
                .andExpect(jsonPath("$.data").doesNotExist());

        verify(service).marcarLeidas(42L, "actor@test.com");
    }

    @Test
    @WithMockUser(username = "actor@test.com", roles = "ADMIN")
    void testContarNoLeidas() throws Exception {
        when(service.contarNoLeidas(5L, "actor@test.com")).thenReturn(7L);

        mockMvc.perform(get("/notificaciones/pendientes/count")
                        .param("clienteId", "5")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(7))
                .andExpect(jsonPath("$.message").value("Notificaciones contadas correctamente."));

        verify(service).contarNoLeidas(5L, "actor@test.com");
    }

    @Test
    void testStreamEvento() {
        NotificacionUsuarioService mockService = mock(NotificacionUsuarioService.class);
        NotificacionController controller = new NotificacionController(mockService);

        Flux<NotificacionDto> flujo = controller.stream(1L).take(2);

        NotificacionDto evento = new NotificacionDto(1L, "Hola", "Este es un test");

        StepVerifier.create(flujo)
                .expectNextMatches(n ->
                        n.getClienteId().equals(1L) &&
                                "Conectado".equals(n.getTitulo()) &&
                                "Recibiendo tus notificaciones".equals(n.getMensaje())
                )
                .then(() -> controller.onNotificacionEvento(evento))
                .expectNextMatches(n ->
                        n.getClienteId().equals(1L) &&
                                "Hola".equals(n.getTitulo()) &&
                                "Este es un test".equals(n.getMensaje())
                )
                .verifyComplete();
    }
}
