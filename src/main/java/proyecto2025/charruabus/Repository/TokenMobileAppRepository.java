package proyecto2025.charruabus.Repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import proyecto2025.charruabus.Model.TokenMobileApp;

import java.util.List;
import java.util.Optional;

@Repository
public interface TokenMobileAppRepository extends JpaRepository<TokenMobileApp, Long> {
    @Query("SELECT t FROM TokenMobileApp t WHERE t.token = :deviceToken")
    Optional<TokenMobileApp> findByDeviceToken(@Param("deviceToken") String deviceToken);

    List<TokenMobileApp> findByClienteId(Long id);
}
