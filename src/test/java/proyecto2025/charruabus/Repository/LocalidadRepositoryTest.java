package proyecto2025.charruabus.Repository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.annotation.DirtiesContext;
import proyecto2025.charruabus.Model.Localidad;
import proyecto2025.charruabus.Type.TipoDepartamento;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_CLASS)
class LocalidadRepositoryTest {

    @Autowired
    private LocalidadRepository localidadRepository;

    private Localidad crearLocalidad(String nombre, TipoDepartamento depto) {
        return localidadRepository.save(
                Localidad.builder()
                        .nombre(nombre)
                        .departamento(depto)
                        .build()
        );
    }

    @Test
    void testExistsByNombreAndDepartamentoTrue() {
        crearLocalidad("Las Piedras", TipoDepartamento.CANELONES);

        boolean existe = localidadRepository.existsByNombreAndDepartamento("Las Piedras", TipoDepartamento.CANELONES);

        assertThat(existe).isTrue();
    }

    @Test
    void testExistsByNombreAndDepartamentoFalse() {
        crearLocalidad("Las Piedras", TipoDepartamento.CANELONES);

        boolean existe = localidadRepository.existsByNombreAndDepartamento("Las Piedras", TipoDepartamento.MONTEVIDEO);

        assertThat(existe).isFalse();
    }

    @Test
    void testFiltrarLocalidadPorNombre() {
        crearLocalidad("San Ramón", TipoDepartamento.CANELONES);
        crearLocalidad("San José", TipoDepartamento.SAN_JOSE);
        crearLocalidad("Durazno", TipoDepartamento.DURAZNO);

        var resultado = localidadRepository.filtrarLocalidad("san", null, PageRequest.of(0, 10));

        assertThat(resultado.getTotalElements()).isEqualTo(2);
        assertThat(resultado.getContent())
                .extracting("nombre")
                .containsExactlyInAnyOrder("San Ramón", "San José");
    }

    @Test
    void testFiltrarLocalidadPorDepartamento() {
        crearLocalidad("Treinta y Tres", TipoDepartamento.TREINTA_Y_TRES);
        crearLocalidad("Florida", TipoDepartamento.FLORIDA);
        crearLocalidad("Trinidad", TipoDepartamento.FLORES);

        var resultado = localidadRepository.filtrarLocalidad(null, List.of(TipoDepartamento.FLORIDA, TipoDepartamento.FLORES), PageRequest.of(0, 10));

        assertThat(resultado.getTotalElements()).isEqualTo(2);
        assertThat(resultado.getContent())
                .extracting("departamento")
                .containsExactlyInAnyOrder(TipoDepartamento.FLORIDA, TipoDepartamento.FLORES);
    }

    @Test
    void testFiltrarLocalidadPorNombreYDepartamento() {
        crearLocalidad("Carmelo", TipoDepartamento.COLONIA);
        crearLocalidad("Cardona", TipoDepartamento.SORIANO);
        crearLocalidad("Canelones", TipoDepartamento.CANELONES);

        var resultado = localidadRepository.filtrarLocalidad("ca", List.of(TipoDepartamento.COLONIA, TipoDepartamento.CANELONES), PageRequest.of(0, 10));

        assertThat(resultado.getTotalElements()).isEqualTo(2);
        assertThat(resultado.getContent())
                .extracting("nombre")
                .containsExactlyInAnyOrder("Carmelo", "Canelones");
    }

    @Test
    void testFiltrarLocalidadSinFiltros() {
        crearLocalidad("Artigas", TipoDepartamento.ARTIGAS);
        crearLocalidad("Salto", TipoDepartamento.SALTO);

        var resultado = localidadRepository.filtrarLocalidad(null, null, PageRequest.of(0, 10));

        assertThat(resultado.getTotalElements()).isEqualTo(2);
    }

    @Test
    void testFiltrarLocalidadSinResultados() {
        crearLocalidad("Rivera", TipoDepartamento.RIVERA);

        var resultado = localidadRepository.filtrarLocalidad("xyz", List.of(TipoDepartamento.MALDONADO), PageRequest.of(0, 10));

        assertThat(resultado.getTotalElements()).isZero();
    }
}
