package proyecto2025.charruabus.Repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import proyecto2025.charruabus.Model.Usuario;
import proyecto2025.charruabus.Type.TipoRol;

import java.util.List;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {
    Optional<Usuario> findByEmail(String email);

    Optional<Usuario> findByEmailAndActivoTrue(String email);

    @Query(value = """
        SELECT u
        FROM Usuario u
        WHERE (LOWER(u.nombre) LIKE LOWER(CONCAT('%', :nombre, '%')) OR :nombre IS NULL)
          AND (LOWER(u.apellido) LIKE LOWER(CONCAT('%',:apellido,'%')) OR :apellido IS NULL)
          AND (u.documento LIKE CONCAT('%', :documento, '%') OR :documento IS NULL)
          AND (LOWER(u.email) LIKE LOWER(CONCAT('%', :email, '%')) OR :email IS NULL)
          AND (:roles IS NULL OR u.rol IN :roles)
          AND (:activo IS NULL OR u.activo = :activo)""",
            countQuery = """
        SELECT COUNT(u)
        FROM Usuario u
        WHERE (LOWER(u.nombre) LIKE LOWER(CONCAT('%', :nombre, '%')) OR :nombre IS NULL)
          AND (LOWER(u.apellido) LIKE LOWER(CONCAT('%',:apellido,'%')) OR :apellido IS NULL)
          AND (u.documento LIKE CONCAT('%', :documento, '%') OR :documento IS NULL)
          AND (LOWER(u.email) LIKE LOWER(CONCAT('%', :email, '%')) OR :email IS NULL)
          AND (:roles  IS NULL OR u.rol IN :roles)
          AND (:activo IS NULL OR u.activo = :activo)"""
    )
    Page<Usuario> filtrarUsuarios(
        @Param("nombre") String nombre,
        @Param("apellido") String apellido,
        @Param("documento") String documento,
        @Param("email")  String email,
        @Param("roles") List<TipoRol> roles,
        @Param("activo") Boolean activo,
        Pageable pageable
    );

    @Query("""
    SELECT u FROM Usuario u
    WHERE u.rol = 'CLIENTE'
      AND u.activo = true
      AND u.emailVerificado = true
      AND :texto IS NOT NULL
      AND TRIM(:texto) <> ''
      AND (
           LOWER(u.email) LIKE LOWER(CONCAT('%', TRIM(:texto), '%'))
           OR LOWER(u.documento) LIKE LOWER(CONCAT('%', TRIM(:texto), '%'))
      )
""")
    Page<Usuario> buscarClientesPorTexto(@Param("texto") String texto, Pageable pageable);

    // Estadísticas
    // ====== ENDPOINTS 16, 18, 19 - Usuarios por tipo (ROL) ======
    @Query("SELECT u.rol, COUNT(u) FROM Usuario u WHERE u.activo = true GROUP BY u.rol")
    List<Object[]> contarUsuariosPorRol();

}
