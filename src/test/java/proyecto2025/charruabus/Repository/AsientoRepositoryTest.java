package proyecto2025.charruabus.Repository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.annotation.DirtiesContext;
import proyecto2025.charruabus.Model.Asiento;
import proyecto2025.charruabus.Model.Omnibus;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_CLASS)
class AsientoRepositoryTest {

    @Autowired
    private AsientoRepository asientoRepository;

    @Autowired
    private OmnibusRepository omnibusRepository;

    @Test
    void testFindByOmnibusIdConResultados() {
        Omnibus omnibus = Omnibus.builder()
                .matricula("ABC123")
                .activo(true)
                .cantidadAsientos(2).build();
        omnibus = omnibusRepository.save(omnibus);

        Asiento a1 = Asiento.builder().numero(1).omnibus(omnibus).build();
        Asiento a2 = Asiento.builder().numero(2).omnibus(omnibus).build();

        asientoRepository.saveAll(List.of(a1, a2));

        List<Asiento> encontrados = asientoRepository.findByOmnibusId(omnibus.getId());

        assertThat(encontrados).hasSize(2);
        assertThat(encontrados)
                .extracting("numero")
                .containsExactlyInAnyOrder(1, 2);
    }

    @Test
    void testFindByOmnibusIdOmnibusNoExistente() {
        List<Asiento> encontrados = asientoRepository.findByOmnibusId(999L);
        assertThat(encontrados).isEmpty();
    }
}
