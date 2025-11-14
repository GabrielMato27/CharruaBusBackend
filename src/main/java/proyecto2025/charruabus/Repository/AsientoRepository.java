package proyecto2025.charruabus.Repository;

import org.springframework.data.jpa.repository.JpaRepository;
import proyecto2025.charruabus.Model.Asiento;

import java.util.List;

public interface AsientoRepository extends JpaRepository<Asiento, Long> {
    List<Asiento> findByOmnibusId(Long omnibusId);
}
