package proyecto2025.charruabus.Service;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import proyecto2025.charruabus.Dto.Estadisticas.EstadisticaOmnibusDto;
import proyecto2025.charruabus.Dto.Estadisticas.EstadisticaViajePorDepartamentoDto;
import proyecto2025.charruabus.Dto.MovimientoOmnibus.AltaViajeExpresoDto;
import proyecto2025.charruabus.Dto.MovimientoOmnibus.MovimientoOmnibusDto;
import proyecto2025.charruabus.Dto.Viaje.FiltroViajeOmnibusDto;
import proyecto2025.charruabus.Exception.BusinessException;
import proyecto2025.charruabus.Exception.WarningException;
import proyecto2025.charruabus.Model.Localidad;
import proyecto2025.charruabus.Model.MovimientoOmnibus;
import proyecto2025.charruabus.Model.Omnibus;
import proyecto2025.charruabus.Repository.LocalidadRepository;
import proyecto2025.charruabus.Repository.MovimientoOmnibusRepository;
import proyecto2025.charruabus.Repository.OmnibusRepository;
import proyecto2025.charruabus.Type.TipoDepartamento;
import proyecto2025.charruabus.Type.TipoMovimientoOmnibus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class MovimientoOmnibusService {
    private final OmnibusRepository omnibusRepository;
    private final LocalidadRepository localidadRepository;
    private final MovimientoOmnibusRepository movimientoOmnibusRepository;

    private static final List<TipoMovimientoOmnibus> TIPOS_VIAJE =
            List.of(TipoMovimientoOmnibus.INICIAL,TipoMovimientoOmnibus.VIAJE,TipoMovimientoOmnibus.EXPRESO);

    @Transactional
    public MovimientoOmnibusDto registrarViajeExpreso(AltaViajeExpresoDto dto) {
        // Cargar ómnibus
        Omnibus omnibus = omnibusRepository.findByIdAndActivoTrue(dto.getOmnibusId())
                .orElseThrow(() -> new EntityNotFoundException("Ómnibus no encontrado"));

        // Validar rango contra solapamientos
        List<MovimientoOmnibus> solapados = movimientoOmnibusRepository
                .findByOmnibusIdAndFechaFinGreaterThanEqualAndFechaInicioLessThanEqual(
                        dto.getOmnibusId(),
                        dto.getFechaHoraSalida(),
                        dto.getFechaHoraLlegada()
                );

        if (!solapados.isEmpty()) {
            throw new BusinessException("Ya hay un viaje o mantenimiento en ese rango");
        }

        // Inferir origen: destino del último movimiento cuyo fin <= nueva salida
        MovimientoOmnibus ultimo = movimientoOmnibusRepository
                .findFirstByOmnibusIdAndTipoInAndFechaFinBeforeOrderByFechaFinDesc(
                        dto.getOmnibusId(),
                        TIPOS_VIAJE,
                        dto.getFechaHoraSalida()
                )
                .orElseThrow(() -> new BusinessException(
                        "No hay un registro previo para inferir el origen del viaje expreso"));

        Localidad origen = ultimo.getDestino();

        // Cargar destino
        Localidad destino = localidadRepository.findById(dto.getDestinoId())
                .orElseThrow(() -> new EntityNotFoundException("Destino no encontrado"));

        if (destino.getId().equals(origen.getId())) {
            throw new BusinessException("El destino no puede ser igual a la ubicación actual del bus");
        }

        // Chequear ruta futura inconsistente
        List<MovimientoOmnibus> futuros =
                movimientoOmnibusRepository.findByOmnibusIdAndTipoInAndFechaInicioAfterAndOrigenIdNotOrderByFechaInicioAsc(
                        dto.getOmnibusId(),
                        TIPOS_VIAJE,
                        dto.getFechaHoraLlegada(),
                        dto.getDestinoId()
                );

        if (!futuros.isEmpty() && !dto.isConfirm()) {
            // Si hay inconsistencia y NO está confirmada, devolvemos warning
            MovimientoOmnibus siguiente = futuros.get(0);
            DateTimeFormatter fmt = DateTimeFormatter
                    .ofPattern("d 'de' MMMM 'de' yyyy 'a las' HH:mm", new Locale("es","ES"));
            String mensaje = String.format(
                    "Atención: el siguiente viaje (ID %d) inicia el %s en '%s', y su origen no coincide con el destino de este viaje.",
                    siguiente.getId(),
                    siguiente.getFechaInicio().format(fmt),
                    siguiente.getOrigen().getNombre()
            );
            throw new WarningException(mensaje);
        }

        // Construir y guardar el movimiento expreso
        MovimientoOmnibus movimiento = MovimientoOmnibus.builder()
                .omnibus(omnibus)
                .tipo(TipoMovimientoOmnibus.EXPRESO)
                .fechaInicio(dto.getFechaHoraSalida())
                .fechaFin(dto.getFechaHoraLlegada())
                .origen(origen)
                .destino(destino)
                .build();

        movimientoOmnibusRepository.save(movimiento);

        return DtoService.movimientoOmnibusToDto(movimiento);
    }

    public Page<MovimientoOmnibusDto> findViajesPorFiltro(Long omnibusId, FiltroViajeOmnibusDto dto, Pageable pageable) {
            return movimientoOmnibusRepository.findViajesPorOmnibusConFiltros(
                    omnibusId,
                    dto.getFechaHoraSalida(),
                    dto.getFechaHoraLlegada(),
                    dto.getTipos(),
                    dto.getOrigenId(),
                    dto.getDestinoId(),
                    pageable)
                .map(DtoService::movimientoOmnibusToDto);
    }

    private LocalDateTime inicioDe(LocalDate fecha) {
        return (fecha != null) ? fecha.atStartOfDay() : LocalDate.of(2000, 1, 1).atStartOfDay();
    }

    private LocalDateTime finDe(LocalDate fecha) {
        return (fecha != null) ? fecha.atTime(LocalTime.MAX) : LocalDateTime.now();
    }

    // Estadísticas
    // 1 - VIAJES POR DEPARTAMENTO (PANTALLA - PAGINADO)
    public Page<EstadisticaViajePorDepartamentoDto> obtenerViajesPorDepartamentoPageable(
        LocalDate fechaInicio, LocalDate fechaFin,TipoDepartamento origen, TipoDepartamento destino,String ordenarPor, boolean ascendente, Pageable pageable
    ) {
        LocalDateTime desde = inicioDe(fechaInicio);
        LocalDateTime hasta = finDe(fechaFin);

        if (origen != null && destino != null) {
            long cantidad = movimientoOmnibusRepository
                    .contarViajesEntreDepartamentos(desde, hasta, origen, destino);
            EstadisticaViajePorDepartamentoDto dto = new EstadisticaViajePorDepartamentoDto(destino.name(), cantidad);
            return new PageImpl<>(List.of(dto), pageable, 1);
        }

        if (origen != null) {
            return movimientoOmnibusRepository
                .contarViajesAgrupadoPorDestinoPageable(desde, hasta, origen, ordenarPor, ascendente, pageable);
        }

        if (origen == null && destino != null) {
            return movimientoOmnibusRepository
                .contarViajesAgrupadoPorOrigenPageable(desde, hasta, destino, ordenarPor, ascendente, pageable);
        }

        return movimientoOmnibusRepository
            .contarViajesTotalesPageable(desde, hasta, ordenarPor, ascendente, pageable);
    }

    // 2 y 3 - VIAJES POR DEPARTAMENTO (EXPORTACIÓN - LIST)
    public List<EstadisticaViajePorDepartamentoDto> obtenerViajesPorDepartamentoOrdenado(
        LocalDate fechaInicio, LocalDate fechaFin,TipoDepartamento origen, TipoDepartamento destino,String ordenarPor, boolean ascendente
    ) {
        LocalDateTime desde = inicioDe(fechaInicio);
        LocalDateTime hasta = finDe(fechaFin);

        if (origen != null && destino != null) {
            long cantidad = movimientoOmnibusRepository
                    .contarViajesEntreDepartamentos(desde, hasta, origen, destino);
            return List.of(new EstadisticaViajePorDepartamentoDto(destino.name(), cantidad));
        }

        if (origen != null) {
            return movimientoOmnibusRepository
                    .contarViajesAgrupadoPorDestinoOrdenado(desde, hasta, origen, ordenarPor, ascendente);
        }

        if (destino != null) {
            return movimientoOmnibusRepository
                    .contarViajesAgrupadoPorOrigenOrdenado(desde, hasta, destino, ordenarPor, ascendente);
        }

        return movimientoOmnibusRepository
                .contarViajesTotalesOrdenado(desde, hasta);
    }

    // 4 - VIAJES POR OMNIBUS (PANTALLA)
    public Page<EstadisticaOmnibusDto> obtenerCantidadViajesPorOmnibusPageable(
        LocalDate fechaInicio, LocalDate fechaFin,String ordenarPor, boolean ascendente, Pageable pageable
    ) {
        LocalDateTime desde = inicioDe(fechaInicio);
        LocalDateTime hasta = finDe(fechaFin);

        return movimientoOmnibusRepository
                .contarViajesPorOmnibusPageable(desde, hasta, ordenarPor, ascendente, pageable);
    }

    // 5 - MANTENIMIENTOS POR OMNIBUS (PANTALLA)
    public Page<EstadisticaOmnibusDto> obtenerCantidadMantenimientosPorOmnibusPageable(
        LocalDate fechaInicio, LocalDate fechaFin,String ordenarPor, boolean ascendente, Pageable pageable
    ) {
        LocalDateTime desde = inicioDe(fechaInicio);
        LocalDateTime hasta = finDe(fechaFin);

        return movimientoOmnibusRepository
                .contarMantenimientosPorOmnibusPageable(desde, hasta, ordenarPor, ascendente, pageable);
    }

    // 6 y 7 - EXPORTAR VIAJES POR OMNIBUS
    public List<EstadisticaOmnibusDto> obtenerCantidadViajesPorOmnibusOrdenado(
        LocalDate fechaInicio, LocalDate fechaFin,String ordenarPor, boolean ascendente
    ) {
        LocalDateTime desde = inicioDe(fechaInicio);
        LocalDateTime hasta = finDe(fechaFin);

        return movimientoOmnibusRepository
                .contarViajesPorOmnibusOrdenado(desde, hasta, ordenarPor, ascendente);
    }

    // 8 y 9 - EXPORTAR MANTENIMIENTOS POR OMNIBUS
    public List<EstadisticaOmnibusDto> obtenerCantidadMantenimientosPorOmnibusOrdenado(
        LocalDate fechaInicio, LocalDate fechaFin, String ordenarPor, boolean ascendente
    ) {
        LocalDateTime desde = inicioDe(fechaInicio);
        LocalDateTime hasta = finDe(fechaFin);

        return movimientoOmnibusRepository
                .contarMantenimientosPorOmnibusOrdenado(desde, hasta, ordenarPor, ascendente);
    }
}
