package proyecto2025.charruabus.Repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import proyecto2025.charruabus.Model.VerificationToken;
import proyecto2025.charruabus.Type.TipoTokenVerificacion;

import java.util.List;
import java.util.Optional;

@Repository
public interface VerificationTokenRepository extends JpaRepository<VerificationToken, Long> {
    @Query("SELECT v FROM VerificationToken v " +
            "WHERE v.usuario.id = :usuarioId " +
            "AND v.token = :token " +
            "AND v.tipo = :tipo")
    Optional<VerificationToken> findByUsuarioIdAndTokenAndTipo(
            @Param("usuarioId") Long usuarioId,
            @Param("token") String token,
            @Param("tipo") TipoTokenVerificacion tipo
    );

    @Query("SELECT v FROM VerificationToken v " +
            "WHERE v.usuario.id = :usuarioId " +
            "AND v.tipo = :tipo " +
            "AND v.usado = false")
    List<VerificationToken> findAllByUsuarioIdAndTipoAndUsadoFalse(
            @Param("usuarioId") Long usuarioId,
            @Param("tipo") TipoTokenVerificacion tipo
    );
}
