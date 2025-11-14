package proyecto2025.charruabus.Repository;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;
import proyecto2025.charruabus.Model.Cliente;

import java.util.List;

@Repository
public interface ClienteRepository extends CrudRepository<Cliente, Long> {

    // Estadísticas
    // ====== ENDPOINTS 16, 18, 19 - Usuarios por tipo (CLIENTE) ======
    @Query("SELECT c.situacionLaboral, COUNT(c) FROM Cliente c WHERE c.activo = true GROUP BY c.situacionLaboral")
    List<Object[]> contarClientesPorCategoria();

}
