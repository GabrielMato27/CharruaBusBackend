package proyecto2025.charruabus.Controller;

import com.fasterxml.jackson.databind.ObjectMapper;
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
import org.springframework.test.web.servlet.MockMvc;
import proyecto2025.charruabus.Dto.Asiento.AsientoDto;
import proyecto2025.charruabus.Dto.Pasaje.FiltroPasajeViajeDto;
import proyecto2025.charruabus.Dto.Pasaje.PasajeDto;
import proyecto2025.charruabus.Dto.Viaje.*;
import proyecto2025.charruabus.Filter.JwtTokenValidatorFilter;
import proyecto2025.charruabus.Service.PasajeService;
import proyecto2025.charruabus.Service.ViajeService;
import proyecto2025.charruabus.Type.TipoEstadoAsiento;
import proyecto2025.charruabus.Type.TipoEstadoPasaje;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ViajeController.class, excludeFilters = {
        @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = JwtTokenValidatorFilter.class)
})
@AutoConfigureMockMvc(addFilters = false)
class ViajeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ViajeService viajeService;

    @MockitoBean
    private PasajeService pasajeService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @WithMockUser(roles = "VENDEDOR")
    void testAltaViajeDevuelve201() throws Exception {
        LocalDateTime salida = LocalDateTime.now().plusDays(1).truncatedTo(ChronoUnit.SECONDS);
        LocalDateTime llegada = salida.plusHours(2);

        AltaViajeDto req = AltaViajeDto.builder()
                .fechaHoraSalida(salida)
                .fechaHoraLlegada(llegada)
                .origenId(1L)
                .destinoId(2L)
                .build();

        AltaViajeReponseDto respDto = AltaViajeReponseDto.builder()
                .fechaHoraSalida(req.getFechaHoraSalida())
                .fechaHoraLlegada(req.getFechaHoraLlegada())
                .build();

        when(viajeService.altaViaje(any(AltaViajeDto.class))).thenReturn(respDto);

        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

        mockMvc.perform(post("/viajes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.fechaHoraSalida").value(respDto.getFechaHoraSalida().format(formatter)))
                .andExpect(jsonPath("$.data.fechaHoraLlegada").value(respDto.getFechaHoraLlegada().format(formatter)))
                .andExpect(jsonPath("$.message").value("Viaje registrado correctamente"));

        verify(viajeService).altaViaje(any(AltaViajeDto.class));
    }

    @Test
    @WithMockUser(roles = "VENDEDOR")
    void testBuscarViajes200() throws Exception {
        ViajeDto v = ViajeDto.builder()
                .id(42L)
                .fechaHoraSalida(LocalDateTime.of(2025,6,30,10,0))
                .fechaHoraLlegada(LocalDateTime.of(2025,6,30,12,0))
                .nombreLocalidadOrigen("Montevideo")
                .nombreLocalidadDestino("Punta del Este")
                .build();

        Page<ViajeDto> mockPage = new PageImpl<>(List.of(v),
                PageRequest.of(0,20, Sort.by("fechaHoraSalida").ascending()), 1
        );

        when(viajeService.buscarViajes(any(FiltroBusquedaViajeDto.class), any(Pageable.class)))
                .thenReturn(mockPage);

        mockMvc.perform(get("/viajes")
                        .param("origenId","1")
                        .param("destinoId","2")
                        .param("page","0")
                        .param("size","20")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(42))
                .andExpect(jsonPath("$.content[0].nombreLocalidadOrigen").value("Montevideo"))
                .andExpect(jsonPath("$.content[0].nombreLocalidadDestino").value("Punta del Este"))
                .andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.page.size").value(20))
                .andExpect(jsonPath("$.page.number").value(0));
    }

    @Test
    @WithMockUser(roles = {"VENDEDOR","CLIENTE"})
    void testBuscarViajesDisponibles200() throws Exception {
        ViajeDisponibleDto ejemplo = ViajeDisponibleDto.builder()
                .idViaje(99L)
                .fechaHoraSalida(LocalDateTime.of(2025,7,1,9,0))
                .fechaHoraLlegada(LocalDateTime.of(2025,7,1,11,0))
                .origen("Canelones")
                .destino("Colonia")
                .asientosDisponibles(25)
                .build();

        Page<ViajeDisponibleDto> paginaMock = new PageImpl<>(
                List.of(ejemplo),
                PageRequest.of(0, 20, Sort.by("fechaHoraSalida").ascending()),
                1
        );
        when(viajeService.buscarViajesDisponibles(
                any(FiltroBusquedaViajeDisponibleDto.class),
                any(Pageable.class))
        ).thenReturn(paginaMock);

        mockMvc.perform(get("/viajes/disponibles")
                        .param("origenId", "10")
                        .param("destinoId", "20")
                        .param("page", "0")
                        .param("size", "20")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                // JSON Path: accedo al array `content`
                .andExpect(jsonPath("$.content[0].idViaje").value(99))
                .andExpect(jsonPath("$.content[0].origen").value("Canelones"))
                .andExpect(jsonPath("$.content[0].asientosDisponibles").value(25))
                .andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.page.size").value(20))
                .andExpect(jsonPath("$.page.number").value(0));
    }

    @Test
    @WithMockUser(roles = {"VENDEDOR","CLIENTE"})
    void testObtenerDetalleViaje200() throws Exception {
        Long id = 55L;
        DetalleViajeDto detalle = DetalleViajeDto.builder()
                .id(id)
                .fechaHoraSalida(LocalDateTime.of(2025,7,1,9,0))
                .fechaHoraLlegada(LocalDateTime.of(2025,7,1,11,0))
                .nombreLocalidadOrigen("Mdeo")
                .nombreLocalidadDestino("PdeT")
                .asientos(List.of(new AsientoDto(1L, 1, TipoEstadoAsiento.DISPONIBLE.name()), new AsientoDto(2L, 2, TipoEstadoAsiento.CONFIRMADO.name())))
                .build();

        when(viajeService.obtenerDetalleViaje(id)).thenReturn(detalle);

        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

        mockMvc.perform(get("/viajes/{id}", id)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(id))
                .andExpect(jsonPath("$.data.nombreLocalidadOrigen").value("Mdeo"))
                .andExpect(jsonPath("$.data.fechaHoraSalida")
                        .value(detalle.getFechaHoraSalida().format(formatter)))
                .andExpect(jsonPath("$.message").value("Viaje consultado exitosamente."));

        verify(viajeService).obtenerDetalleViaje(id);
    }

    @Test
    @WithMockUser(roles = "VENDEDOR")
    void testListarPasajesPorViaje200() throws Exception {
        Long viajeId = 77L;
        PasajeDto p1 = PasajeDto.builder()
                .id(1L)
                .numeroAsiento(3)
                .estadoPasaje(TipoEstadoPasaje.CONFIRMADO).build();

        PasajeDto p2 = PasajeDto.builder()
                .id(2L)
                .numeroAsiento(4)
                .estadoPasaje(TipoEstadoPasaje.CONFIRMADO).build();

        Page<PasajeDto> page = new PageImpl<>(
                List.of(p1, p2),
                PageRequest.of(0, 20, Sort.by("viajeAsiento.asiento.numero").ascending()),
                2
        );

        when(pasajeService.obtenerPasajesPorViaje(
                eq(viajeId),
                any(FiltroPasajeViajeDto.class),
                any(Pageable.class))
        ).thenReturn(page);

        mockMvc.perform(get("/viajes/{viajeId}/pasajes", viajeId)
                        .param("page", "0")
                        .param("size", "20")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(1))
                .andExpect(jsonPath("$.content[0].numeroAsiento").value(3))
                .andExpect(jsonPath("$.content[1].numeroAsiento").value(4))
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.page.size").value(20))
                .andExpect(jsonPath("$.page.number").value(0));

        verify(pasajeService).obtenerPasajesPorViaje(
                argThat(arg -> arg.equals(viajeId)),
                any(FiltroPasajeViajeDto.class),
                any(Pageable.class)
        );
    }

    @Test
    @WithMockUser(roles = {"VENDEDOR","CLIENTE"})
    void testListarParadasDeViaje200() throws Exception {
        Long viajeId = 123L;
        List<ParadaDto> paradas = List.of(
                new ParadaDto(1L, "Origen"),
                new ParadaDto(2L, "Intermedia"),
                new ParadaDto(3L, "Destino")
        );

        when(viajeService.obtenerParadasPorViaje(viajeId)).thenReturn(paradas);

        mockMvc.perform(get("/viajes/{viajeId}/paradas", viajeId)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].nombreConDepartamento").value("Origen"))
                .andExpect(jsonPath("$.length()").value(3));

        verify(viajeService).obtenerParadasPorViaje(viajeId);
    }

    @Test
    @WithMockUser(roles = "VENDEDOR")
    void testReasignarOmnibus200() throws Exception {
        Long viajeId = 456L;
        ReasignarRequestDto req = ReasignarRequestDto.builder()
                .nuevoOmnibusId(99L)
                .build();

        doNothing().when(viajeService).reasignarOmnibus(eq(viajeId), any(ReasignarRequestDto.class));

        mockMvc.perform(post("/viajes/{id}/reasignar", viajeId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Viaje reasignado correctamente."))
                .andExpect(jsonPath("$.data").doesNotExist());

        verify(viajeService).reasignarOmnibus(eq(viajeId), any(ReasignarRequestDto.class));
    }
}
