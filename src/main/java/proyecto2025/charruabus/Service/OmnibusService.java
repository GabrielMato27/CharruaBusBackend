package proyecto2025.charruabus.Service;

import com.opencsv.bean.CsvToBean;
import com.opencsv.bean.CsvToBeanBuilder;
import com.opencsv.bean.HeaderColumnNameMappingStrategy;
import com.opencsv.exceptions.CsvValidationException;
import jakarta.persistence.EntityNotFoundException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import proyecto2025.charruabus.Dto.Bulk.BulkLineResult;
import proyecto2025.charruabus.Dto.Bulk.BulkResponseDto;
import proyecto2025.charruabus.Dto.Omnibus.*;
import proyecto2025.charruabus.Exception.BusinessException;
import proyecto2025.charruabus.Exception.OmnibusAlreadyExistsException;
import proyecto2025.charruabus.Exception.OmnibusHasFutureMovementsException;
import proyecto2025.charruabus.Helper.OmnibusCsvRepresentation;
import proyecto2025.charruabus.Model.Asiento;
import proyecto2025.charruabus.Model.Localidad;
import proyecto2025.charruabus.Model.MovimientoOmnibus;
import proyecto2025.charruabus.Model.Omnibus;
import proyecto2025.charruabus.Repository.AsientoRepository;
import proyecto2025.charruabus.Repository.LocalidadRepository;
import proyecto2025.charruabus.Repository.MovimientoOmnibusRepository;
import proyecto2025.charruabus.Repository.OmnibusRepository;
import proyecto2025.charruabus.Type.TipoMovimientoOmnibus;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Service
@RequiredArgsConstructor
public class OmnibusService {
    private final Validator validator;
    private final LocalidadRepository localidadRepository;
    private final OmnibusRepository omnibusRepository;
    private final AsientoRepository asientoRepository;
    private final MovimientoOmnibusRepository movimientoOmnibusRepository;

    private static final List<String> REQUIRED_HEADERS = List.of(
            "matricula", "cantidadAsientos", "localidadId"
    );

    protected static final List<TipoMovimientoOmnibus> TIPOS_VIAJE =
        List.of(TipoMovimientoOmnibus.INICIAL,TipoMovimientoOmnibus.VIAJE,TipoMovimientoOmnibus.EXPRESO);

    @Transactional
    public OmnibusDto crearOmnibus(AltaOmnibusDto dto) {
        if (omnibusRepository.existsByMatricula(dto.getMatricula().trim())) {
            throw new OmnibusAlreadyExistsException("La matrícula ya está en uso: " + dto.getMatricula().trim());
        }

        Omnibus omnibus = Omnibus.builder()
                .matricula(dto.getMatricula())
                .cantidadAsientos(dto.getCantidadAsientos())
                .activo(true)
                .build();
        final Omnibus savedOmnibus = omnibusRepository.save(omnibus);

        // Generar asientos numerados del 1 al N
        List<Asiento> asientos = IntStream
                .rangeClosed(1, dto.getCantidadAsientos())
                .mapToObj(num -> Asiento.builder()
                        .numero(num)
                        .omnibus(savedOmnibus)
                        .build())
                .toList();
        asientoRepository.saveAll(asientos);

        // Registrar movimiento inicial con origen = localidadId y destino = localidadId
        Localidad origen = localidadRepository.findById(dto.getLocalidadId())
                .orElseThrow(() -> new EntityNotFoundException(
                        "Localidad ID " + dto.getLocalidadId() + " no encontrada"));

        MovimientoOmnibus mov = MovimientoOmnibus.builder()
                .omnibus(savedOmnibus)
                .tipo(TipoMovimientoOmnibus.INICIAL)
                .origen(origen)
                .destino(origen)
                .fechaInicio(LocalDateTime.now())
                .fechaFin(LocalDateTime.now())
                .build();
        movimientoOmnibusRepository.save(mov);

        return OmnibusDto.builder()
                    .id(savedOmnibus.getId())
                    .matricula(savedOmnibus.getMatricula())
                    .capacidad(savedOmnibus.getCantidadAsientos())
                    .ubicacionActual(origen.getNombreDepartamento())
                    .activo(savedOmnibus.isActivo())
                    .build();
    }

