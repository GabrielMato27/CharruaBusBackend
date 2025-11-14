package proyecto2025.charruabus.Repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import proyecto2025.charruabus.Model.ConfiguracionSistema;

import java.util.Optional;

public interface ConfiguracionSistemaRepository extends JpaRepository<ConfiguracionSistema, Long>{
	Optional<ConfiguracionSistema> findByNombre(String nombre);
	Page<ConfiguracionSistema> findByNombreContainingIgnoreCase(String nombre, Pageable pageable);
}
