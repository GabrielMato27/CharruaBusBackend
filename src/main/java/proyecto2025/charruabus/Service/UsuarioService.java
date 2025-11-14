package proyecto2025.charruabus.Service;

import com.opencsv.bean.CsvToBean;
import com.opencsv.bean.CsvToBeanBuilder;
import com.opencsv.bean.HeaderColumnNameMappingStrategy;
import com.opencsv.exceptions.CsvValidationException;
import jakarta.persistence.EntityNotFoundException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.BeanWrapper;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import proyecto2025.charruabus.Dto.Bulk.BulkLineResult;
import proyecto2025.charruabus.Dto.Bulk.BulkResponseDto;
import proyecto2025.charruabus.Dto.Estadisticas.EstadisticaUsuarioDto;
import proyecto2025.charruabus.Dto.Usuario.AltaUsuarioDto;
import proyecto2025.charruabus.Dto.Usuario.EditarUsuarioDto;
import proyecto2025.charruabus.Dto.Usuario.FiltroBusquedaUsuarioDto;
import proyecto2025.charruabus.Dto.Usuario.UsuarioDto;
import proyecto2025.charruabus.Exception.BusinessException;
import proyecto2025.charruabus.Exception.EmailAlreadyUsedException;
import proyecto2025.charruabus.Helper.UsuarioCsvRepresentation;
import proyecto2025.charruabus.Model.*;
import proyecto2025.charruabus.Repository.ClienteRepository;
import proyecto2025.charruabus.Repository.PasajeRepository;
import proyecto2025.charruabus.Repository.UsuarioRepository;
import proyecto2025.charruabus.Type.TipoDocumento;
import proyecto2025.charruabus.Type.TipoRol;

