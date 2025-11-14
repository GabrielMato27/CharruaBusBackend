package proyecto2025.charruabus.Repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import proyecto2025.charruabus.Model.Localidad;
import proyecto2025.charruabus.Type.TipoDepartamento;

import java.util.List;

public interface LocalidadRepository extends JpaRepository<Localidad, Long> {
    boolean existsByNombreAndDepartamento(String nombre, TipoDepartamento departamento);

    @Query(value = """
        SELECT l
        FROM Localidad l
        WHERE (LOWER(l.nombre) LIKE LOWER(CONCAT('%', :nombre, '%')) OR :nombre IS NULL)
           AND (:departamentos  IS NULL OR l.departamento IN :departamentos)
      """,
            countQuery = """
        SELECT COUNT(l)
        FROM Localidad l
        WHERE (LOWER(l.nombre) LIKE LOWER(CONCAT('%', :nombre, '%')) OR :nombre IS NULL)
           AND (:departamentos IS NULL OR l.departamento IN :departamentos)
      """
    )
    Page<Localidad> filtrarLocalidad(
            @Param("nombre") String nombre,
            @Param("departamentos") List<TipoDepartamento> departamentos,
            Pageable pageable
    );
}
