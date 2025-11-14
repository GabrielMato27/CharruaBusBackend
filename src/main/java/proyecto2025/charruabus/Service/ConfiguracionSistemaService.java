package proyecto2025.charruabus.Service;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import proyecto2025.charruabus.Dto.ConfiguracionSistema.AltaConfiguracionDto;
import proyecto2025.charruabus.Dto.ConfiguracionSistema.ConfiguracionSistemaDto;
import proyecto2025.charruabus.Model.ConfiguracionSistema;
import proyecto2025.charruabus.Repository.ConfiguracionSistemaRepository;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ConfiguracionSistemaService {
    private final ConfiguracionSistemaRepository configuracionSistemaRepository;

    public Page<ConfiguracionSistemaDto> findAll(String nombreFiltro, Pageable pageable) {
        String filtro = nombreFiltro == null ? "" : nombreFiltro;
        return configuracionSistemaRepository
                .findByNombreContainingIgnoreCase(filtro, pageable)
                .map(configuracionSistema -> {
                    return ConfiguracionSistemaDto.builder()
                            .id(configuracionSistema.getId())
                            .nombre(configuracionSistema.getNombre())
                            .valorInt(configuracionSistema.getValorInt())
                            .valor(configuracionSistema.getValor())
                            .build();
                });
    }

    public ConfiguracionSistemaDto findById(Long id) {
        ConfiguracionSistema configuracionSistema = configuracionSistemaRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("No encontrada configuración con id " + id));
        return DtoService.configuracionToDto(configuracionSistema);
    }

    public ConfiguracionSistemaDto findByNombre(String nombre) {
        ConfiguracionSistema configuracionSistema = configuracionSistemaRepository.findByNombre(nombre)
                .orElseThrow(() -> new EntityNotFoundException("No encontrada configuración con nombre " + nombre));
        return DtoService.configuracionToDto(configuracionSistema);
    }

    public ConfiguracionSistemaDto addConfiguracion(AltaConfiguracionDto dto) {
        if (configuracionSistemaRepository.findByNombre(dto.getNombre()).isPresent()) {
            throw new IllegalArgumentException(
                    "Ya existe una configuración con nombre: " + dto.getNombre()
            );
        }
        ConfiguracionSistema configuracionSistema = ConfiguracionSistema.builder()
                .nombre(dto.getNombre())
                .valorInt(dto.getValorInt())
                .valor(dto.getValor())
                .build();
        configuracionSistemaRepository.save(configuracionSistema);

        return DtoService.configuracionToDto(configuracionSistema);
    }

    public ConfiguracionSistemaDto editConfiguracion(ConfiguracionSistemaDto dto) {
        Long id = dto.getId();
        ConfiguracionSistema existente = configuracionSistemaRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException(
                        "No existe configuración con id: " + id
                ));

        Optional<ConfiguracionSistema> porNombre = configuracionSistemaRepository.findByNombre(dto.getNombre());
        if (porNombre.isPresent() && !porNombre.get().getId().equals(id)) {
            throw new IllegalArgumentException(
                    "Ya existe otra configuración con nombre: " + dto.getNombre()
            );
        }

        existente.setNombre(dto.getNombre());
        existente.setValorInt(dto.getValorInt());
        existente.setValor(dto.getValor());
        ConfiguracionSistema updated = configuracionSistemaRepository.save(existente);
        return DtoService.configuracionToDto(updated);
    }

    public void deleteConfiguracion(Long id) {
        ConfiguracionSistema entidad = configuracionSistemaRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException(
                        "No existe configuración con id: " + id
                ));

        configuracionSistemaRepository.delete(entidad);
    }

    public String getValorConfiguracion(String nombre, String valorDefault) {
        return configuracionSistemaRepository.findByNombre(nombre)
                .map(cfg -> cfg.getValor() != null
                        ? cfg.getValor()
                        : valorDefault)
                .orElse(valorDefault);
    }

    public int getValorConfiguracionInt(String nombre, int valorDefault) {
        return configuracionSistemaRepository.findByNombre(nombre)
                .map(cfg -> cfg.getValorInt() != null
                        ? cfg.getValorInt()
                        : valorDefault)
                .orElse(valorDefault);
    }
}
