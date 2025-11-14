package proyecto2025.charruabus.Repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import proyecto2025.charruabus.Model.NotificacionUsuario;

import java.util.List;

public interface NotificacionUsuarioRepository extends JpaRepository<NotificacionUsuario, Long>{
	Page<NotificacionUsuario> findByClienteId(Long clienteId, Pageable pageable);
	List<NotificacionUsuario> findByClienteIdAndLeidoFalse(Long clienteId);
	long countByClienteIdAndLeidoFalse(Long clienteId);
}
