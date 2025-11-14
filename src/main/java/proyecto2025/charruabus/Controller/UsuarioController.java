package proyecto2025.charruabus.Controller;

import com.opencsv.exceptions.CsvValidationException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import proyecto2025.charruabus.Dto.Auth.ChangePasswordRequestDto;
import proyecto2025.charruabus.Dto.Bulk.BulkResponseDto;
import proyecto2025.charruabus.Dto.Usuario.AltaUsuarioDto;
import proyecto2025.charruabus.Dto.Usuario.EditarUsuarioDto;
import proyecto2025.charruabus.Dto.Usuario.FiltroBusquedaUsuarioDto;
import proyecto2025.charruabus.Dto.Usuario.UsuarioDto;
import proyecto2025.charruabus.Response.ApiResponse;
import proyecto2025.charruabus.Service.AuthenticationService;
import proyecto2025.charruabus.Service.UsuarioService;

import java.io.IOException;

@Tag(
        name = "Usuarios",
        description = "Gestión de usuarios del sistema (ADMIN), y manejo de perfil propio (ADMIN, CLIENTE, VENDEDOR)"
)
@RestController
@RequiredArgsConstructor
@RequestMapping("/usuarios")
public class UsuarioController {
    private final UsuarioService usuarioService;
    private final AuthenticationService authService;

    @PostMapping()
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Crear un nuevo usuario (solo ADMIN)")
    public ResponseEntity<ApiResponse<UsuarioDto>> altaUsuario(@Valid @RequestBody AltaUsuarioDto dto) {
        UsuarioDto creado = usuarioService.crearUsuario(dto);
        ApiResponse<UsuarioDto> resp = new ApiResponse<>(creado, "Usuario creado exitosamente.");
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(resp);
    }

    // CU - 3.3.2. Alta masiva de usuarios (administradores y vendedores)
    @PostMapping(value = "/bulk", consumes = "multipart/form-data")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Carga masiva de usuarios desde CSV (solo ADMIN)")
    public ResponseEntity<ApiResponse<BulkResponseDto>> altaMasiva(@RequestPart("file") MultipartFile file) throws IOException, CsvValidationException {
        BulkResponseDto bulkResponseDto = usuarioService.importarUsuarios(file);
        ApiResponse<BulkResponseDto> apiResponse = new ApiResponse<BulkResponseDto>(bulkResponseDto, "Archivo procesado exitosamente.");
        return ResponseEntity.ok(apiResponse);
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Buscar usuarios por filtros (paginado) (solo ADMIN)")
    public ResponseEntity<Page<UsuarioDto>> buscarUsuariosPorFiltro(
        @ParameterObject @ModelAttribute FiltroBusquedaUsuarioDto filtro,
        @ParameterObject @PageableDefault(page = 0, size = 20, sort = "nombre", direction = Sort.Direction.ASC)
        Pageable pageable
    ) {
        Page<UsuarioDto> result = usuarioService.buscarUsuariosPorFiltro(filtro, pageable);
        return ResponseEntity.ok(result);
    }

    // CU - 3.3.3. Baja individual de cualquier tipo de usuario
    @PatchMapping("/{id}/estado")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Activar/Desactivar una cuenta de usuario (solo ADMIN)")
    public ResponseEntity<ApiResponse<Void>> toogleActivarUsuario(@PathVariable Long id) {
        usuarioService.toogleActivarUsuario(id);
        ApiResponse<Void> resp = new ApiResponse<>(null, "Usuario actualizado exitosamente.");
        return ResponseEntity.ok(resp);
    }

    @PostMapping("/change-password")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Cambiar contraseña (usuario autenticado)")
    public ResponseEntity<ApiResponse<Void>> changePassword(
        @AuthenticationPrincipal(expression="username") String username,
        @Valid @RequestBody ChangePasswordRequestDto request
    ) {
        authService.changePassword(username, request);
        ApiResponse<Void> response = new ApiResponse<>(null,
                "Contraseña actualizada correctamente.");
        return ResponseEntity.ok(response);
    }

    @PatchMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary="Editar usuario (ADMIN o el propio usuario)")
    public ResponseEntity<ApiResponse<UsuarioDto>> editarUsuario(
            @PathVariable Long id,
            @AuthenticationPrincipal(expression="username") String username,
            @Valid @RequestBody EditarUsuarioDto dto) throws AccessDeniedException {
        UsuarioDto actualizado = usuarioService.editarUsuario(id, username, dto);
        return ResponseEntity.ok(new ApiResponse<>(actualizado, "Usuario actualizado."));
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Obtener un usuario por ID (ADMIN o el propio usuario)")
    public ResponseEntity<ApiResponse<UsuarioDto>> obtenerUsuario(
            @PathVariable Long id,
            @AuthenticationPrincipal(expression = "username") String actorUsername
    ) throws AccessDeniedException {
        UsuarioDto dto = usuarioService.obtenerUsuario(id, actorUsername);
        return ResponseEntity.ok(new ApiResponse<>(dto, "Usuario obtenido exitosamente."));
    }

    @GetMapping("/buscar-cliente")
    @PreAuthorize("hasRole('VENDEDOR')")
    @Operation(summary = "Buscar clientes activos por email o cédula que contengan el texto (paginado)")
    public ResponseEntity<Page<UsuarioDto>> buscarClientePorEmailOCedula(
            @RequestParam String query,
            @ParameterObject @PageableDefault(page = 0, size = 10, sort = "email", direction = Sort.Direction.ASC) Pageable pageable
    ) {
        Page<UsuarioDto> resultados = usuarioService.buscarClientesPorTexto(query, pageable);
        return ResponseEntity.ok(resultados);
    }
}
