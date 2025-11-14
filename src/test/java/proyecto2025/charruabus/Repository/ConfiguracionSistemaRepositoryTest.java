package proyecto2025.charruabus.Repository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.annotation.DirtiesContext;
import proyecto2025.charruabus.Model.ConfiguracionSistema;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_CLASS)
class ConfiguracionSistemaRepositoryTest {

    @Autowired
    private ConfiguracionSistemaRepository configuracionSistemaRepository;

    private ConfiguracionSistema crearConfiguracion(String nombre, Integer valorInt, String valor) {
        ConfiguracionSistema config = ConfiguracionSistema.builder()
                .nombre(nombre)
                .valorInt(valorInt)
                .valor(valor)
                .build();
        return configuracionSistemaRepository.save(config);
    }

    @Test
    void testFindByNombreExistente() {
        crearConfiguracion("limite_pasajes", 5, null);

        Optional<ConfiguracionSistema> resultado = configuracionSistemaRepository.findByNombre("limite_pasajes");

        assertThat(resultado).isPresent();
        assertThat(resultado.get().getNombre()).isEqualTo("limite_pasajes");
    }

    @Test
    void testFindByNombreInexistente() {
        Optional<ConfiguracionSistema> resultado = configuracionSistemaRepository.findByNombre("inexistente");

        assertThat(resultado).isNotPresent();
    }

    @Test
    void testFindByNombreContainingIgnoreCaseCoincideParcial() {
        crearConfiguracion("limite_pasajes", 5, null);
        crearConfiguracion("descuento_pasajes", null, "15%");
        crearConfiguracion("tiempo_venta", 30, null);

        var resultados = configuracionSistemaRepository.findByNombreContainingIgnoreCase("pasaje", PageRequest.of(0, 10));

        assertThat(resultados.getTotalElements()).isEqualTo(2);
        assertThat(resultados.getContent())
                .extracting("nombre")
                .containsExactlyInAnyOrder("limite_pasajes", "descuento_pasajes");
    }

    @Test
    void testFindByNombreContainingIgnoreCaseSinCoincidencias() {
        crearConfiguracion("limite_pasajes", 5, null);

        var resultados = configuracionSistemaRepository.findByNombreContainingIgnoreCase("nadaquever", PageRequest.of(0, 10));

        assertThat(resultados.getTotalElements()).isZero();
        assertThat(resultados.getContent()).isEmpty();
    }
}