    @Transactional
    public BulkResponseDto importarOmnibus(MultipartFile file
    ) throws IOException, CsvValidationException {
        BulkResponseDto respuesta = new BulkResponseDto();

        // Validar encabezados
        List<String> headers = leerCabeceras(file);
        List<String> faltantes = REQUIRED_HEADERS.stream()
                .filter(h -> !headers.contains(h))
                .toList();
        if (!faltantes.isEmpty()) {
            String msg = "El archivo CSV no contiene o tiene mal escritos los siguientes encabezados obligatorios: "
                    + String.join(", ", faltantes);
            respuesta.getResults().add(new BulkLineResult(0, false, msg));
            return respuesta;
        }

        // Parsear CSV a beans
        List<OmnibusCsvRepresentation> beans = parseCsv(file, respuesta);

        // Iterar y procesar
        Set<String> vistos = new HashSet<>();
        int fila = 1;
        for (OmnibusCsvRepresentation csv : beans) {
            // validar bean
            Set<ConstraintViolation<OmnibusCsvRepresentation>> viols = validator.validate(csv);
            if (!viols.isEmpty()) {
                String errores = viols.stream()
                        .map(v -> v.getPropertyPath() + ": " + v.getMessage())
                        .collect(Collectors.joining("; "));
                respuesta.getResults().add(new BulkLineResult(fila, false, errores));
                fila++;
                continue;
            }

            String clave = csv.getMatricula().trim().toUpperCase();
            if (!vistos.add(clave)) {
                respuesta.getResults().add(new BulkLineResult(
                        fila, false, "Matrícula duplicada en el archivo: " + csv.getMatricula()
                ));
                fila++;
                continue;
            }

            if (omnibusRepository.existsByMatricula(csv.getMatricula().trim())) {
                respuesta.getResults().add(new BulkLineResult(
                        fila, false, "Ómnibus ya registrado con matrícula: " + csv.getMatricula()
                ));
                fila++;
                continue;
            }

            // validar localidad
            if (!localidadRepository.existsById(csv.getLocalidadId())) {
                respuesta.getResults().add(new BulkLineResult(
                        fila, false, "Localidad inicial no encontrada (ID): " + csv.getLocalidadId()
                ));
                fila++;
                continue;
            }

            try {
                AltaOmnibusDto dto = AltaOmnibusDto.builder()
                        .matricula(csv.getMatricula().trim())
                        .cantidadAsientos(csv.getCantidadAsientos())
                        .localidadId(csv.getLocalidadId())
                        .build();
                crearOmnibus(dto);
                respuesta.getResults().add(new BulkLineResult(fila, true, "OK"));
            } catch (Exception ex) {
                respuesta.getResults().add(new BulkLineResult(fila, false, ex.getMessage()));
            }

            fila++;
        }

        return respuesta;
    }

    public Page<OmnibusDisponibleDto> listarDisponibles(
        FiltroDisponibilidadViajeDto filtro,Pageable pageable
    ) {
        return omnibusRepository.findDisponibles(
                filtro.getOrigenId(),
                filtro.getFechaHoraSalida(),
                filtro.getFechaHoraLlegada(),
                TIPOS_VIAJE,
                filtro.getMinAsientos(),
                pageable).map(o -> {
                    String ubicacion = movimientoOmnibusRepository
                            .findFirstByOmnibusIdAndTipoInAndFechaFinBeforeOrderByFechaFinDesc(
                                    o.getId(),
                                    TIPOS_VIAJE,
                                    filtro.getFechaHoraSalida()
                            )
                            .map(mov -> mov.getDestino().getNombreDepartamento())
                            .orElse("Desconocido");

                    return  OmnibusDisponibleDto.builder()
                            .id(o.getId())
                            .matricula(o.getMatricula())
                            .capacidad(o.getCantidadAsientos())
                            .ubicacionActual(ubicacion)
                            .build();
                });
    }