import java.beans.PropertyDescriptor;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UsuarioService {
    private final UsuarioRepository usuarioRepository;
    private final PasajeRepository pasajeRepository;
    private final PasswordEncoder passwordEncoder;
    private final Validator validator;
    private final ClienteRepository clienteRepository;

    private static final List<String> REQUIRED_HEADERS = List.of(
            "email","password","nombre","apellido","fechaNacimiento","documento","tipoDocumento","rol"
    );
    private final AuthenticationService authenticationService;

    public Page<UsuarioDto> buscarUsuariosPorFiltro(
            FiltroBusquedaUsuarioDto filtro,Pageable pageable
    ) {
        Page<Usuario> page = usuarioRepository.filtrarUsuarios(
            filtro.getNombre(),
            filtro.getApellido(),
            filtro.getDocumento(),
            filtro.getEmail(),
            filtro.getRoles(),
            filtro.getActivo(),
            pageable
        );
        return page.map(u -> UsuarioDto.builder()
            .id(u.getId())
            .nombre(u.getNombre())
            .apellido(u.getApellido())
            .documento(u.getDocumento())
            .email(u.getEmail())
            .fechaNacimiento(u.getFechaNacimiento())
            .rol(u.getRol())
            .tipoDocumento(u.getTipoDocumento())
            .activo(u.isActivo())
            .build()
        );
    }

    @Transactional
    public UsuarioDto crearUsuario(AltaUsuarioDto altaUsuarioDto) {
        if (usuarioRepository.findByEmail(altaUsuarioDto.getEmail()).isPresent()) {
            throw new EmailAlreadyUsedException("Email ya registrado en el sistema");
        }

        if (altaUsuarioDto.getRol() == TipoRol.CLIENTE) {
            throw new IllegalArgumentException("Solo se permite crear VENDEDORES Y ADMINISTRADORES.");
        }

        Usuario newUser = altaUsuarioDtoToUsuario(altaUsuarioDto);
        newUser.setPassword(passwordEncoder.encode(altaUsuarioDto.getPassword()));

        Usuario savedUser = usuarioRepository.save(newUser);
        return DtoService.usuarioToDto(savedUser);
    }

    @Transactional
    public BulkResponseDto importarUsuarios(MultipartFile file) throws IOException, CsvValidationException {
        BulkResponseDto respuesta = new BulkResponseDto();

        List<String> headers = leerCabeceras(file);
        List<String> faltantes = REQUIRED_HEADERS.stream()
                .filter(h -> !headers.contains(h))
                .toList();
        if (!faltantes.isEmpty()) {
            String msg = "El archivo CSV no contiene o tiene mal escritos los siguientes encabezados obligatorios: " + String.join(", ", faltantes);
            respuesta.getResults().add(new BulkLineResult(0, false, msg));
            return respuesta;
        }

        List<UsuarioCsvRepresentation> beans = parseCsv(file, respuesta);
        Set<String> vistosEnArchivo = new HashSet<>();

        List<Usuario> exitos = new ArrayList<>();
        int fila = 1;
        for (UsuarioCsvRepresentation csvBean : beans) {
            String email = csvBean.getEmail().trim().toLowerCase();

            Set<ConstraintViolation<UsuarioCsvRepresentation>> viols = validator.validate(csvBean);
            if (!viols.isEmpty()) {
                // Construyo mensaje concatenado de todas las violaciones
                String errores = viols.stream()
                        .map(v -> v.getPropertyPath() + ": " + v.getMessage())
                        .collect(Collectors.joining("; "));
                respuesta.getResults().add(
                        new BulkLineResult(fila, false, errores)
                );
                fila++;
                continue;
            }

            if (!vistosEnArchivo.add(email)) {
                respuesta.getResults().add(new BulkLineResult(fila, false,
                        "Email duplicado en el archivo: " + email));
                fila++;
                continue;
            }

            if (usuarioRepository.findByEmail(email).isPresent()) {
                respuesta.getResults().add(new BulkLineResult(fila, false,
                        "Email ya registrado en el sistema: " + email));
                fila++;
                continue;
            }

            try {
                Usuario u = mapToEntidad(csvBean);
                exitos.add(u);
                respuesta.getResults().add(new BulkLineResult(fila, true, "OK"));
            } catch (Exception ex) {
                respuesta.getResults().add(new BulkLineResult(fila, false, ex.getMessage()));
            }
            fila++;
        }

        usuarioRepository.saveAll(exitos);
        return respuesta;
    }

    @Transactional
    public void toogleActivarUsuario(Long id) {
        // Buscar usuario por ID
        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Usuario no encontrado con id: " + id));

        // Si es cliente, verificar pasajes futuros
        if (usuario.getRol() == TipoRol.CLIENTE && usuario.isActivo()) {
            LocalDateTime ahora = LocalDateTime.now();
            List<Pasaje> pasajesFuturos = pasajeRepository.findPasajesFuturosByCliente(usuario.getId(), ahora);
            if (!pasajesFuturos.isEmpty()) {
                throw new BusinessException("No es posible desactivar: el usuario tiene pasajes futuros.");
            }
        }

        // Marcar como inactivo/desactivado
        usuario.setActivo(!usuario.isActivo());
        usuarioRepository.save(usuario);

        //Revocar tokens si esta siendo desactivado
        if (!usuario.isActivo()) {
            authenticationService.revokeAllUserTokens(usuario);
        }
    }

    @Transactional
    public UsuarioDto editarUsuario(Long id, String actorUsername, EditarUsuarioDto dto) throws AccessDeniedException {
        // Verifico que el actor exista y esté activo
        Usuario actor = usuarioRepository
                .findByEmailAndActivoTrue(actorUsername)
                .orElseThrow(() -> new EntityNotFoundException("Usuario no encontrado: " + actorUsername));

        // Sólo ADMIN o el mismo usuario pueden editar
        if (actor.getRol() != TipoRol.ADMIN && !actor.getId().equals(id)) {
            throw new AccessDeniedException("No autorizado");
        }

        Usuario usuarioAEditar = usuarioRepository
                .findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Usuario no encontrado: " + id));

        if (!usuarioAEditar.isActivo()) {
            throw new BusinessException("Usuario Inactivo");
        }

        // Copia campos no nulos en la entidad
        BeanUtils.copyProperties(dto, usuarioAEditar, getNullOrEmptyPropertyNames(dto));

        // Si es Cliente y vino situacionLaboral, lo actualizo
        if (usuarioAEditar instanceof Cliente && dto.getSituacionLaboral() != null) {
            ((Cliente) usuarioAEditar).setSituacionLaboral(dto.getSituacionLaboral());
        }

        usuarioRepository.save(usuarioAEditar);
        return DtoService.usuarioToDto(usuarioAEditar);
    }

    public UsuarioDto obtenerUsuario(Long id, String actorUsername) throws AccessDeniedException {
        // Verifico que el actor exista y esté activo
        Usuario actor = usuarioRepository
                .findByEmailAndActivoTrue(actorUsername)
                .orElseThrow(() ->
                        new EntityNotFoundException("Usuario actor no encontrado: " + actorUsername)
                );

        // Si es cliente, solo el mismo usuario puede ver su información
        if (actor.getRol() == TipoRol.CLIENTE && !actor.getId().equals(id)) {
            throw new AccessDeniedException("No autorizado");
        }

        Usuario usuario = usuarioRepository
                .findById(id)
                .orElseThrow(() ->
                        new EntityNotFoundException("Usuario no encontrado: " + id)
                );

        return DtoService.usuarioToDto(usuario);
    }

    private Usuario altaUsuarioDtoToUsuario(AltaUsuarioDto altaUsuarioDto) {
        Usuario user;
        switch (altaUsuarioDto.getRol()) {
            case ADMIN -> {
                user = Administrador.builder()
                    .email(altaUsuarioDto.getEmail())
                    .nombre(altaUsuarioDto.getNombre())
                    .apellido(altaUsuarioDto.getApellido())
                    .documento(altaUsuarioDto.getDocumento())
                    .tipoDocumento(altaUsuarioDto.getTipoDocumento())
                    .fechaNacimiento(altaUsuarioDto.getFechaNacimiento())
                    .rol(TipoRol.ADMIN)
                    .activo(true)
                    .build();
            }
            case VENDEDOR -> {
                user = Vendedor.builder()
                    .email(altaUsuarioDto.getEmail())
                    .nombre(altaUsuarioDto.getNombre())
                    .apellido(altaUsuarioDto.getApellido())
                    .documento(altaUsuarioDto.getDocumento())
                    .tipoDocumento(altaUsuarioDto.getTipoDocumento())
                    .fechaNacimiento(altaUsuarioDto.getFechaNacimiento())
                    .rol(TipoRol.VENDEDOR)
                    .activo(true)
                    .build();
            }
            default -> // no debería llegar, pero por seguridad:
                    throw new IllegalStateException("Rol no soportado: " + altaUsuarioDto.getRol());
        }

        return user;
    }

    private List<String> leerCabeceras(MultipartFile file) throws IOException, CsvValidationException {
        try (var reader = new BufferedReader(new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8));
             var csvReader = new com.opencsv.CSVReader(reader)) {
            String[] line = csvReader.readNext();
            if (line == null) {
                return List.of();
            }
            return Arrays.stream(line)
                    .map(String::trim)
                    .toList();
        }
    }

    private Usuario mapToEntidad(UsuarioCsvRepresentation csv) {
        TipoRol rol;
        try {
            rol = TipoRol.valueOf(csv.getRol().trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Rol inválido en CSV: " + csv.getRol());
        }

        TipoDocumento tipoDocumento;
        try {
            tipoDocumento = TipoDocumento.valueOf(csv.getTipoDocumento().trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("TipoDocumento inválido en CSV: " + csv.getDocumento());
        }

        // no permitimos CLIENTE en este endpoint
        if (rol == TipoRol.CLIENTE) {
            throw new IllegalArgumentException("No puedes importar CLIENTES vía este CSV");
        }

        // construir la subclase adecuada
        return switch (rol) {
            case ADMIN -> Administrador.builder()
                    .nombre(csv.getNombre())
                    .apellido(csv.getApellido())
                    .email(csv.getEmail())
                    .documento(csv.getDocumento())
                    .fechaNacimiento(csv.getFechaNacimiento())
                    .tipoDocumento(tipoDocumento)
                    .rol(rol)
                    .password(passwordEncoder.encode(csv.getPassword()))
                    .activo(true)
                    .emailVerificado(false)
                    .build();
            case VENDEDOR -> Vendedor.builder()
                    .nombre(csv.getNombre())
                    .apellido(csv.getApellido())
                    .email(csv.getEmail())
                    .documento(csv.getDocumento())
                    .fechaNacimiento(csv.getFechaNacimiento())
                    .tipoDocumento(tipoDocumento)
                    .rol(rol)
                    .password(passwordEncoder.encode(csv.getPassword()))
                    .activo(true)
                    .emailVerificado(false)
                    .build();
            default -> throw new IllegalStateException("Rol no soportado: " + rol);
        };
    }

    private List<UsuarioCsvRepresentation> parseCsv(MultipartFile file, BulkResponseDto respuesta) throws IOException {
        try (Reader reader = new BufferedReader(new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            HeaderColumnNameMappingStrategy<UsuarioCsvRepresentation> strategy =
                    new HeaderColumnNameMappingStrategy<>();
            strategy.setType(UsuarioCsvRepresentation.class);

            CsvToBean<UsuarioCsvRepresentation> csvToBean = new CsvToBeanBuilder<UsuarioCsvRepresentation>(reader)
                    .withMappingStrategy(strategy)
                    .withIgnoreEmptyLine(true)
                    .withIgnoreLeadingWhiteSpace(true)
                    .withThrowExceptions(false)
                    .build();

            List<UsuarioCsvRepresentation> beans = csvToBean.parse();

            // Excepciones de parseo
            csvToBean.getCapturedExceptions().forEach(ex -> {
                int line = (int) ex.getLineNumber();
                String msg  = "Error de tipo ': " + ex.getMessage();
                respuesta.getResults()
                        .add(new BulkLineResult(line, false, msg));
            });

            return beans;
        }
    }

    // Estadísticas
    // 16 - Obtener cantidad de usuarios por tipo (paginado + ordenable)
    public Page<EstadisticaUsuarioDto> obtenerCantidadUsuariosPorTipoPageable(
            String ordenarPor, boolean ascendente, Pageable pageable
    ) {
        List<EstadisticaUsuarioDto> lista = obtenerCantidadUsuariosPorTipo();

        Comparator<EstadisticaUsuarioDto> comparator;
        switch (ordenarPor) {
            case "cantidad" -> comparator = Comparator.comparing(EstadisticaUsuarioDto::getCantidad);
            case "tipo" -> comparator = Comparator.comparing(EstadisticaUsuarioDto::getTipo);
            default -> comparator = Comparator.comparing(EstadisticaUsuarioDto::getTipo);
        }

        if (!ascendente) {
            comparator = comparator.reversed();
        }

        List<EstadisticaUsuarioDto> ordenada = lista.stream()
                .sorted(comparator)
                .toList();

        int start = (int) pageable.getOffset();
        int end = Math.min(start + pageable.getPageSize(), ordenada.size());
        List<EstadisticaUsuarioDto> subLista = ordenada.subList(start, end);

        return new PageImpl<>(subLista, pageable, ordenada.size());
    }

    // 18, 19 - Exportar cantidad de usuarios por tipo (sin paginar)
    public List<EstadisticaUsuarioDto> obtenerCantidadUsuariosPorTipo() {
        List<EstadisticaUsuarioDto> lista = new ArrayList<>();

        usuarioRepository.contarUsuariosPorRol().forEach(obj ->
                lista.add(new EstadisticaUsuarioDto(((Enum<?>) obj[0]).name(), ((Number) obj[1]).longValue()))
        );

        clienteRepository.contarClientesPorCategoria().forEach(obj ->
                lista.add(new EstadisticaUsuarioDto("CLIENTE_" + ((Enum<?>) obj[0]).name(), ((Number) obj[1]).longValue()))
        );

        return lista;
    }

    // Helper para ignorar propiedades nulas
    private String[] getNullOrEmptyPropertyNames(Object source) {
        BeanWrapper src = new BeanWrapperImpl(source);
        List<String> emptyNames = new ArrayList<>();

        for (PropertyDescriptor pd : src.getPropertyDescriptors()) {
            String name = pd.getName();
            Object value = src.getPropertyValue(name);

            // Campo null
            if (value == null) {
                emptyNames.add(name);
            }
            // String vacío o sólo espacios
            else if (value instanceof String str && str.isBlank()) {
                emptyNames.add(name);
            }
            // Colección vacía
            else if (value instanceof Collection<?> col && col.isEmpty()) {
                emptyNames.add(name);
            }
            // Map vacío
            else if (value instanceof Map<?,?> map && map.isEmpty()) {
                emptyNames.add(name);
            }
        }

        return emptyNames.toArray(new String[0]);
    }

    public Page<UsuarioDto> buscarClientesPorTexto(String texto, Pageable pageable) {
        if (texto == null || texto.trim().isEmpty()) {
            return Page.empty(pageable);
        }

        Page<Usuario> clientes = usuarioRepository.buscarClientesPorTexto(texto.trim(), pageable);

        return clientes.map(DtoService::usuarioToDto);
    }
}
