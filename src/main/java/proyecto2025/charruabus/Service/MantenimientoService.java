package proyecto2025.charruabus.Service;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import proyecto2025.charruabus.Dto.Mantenimiento.AsignarMantenimientoDto;
import proyecto2025.charruabus.Dto.Mantenimiento.MantenimientoDto;
import proyecto2025.charruabus.Exception.MovimientoInvalidDateRangeException;
import proyecto2025.charruabus.Model.Mantenimiento;
import proyecto2025.charruabus.Model.MovimientoOmnibus;
import proyecto2025.charruabus.Model.Omnibus;
import proyecto2025.charruabus.Repository.MovimientoOmnibusRepository;
import proyecto2025.charruabus.Repository.OmnibusRepository;
import proyecto2025.charruabus.Type.TipoMovimientoOmnibus;

import java.util.List;

@Service
@RequiredArgsConstructor
public class MantenimientoService {
    private final OmnibusRepository omnibusRepository;
    private final MovimientoOmnibusRepository movimientoOmnibusRepository;

    @Transactional
    public MantenimientoDto asignarMantenimiento(AsignarMantenimientoDto dto) {
        Omnibus omnibus = omnibusRepository.findByIdAndActivoTrue(dto.getIdOmnibus())
                .orElseThrow(() -> new EntityNotFoundException("Ómnibus activo no encontrado"));

        if (dto.getFechaFin().isBefore(dto.getFechaInicio())) {
            throw new RuntimeException("La fecha de fin no puede ser anterior a la fecha de inicio.");
        }

        // Verifica solapamiento de cualquier tipo de MovimientoOmnibus
        List<MovimientoOmnibus> solapados = movimientoOmnibusRepository
                .findByOmnibusIdAndFechaFinGreaterThanEqualAndFechaInicioLessThanEqual(
                        omnibus.getId(),
                        dto.getFechaInicio(),
                        dto.getFechaFin()
                );

        if (!solapados.isEmpty()) {
            throw new MovimientoInvalidDateRangeException("El ómnibus ya tiene un viaje o mantenimiento en ese rango de fechas.");
        }

        Mantenimiento mantenimiento = Mantenimiento.builder()
                .motivo(dto.getMotivo())
                .build();

        // Luego creamos el MovimientoOmnibus de tipo MANTENIMIENTO
        MovimientoOmnibus movimiento = MovimientoOmnibus.builder()
                .omnibus(omnibus)
                .tipo(TipoMovimientoOmnibus.MANTENIMIENTO)
                .fechaInicio(dto.getFechaInicio())
                .fechaFin(dto.getFechaFin())
                .mantenimiento(mantenimiento)
                .build();

        mantenimiento.setMovimiento(movimiento);
        movimientoOmnibusRepository.save(movimiento);

        return DtoService.mantenimientoToDto(mantenimiento);
    }
}