    private List<String> leerCabeceras(MultipartFile file
    ) throws IOException, CsvValidationException {
        try (var reader = new BufferedReader(
                new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8));
             var csvReader = new com.opencsv.CSVReader(reader)) {

            String[] line = csvReader.readNext();
            if (line == null) return List.of();
            return Arrays.stream(line)
                    .map(String::trim)
                    .toList();
        }
    }

    private List<OmnibusCsvRepresentation> parseCsv(MultipartFile file, BulkResponseDto respuesta
    ) throws IOException {
        try (Reader reader = new BufferedReader(
                new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {

            var strategy = new HeaderColumnNameMappingStrategy<OmnibusCsvRepresentation>();
            strategy.setType(OmnibusCsvRepresentation.class);

            CsvToBean<OmnibusCsvRepresentation> csvToBean = new CsvToBeanBuilder<OmnibusCsvRepresentation>(reader)
                    .withMappingStrategy(strategy)
                    .withIgnoreEmptyLine(true)
                    .withIgnoreLeadingWhiteSpace(true)
                    .withThrowExceptions(false)
                    .build();

            List<OmnibusCsvRepresentation> beans = csvToBean.parse();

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

    @Transactional
    public OmnibusDto cambiarEstado(Long omnibusId, boolean activo) {
        Omnibus omnibus = omnibusRepository.findById(omnibusId)
                .orElseThrow(() -> new EntityNotFoundException("Ómnibus no encontrado: " + omnibusId));

        // Si el nuevo valor es igual al actual, no hacemos nada
        if (omnibus.isActivo() == activo) {
            return DtoService.omnibusToDto(omnibus);
        }

        if (!activo) {
            // Antes de desactivar, chequeo movimientos futuros
            boolean hasFuture = movimientoOmnibusRepository
                    .existsByOmnibusIdAndFechaInicioAfter(omnibusId, LocalDateTime.now());
            if (hasFuture) {
                throw new OmnibusHasFutureMovementsException("No se puede desactivar el ómnibus " + omnibusId + " porque tiene movimientos programados en el futuro");
            }
        }

        omnibus.setActivo(activo);
        Omnibus saved = omnibusRepository.save(omnibus);
        return DtoService.omnibusToDto(saved);
    }

    public Page<OmnibusDto> buscarOmnibusPorFiltro(FiltroBusquedaOmnibusDto filtro, Pageable pageable) {
        String matricula = filtro.getMatricula() == null ? "" : filtro.getMatricula();
        int min = filtro.getMinAsientos() == null ? 0 : filtro.getMinAsientos();
        int max = filtro.getMaxAsientos() == null ? Integer.MAX_VALUE : filtro.getMaxAsientos();

        Page<Omnibus> pagina;
        boolean conFechas = filtro.getFechaHoraSalida() != null && filtro.getFechaHoraLlegada() != null;

        if (conFechas) {
            pagina = omnibusRepository.filtrarOmnibusConFechas(
                    matricula,
                    min,
                    max,
                    filtro.getActivo(),
                    filtro.getLocalidadId(),
                    filtro.getFechaHoraSalida(),
                    filtro.getFechaHoraLlegada(),
                    TIPOS_VIAJE,
                    pageable
            );
        } else {
            pagina = omnibusRepository.filtrarOmnibusSinFechas(
                    matricula,
                    min,
                    max,
                    filtro.getActivo(),
                    pageable
            );
        }

        return pagina.map(o -> {
            String ubicacion;
            if (conFechas) {
                ubicacion = movimientoOmnibusRepository
                        .findFirstByOmnibusIdAndTipoInAndFechaFinBeforeOrderByFechaFinDesc(
                                o.getId(), TIPOS_VIAJE, filtro.getFechaHoraSalida()
                        )
                        .map(m -> m.getDestino().getNombreDepartamento())
                        .orElse("Desconocido");
            } else {
                ubicacion = movimientoOmnibusRepository
                        .findFirstByOmnibusIdAndTipoInAndFechaFinBeforeOrderByFechaFinDesc(
                                o.getId(), TIPOS_VIAJE, LocalDateTime.now()
                        )
                        .map(m -> m.getDestino().getNombreDepartamento())
                        .orElse("Desconocido");
            }

            return OmnibusDto.builder()
                    .id(o.getId())
                    .matricula(o.getMatricula())
                    .capacidad(o.getCantidadAsientos())
                    .ubicacionActual(ubicacion)
                    .activo(o.isActivo())
                    .build();
        });
    }

    public OmnibusConAsientosDto findByIdWithAsientos(Long id) {
        Omnibus o = omnibusRepository
                .findByIdFetchAsientos(id)
                .orElseThrow(() ->
                        new EntityNotFoundException("Ómnibus no encontrado: " + id));

        MovimientoOmnibus ultimo = movimientoOmnibusRepository
                .findFirstByOmnibusIdAndTipoInAndFechaFinBeforeOrderByFechaFinDesc(
                        id,
                        TIPOS_VIAJE,
                        LocalDateTime.now()
                )
                .orElseThrow(() -> new BusinessException(
                        "No hay un registro previo para inferir el origen del viaje expresola ubicacion actual"));

        Localidad ubicacionActual = ultimo.getDestino();

        return DtoService.omnibusConAsientosToDto(o, ubicacionActual, o.getAsientos());
    }
}
