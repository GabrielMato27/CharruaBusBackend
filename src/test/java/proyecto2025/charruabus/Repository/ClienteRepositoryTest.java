package proyecto2025.charruabus.Repository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.annotation.DirtiesContext;
import proyecto2025.charruabus.Model.Cliente;
import proyecto2025.charruabus.Type.TipoCategoriaCliente;
import proyecto2025.charruabus.Type.TipoDocumento;
import proyecto2025.charruabus.Type.TipoRol;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_CLASS)
class ClienteRepositoryTest {

    @Autowired
    private ClienteRepository clienteRepository;

    private Cliente crearCliente(String email, TipoCategoriaCliente categoria) {
        return Cliente.builder()
                .nombre("Nombre")
                .apellido("Apellido")
                .email(email)
                .password("secret")
                .documento("123" + email.hashCode())
                .tipoDocumento(TipoDocumento.CEDULA)
                .rol(TipoRol.CLIENTE)
                .emailVerificado(true)
                .activo(true)
                .fechaNacimiento(LocalDate.of(1990, 1, 1))
                .situacionLaboral(categoria)
                .build();
    }

    @Test
    void testContarClientesPorCategoria() {
        Cliente estudiante = crearCliente("estudiante@mail.com", TipoCategoriaCliente.ESTUDIANTE);
        Cliente trabajador = crearCliente("trabajador@mail.com", TipoCategoriaCliente.OTRO);
        Cliente estudiante2 = crearCliente("estudiante2@mail.com", TipoCategoriaCliente.ESTUDIANTE);

        clienteRepository.saveAll(List.of(estudiante, trabajador, estudiante2));

        List<Object[]> resultados = clienteRepository.contarClientesPorCategoria();

        Map<TipoCategoriaCliente, Long> conteo = resultados.stream()
                .collect(Collectors.toMap(
                        obj -> (TipoCategoriaCliente) obj[0],
                        obj -> (Long) obj[1]
                ));

        assertThat(conteo.get(TipoCategoriaCliente.ESTUDIANTE)).isEqualTo(2L);
        assertThat(conteo.get(TipoCategoriaCliente.OTRO)).isEqualTo(1L);
        assertThat(conteo.containsKey(TipoCategoriaCliente.JUBILADO)).isFalse();
        assertThat(conteo).hasSize(2);
    }

    @Test
    void testContarClientesPorCategoriaSinDatos() {
        List<Object[]> resultados = clienteRepository.contarClientesPorCategoria();

        assertThat(resultados).isEmpty();
    }
}