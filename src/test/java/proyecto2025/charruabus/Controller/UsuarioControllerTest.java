package proyecto2025.charruabus.Controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import proyecto2025.charruabus.Dto.Auth.ChangePasswordRequestDto;
import proyecto2025.charruabus.Dto.Bulk.BulkLineResult;
import proyecto2025.charruabus.Dto.Bulk.BulkResponseDto;
import proyecto2025.charruabus.Dto.Usuario.AltaUsuarioDto;
import proyecto2025.charruabus.Dto.Usuario.EditarUsuarioDto;
import proyecto2025.charruabus.Dto.Usuario.UsuarioDto;
import proyecto2025.charruabus.Filter.JwtTokenValidatorFilter;
import proyecto2025.charruabus.Service.AuthenticationService;
import proyecto2025.charruabus.Service.UsuarioService;
import proyecto2025.charruabus.Type.TipoDocumento;
import proyecto2025.charruabus.Type.TipoRol;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = UsuarioController.class, excludeFilters = {
        @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = JwtTokenValidatorFilter.class)
})
@AutoConfigureMockMvc(addFilters = false)
class UsuarioControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UsuarioService usuarioService;

    @MockitoBean
    private AuthenticationService authService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @WithMockUser(username = "admin@test.com", roles = "ADMIN")
    void testBuscarUsuariosPorFiltro() throws Exception {
        Page<UsuarioDto> emptyPage = new PageImpl<>(List.of());

        when(usuarioService
                .buscarUsuariosPorFiltro(any(), any(Pageable.class)))
                .thenReturn(emptyPage);

        mockMvc.perform(get("/usuarios")
                        .param("page", "0")
                        .param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content").isEmpty());
    }

    @Test
    @WithMockUser(username = "admin@test.com", roles = "ADMIN")
    void testAltaMasivaUsuarios() throws Exception {
        String csv = "nombre,apellido,email,documento,fechaNacimiento,genero,rol\n" +
                "Juan,Pérez,juan@prueba.com,12345678,1990-01-01,M,CLIENTE\n";
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "usuarios.csv",
                "text/csv",
                csv.getBytes()
        );

        BulkResponseDto responseDto = new BulkResponseDto(List.of(new BulkLineResult(1, true, "OK")));

        when(usuarioService.importarUsuarios(any()))
                .thenReturn(responseDto);

        mockMvc.perform(multipart("/usuarios/bulk")
                        .file(file)
                        .contentType(MediaType.MULTIPART_FORM_DATA))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.data.results[0].creado").value(true))
                .andExpect(jsonPath("$.message").value("Archivo procesado exitosamente."));
    }

    @Test
    @WithMockUser(username = "admin@test.com", roles = "ADMIN")
    void testAltaUsuarioDevuelve201() throws Exception {
        AltaUsuarioDto requestDto = AltaUsuarioDto.builder()
                .email("juan@prueba.com")
                .password("Abc12345!")
                .nombre("Juan")
                .apellido("Pérez")
                .fechaNacimiento(LocalDate.of(1990, 1, 1))
                .documento("12345678")
                .tipoDocumento(TipoDocumento.CEDULA)
                .rol(TipoRol.ADMIN)
                .build();

        UsuarioDto creado = UsuarioDto.builder()
                .id(42L)
                .email("juan@prueba.com")
                .nombre("Juan")
                .apellido("Pérez")
                .build();

        when(usuarioService.crearUsuario(any(AltaUsuarioDto.class)))
                .thenReturn(creado);

        mockMvc.perform(post("/usuarios")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(requestDto))
                        .with(csrf()))
                .andExpect(status().isCreated())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.data.id").value(42))
                .andExpect(jsonPath("$.data.email").value("juan@prueba.com"))
                .andExpect(jsonPath("$.message").value("Usuario creado exitosamente."));
    }


    @Test
    @WithMockUser(username = "admin@test.com", roles = "ADMIN")
    void testActivarDesactivarUsuario() throws Exception {
        doNothing().when(usuarioService).toogleActivarUsuario(123L);

        mockMvc.perform(patch("/usuarios/{id}/estado", 123L)
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.data").isEmpty())
                .andExpect(jsonPath("$.message").value("Usuario actualizado exitosamente."));

        verify(usuarioService).toogleActivarUsuario(123L);
    }

    @Test
    @WithMockUser(username = "cliente@test.com")
    void testChangePassword() throws Exception {
        ChangePasswordRequestDto requestDto = new ChangePasswordRequestDto();
        requestDto.setCurrentPassword("viejaPass123!");
        requestDto.setNewPassword("NuevaPass456!");
        requestDto.setConfirmPassword("NuevaPass456!");

        doNothing().when(authService).changePassword(eq("cliente@test.com"), any());

        mockMvc.perform(post("/usuarios/change-password")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(requestDto)))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.data").isEmpty())
                .andExpect(jsonPath("$.message").value("Contraseña actualizada correctamente."));

        verify(authService).changePassword("cliente@test.com", requestDto);
    }

    @Test
    @WithMockUser(username = "admin@test.com", roles = "ADMIN")
    void testEditarUsuario() throws Exception {
        EditarUsuarioDto requestDto = EditarUsuarioDto.builder()
                .nombre("NuevoNombre")
                .apellido("NuevoApellido")
                .tipoDocumento(TipoDocumento.CEDULA)
                .documento("12345678")
                .build();

        UsuarioDto respuestaDto = UsuarioDto.builder()
                .id(42L)
                .email("user@test.com")
                .nombre("NuevoNombre")
                .apellido("NuevoApellido")
                .build();

        when(usuarioService.editarUsuario(eq(42L), eq("admin@test.com"), any(EditarUsuarioDto.class)))
                .thenReturn(respuestaDto);

        mockMvc.perform(patch("/usuarios/42")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(requestDto)))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.data.id").value(42))
                .andExpect(jsonPath("$.data.nombre").value("NuevoNombre"))
                .andExpect(jsonPath("$.data.apellido").value("NuevoApellido"))
                .andExpect(jsonPath("$.message").value("Usuario actualizado."));

        verify(usuarioService).editarUsuario(42L, "admin@test.com", requestDto);
    }

    @Test
    @WithMockUser(username = "admin@test.com", roles = "ADMIN")
    void testObtenerUsuario() throws Exception {
        UsuarioDto dto = UsuarioDto.builder()
                .id(5L)
                .email("user5@test.com")
                .nombre("Nombre5")
                .apellido("Apellido5")
                .build();

        when(usuarioService.obtenerUsuario(5L, "admin@test.com"))
                .thenReturn(dto);

        mockMvc.perform(get("/usuarios/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(5))
                .andExpect(jsonPath("$.data.email").value("user5@test.com"))
                .andExpect(jsonPath("$.message").value("Usuario obtenido exitosamente."));

        verify(usuarioService).obtenerUsuario(5L, "admin@test.com");
    }

    @Test
    @WithMockUser(username = "vend@test.com", roles = "VENDEDOR")
    void buscarClientePorEmailOCedula_vendedor_devuelvePagina() throws Exception {
        UsuarioDto u1 = UsuarioDto.builder().id(1L).email("a@x.com").build();
        UsuarioDto u2 = UsuarioDto.builder().id(2L).email("b@x.com").build();
        Page<UsuarioDto> page = new PageImpl<>(List.of(u1, u2));

        when(usuarioService.buscarClientesPorTexto(eq("x"), any(Pageable.class)))
                .thenReturn(page);

        mockMvc.perform(get("/usuarios/buscar-cliente")
                        .param("query", "x"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].email").value("a@x.com"))
                .andExpect(jsonPath("$.content[1].email").value("b@x.com"));

        verify(usuarioService).buscarClientesPorTexto(eq("x"), any(Pageable.class));
    }
}
