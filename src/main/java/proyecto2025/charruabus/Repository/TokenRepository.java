package proyecto2025.charruabus.Repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import proyecto2025.charruabus.Model.Token;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface TokenRepository extends JpaRepository<Token, Long> {
    @Query(value = """
      select t from Token t inner join Usuario u\s
      on t.usuario.id = u.id\s
      where u.id = :id and t.revocado = false\s""")
    List<Token> findAllValidTokenByUser(Long id);

    Optional<Token> findByToken(String token);

    // Estadísticas
    // ====== ENDPOINTS 22, 23, 24 - Logueos por usuario ======
    @Query("""
    SELECT t.usuario.email, COUNT(t)
    FROM Token t
    WHERE t.usuario.email IS NOT NULL
        AND t.fechaEmision BETWEEN :desde AND :hasta
    GROUP BY t.usuario.email""")
    List<Object[]> contarLogueosPorUsuario(
            @Param("desde") LocalDateTime desde,
            @Param("hasta") LocalDateTime hasta
    );

}
