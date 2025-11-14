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
import proyecto2025.charruabus.Dto.Localidad.AltaLocalidadDto;
import proyecto2025.charruabus.Dto.Localidad.FiltroBusquedaLocalidadDto;
import proyecto2025.charruabus.Dto.Localidad.LocalidadDto;
import proyecto2025.charruabus.Dto.Localidad.LocalidadNombreDepartamentoDto;
import proyecto2025.charruabus.Exception.LocalidadAlreadyExistsException;
import proyecto2025.charruabus.Helper.LocalidadCsvRepresentation;
import proyecto2025.charruabus.Model.Localidad;
import proyecto2025.charruabus.Model.Parada;
import proyecto2025.charruabus.Repository.LocalidadRepository;
import proyecto2025.charruabus.Repository.ParadaRepository;
import proyecto2025.charruabus.Type.TipoDepartamento;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class LocalidadService {
    private final LocalidadRepository repository;
    private final ParadaRepository paradaRepository;
    private final Validator validator;

    private static final List<String> REQUIRED_HEADERS = List.of(
            "nombre","departamento"
    );
    private final LocalidadRepository localidadRepository;

    public LocalidadDto altaLocalidad(AltaLocalidadDto dto) {
        if (repository.existsByNombreAndDepartamento(dto.getNombre(), dto.getDepartamento())) {
            throw new LocalidadAlreadyExistsException(
                    String.format("Ya existe una localidad '%s' en el departamento '%s'",
                            dto.getNombre(), dto.getDepartamento())
            );
        }

        Localidad localidad = Localidad.builder()
                .nombre(dto.getNombre())
                .departamento(dto.getDepartamento())
                .build();

        Localidad localidadGuardada = repository.save(localidad);
        return DtoService.localidadToDto(localidadGuardada);
    }

    public Page<LocalidadDto> listarPaginado(FiltroBusquedaLocalidadDto dto, Pageable pageable) {
        return localidadRepository.filtrarLocalidad(dto.getNombre(), dto.getDepartamentos(), pageable)
                .map(DtoService::localidadToDto);
    }

    public List<LocalidadNombreDepartamentoDto> listarTodas() {
        List<LocalidadNombreDepartamentoDto> lista = repository.findAll().stream()
                .map(l -> LocalidadNombreDepartamentoDto.builder()
                        .id(l.getId())
                        .nombreConDepartamento(l.getNombreDepartamento())
                        .build()
                ).sorted(Comparator.comparing(LocalidadNombreDepartamentoDto::getNombreConDepartamento))
                .collect(Collectors.toCollection(ArrayList::new));

        return lista;
    }

    public LocalidadDto findById(Long id) {
        Localidad localidad = repository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Localidad no encontrada: " + id));
        return DtoService.localidadToDto(localidad);
    }

    @Transactional
    public BulkResponseDto importarLocalidades(MultipartFile file
    ) throws IOException, CsvValidationException {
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

        List<LocalidadCsvRepresentation> beans = parseCsv(file, respuesta);
        Set<String> vistosEnArchivo = new HashSet<>();

        List<Localidad> exitos = new ArrayList<>();
        int fila = 1;
        for (LocalidadCsvRepresentation csvBean : beans) {
            Set<ConstraintViolation<LocalidadCsvRepresentation>> viols = validator.validate(csvBean);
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

            String deptRaw = csvBean.getDepartamento().trim().toUpperCase();
            TipoDepartamento depto;
            try {
                depto = TipoDepartamento.valueOf(deptRaw);
            } catch (IllegalArgumentException ex) {
                respuesta.getResults().add(new BulkLineResult(fila, false,
                        "Departamento inválido: " + csvBean.getDepartamento()));
                fila++;
                continue;
            }

            String clave = csvBean.getNombre().trim().toLowerCase() + "|" + depto.name();

            if (!vistosEnArchivo.add(clave)) {
                respuesta.getResults().add(new BulkLineResult(fila, false,
                        "Localidad duplicada en el archivo: " +  csvBean.getNombre() + " / " + depto.name()));
                fila++;
                continue;
            }

            if (repository.existsByNombreAndDepartamento(
                    csvBean.getNombre().trim(),
                    depto)) {
                respuesta.getResults().add(new BulkLineResult(
                        fila, false,
                        "Localidad ya registrada en el sistema: "
                                + csvBean.getNombre() + " / " + depto.name()
                ));
                fila++;
                continue;
            }

            try {
                Localidad loc = Localidad.builder()
                        .nombre(csvBean.getNombre().trim())
                        .departamento(depto)
                        .build();

                exitos.add(loc);
                respuesta.getResults().add(new BulkLineResult(fila, true, "OK"));
            } catch (Exception ex) {
                respuesta.getResults().add(new BulkLineResult(fila, false, ex.getMessage()));
            }
            fila++;
        }

        repository.saveAll(exitos);
        return respuesta;
    }

    private List<String> leerCabeceras(MultipartFile file
    ) throws IOException, CsvValidationException {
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

    private List<LocalidadCsvRepresentation> parseCsv(MultipartFile file, BulkResponseDto respuesta
    ) throws IOException {
        try (Reader reader = new BufferedReader(new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            HeaderColumnNameMappingStrategy<LocalidadCsvRepresentation> strategy =
                    new HeaderColumnNameMappingStrategy<>();
            strategy.setType(LocalidadCsvRepresentation.class);

            CsvToBean<LocalidadCsvRepresentation> csvToBean = new CsvToBeanBuilder<LocalidadCsvRepresentation>(reader)
                    .withMappingStrategy(strategy)
                    .withIgnoreEmptyLine(true)
                    .withIgnoreLeadingWhiteSpace(true)
                    .withThrowExceptions(false)
                    .build();

            List<LocalidadCsvRepresentation> beans = csvToBean.parse();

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

    public List<LocalidadNombreDepartamentoDto> obtenerLocalidadesOrigenValidas() {
        List<Parada> paradas = paradaRepository.findParadasDeViajesFuturos();

        Set<Long> idsIncluidos = new HashSet<>();

        return paradas.stream()
                .filter(parada -> !parada.getLocalidad().getId().equals(parada.getViaje().getParadas().getLast().getLocalidad().getId()))
                .map(parada -> LocalidadNombreDepartamentoDto.builder()
                        .id(parada.getLocalidad().getId())
                        .nombreConDepartamento(parada.getLocalidad().getNombreDepartamento())
                        .build()
                )
                .filter(dto -> idsIncluidos.add(dto.getId()))
                .sorted(Comparator.comparing(LocalidadNombreDepartamentoDto::getNombreConDepartamento))
                .toList();
    }

    public List<LocalidadNombreDepartamentoDto> obtenerDestinosPosibles(Long idLocalidadOrigen) {
        List<Parada> paradasDestino = paradaRepository.findDestinosPosterioresPorOrigen(idLocalidadOrigen);

        Set<Long> idsIncluidos = new HashSet<>();

        return paradasDestino.stream()
                .map(parada -> LocalidadNombreDepartamentoDto.builder()
                        .id(parada.getLocalidad().getId())
                        .nombreConDepartamento(parada.getLocalidad().getNombreDepartamento())
                        .build()
                )
                .filter(dto -> idsIncluidos.add(dto.getId()))
                .sorted(Comparator.comparing(LocalidadNombreDepartamentoDto::getNombreConDepartamento))
                .toList();
    }

}
