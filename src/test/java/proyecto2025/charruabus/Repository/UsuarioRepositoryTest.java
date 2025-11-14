package proyecto2025.charruabus.Repository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.annotation.DirtiesContext;
import proyecto2025.charruabus.Model.Cliente;
import proyecto2025.charruabus.Model.Usuario;
import proyecto2025.charruabus.Model.Vendedor;
import proyecto2025.charruabus.Type.TipoCategoriaCliente;
import proyecto2025.charruabus.Type.TipoDocumento;
import proyecto2025.charruabus.Type.TipoRol;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_CLASS)
class UsuarioRepositoryTest {

    @Autowired
    private UsuarioRepository usuarioRepository;

    private Cliente crearCliente(String nombre, String apellido, String email, String documento, boolean activo, TipoRol rol) {
        return Cliente.builder()
                .nombre(nombre)
                .apellido(apellido)
                .email(email)
                .password("secret")
                .documento(documento)
                .tipoDocumento(TipoDocumento.CEDULA)
                .rol(rol)
                .emailVerificado(true)
                .activo(activo)
                .fechaNacimiento(LocalDate.of(1990, 1, 1))
                .situacionLaboral(TipoCategoriaCliente.ESTUDIANTE)
                .build();
    }

    @Test
    void testFindByEmail() {
        Cliente cliente = crearCliente("Ana", "López", "ana@mail.com", "99911122", true, TipoRol.CLIENTE);
        usuarioRepository.save(cliente);

        var resultado = usuarioRepository.findByEmail("ana@mail.com");
        assertThat(resultado).isPresent();
        assertThat(resultado.get().getNombre()).isEqualTo("Ana");
    }

    @Test
    void testFindByEmailNotFound() {
        Cliente cliente = crearCliente("Ana", "López", "ana@mail.com", "99911122", true, TipoRol.CLIENTE);
        usuarioRepository.save(cliente);

        var resultado = usuarioRepository.findByEmail("noexiste@mail.com");
        assertThat(resultado).isEmpty();
    }

    @Test
    void testFindByEmailAndActivoTrue() {
        Cliente cliente = crearCliente("Lucía", "Fernández", "lucia@test.com", "12345678", true, TipoRol.CLIENTE);
        usuarioRepository.save(cliente);

        var encontrado = usuarioRepository.findByEmailAndActivoTrue("lucia@test.com");
        assertThat(encontrado).isPresent();
        assertThat(encontrado.get().getNombre()).isEqualTo("Lucía");
    }

    @Test
    void testBuscarClientesPorTexto() {
        Cliente cliente1 = crearCliente("Lucas", "Pérez", "lucas@example.com", "87654321", true, TipoRol.CLIENTE);

        Cliente cliente2 = crearCliente("Mateo", "Gómez", "mateo@example.com", "55555555", true, TipoRol.CLIENTE);

        Cliente cliente3 = crearCliente("Roberto", "Gómez", "roberto@test.com", "111111111", true, TipoRol.CLIENTE);

        Cliente cliente4 = crearCliente("Lucas", "Pérez", "lucas2@example.com", "12345678", false, TipoRol.CLIENTE);

        Usuario vendedor = Vendedor.builder()
                .nombre("Lucas")
                .apellido("Vendedor")
                .email("vendedor@example.com")
                .password("secret")
                .documento("99999999")
                .tipoDocumento(TipoDocumento.CEDULA)
                .rol(TipoRol.VENDEDOR)
                .emailVerificado(true)
                .activo(true)
                .build();

        usuarioRepository.saveAll(List.of(cliente1, cliente2, cliente3, cliente4, vendedor));

        Pageable pageable = PageRequest.of(0, 5);
        var page = usuarioRepository.buscarClientesPorTexto("example", pageable);

        assertThat(page.getTotalElements()).isEqualTo(2);
        assertThat(page.getContent().get(0).getEmail()).isEqualTo(cliente1.getEmail());
        assertThat(page.getContent().get(1).getEmail()).isEqualTo(cliente2.getEmail());
    }

    @Test
    void testBuscarClientesPorTextoConEspacios() {
        Cliente cliente1 = crearCliente("Lucas", "Pérez", "lucas@example.com", "87654321", true, TipoRol.CLIENTE);
        Cliente cliente2 = crearCliente("Mateo", "Gómez", "mateo@example.com", "55555555", true, TipoRol.CLIENTE);
        usuarioRepository.saveAll(List.of(cliente1, cliente2));

        Pageable pageable = PageRequest.of(0, 5);

        var page = usuarioRepository.buscarClientesPorTexto("  example  ", pageable);

        assertThat(page.getTotalElements()).isEqualTo(2);
        assertThat(page.getContent())
                .extracting("email")
                .containsExactlyInAnyOrder("lucas@example.com", "mateo@example.com");
    }

    @Test
    void testBuscarClientesPorTextoSinFiltro() {
        Cliente cliente1 = crearCliente("Lucas", "Pérez", "lucas@example.com", "87654321", true, TipoRol.CLIENTE);
        Cliente cliente2 = crearCliente("Mateo", "Gómez", "mateo@example.com", "55555555", true, TipoRol.CLIENTE);
        Cliente clienteInactivo = crearCliente("Inactivo", "Test", "inactivo@example.com", "11111111", false, TipoRol.CLIENTE);
        Usuario vendedor = Vendedor.builder()
                .nombre("Lucas")
                .apellido("Vendedor")
                .email("vendedor@example.com")
                .password("secret")
                .documento("99999999")
                .tipoDocumento(TipoDocumento.CEDULA)
                .rol(TipoRol.VENDEDOR)
                .emailVerificado(true)
                .activo(true)
                .build();

        usuarioRepository.saveAll(List.of(cliente1, cliente2, clienteInactivo, vendedor));

        Pageable pageable = PageRequest.of(0, 10);
        var resultadoNull = usuarioRepository.buscarClientesPorTexto(null, pageable);
        assertThat(resultadoNull.getTotalElements()).isEqualTo(0);
        assertThat(resultadoNull.getContent()).isEmpty();

        var resultadoVacio = usuarioRepository.buscarClientesPorTexto("   ", pageable);
        assertThat(resultadoVacio.getTotalElements()).isEqualTo(0);
        assertThat(resultadoVacio.getContent()).isEmpty();
    }

    @Test
    void testFiltrarUsuarios() {
        Cliente c1 = crearCliente("Juan", "Gómez", "juan@mail.com", "1111", true, TipoRol.CLIENTE);
        Cliente c2 = crearCliente("Carlos", "Sánchez", "carlos@mail.com", "2222", false, TipoRol.VENDEDOR);
        usuarioRepository.saveAll(List.of(c1, c2));

        Pageable pageable = PageRequest.of(0, 10);
        Page<?> result = usuarioRepository.filtrarUsuarios("Juan", null, null, null, List.of(TipoRol.CLIENTE), true, pageable);

        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent().get(0)).isInstanceOf(Cliente.class);
    }

    @Test
    void testFiltrarUsuariosSinFiltros() {
        Cliente c1 = crearCliente("Juan", "Gómez", "juan@mail.com", "1111", true, TipoRol.CLIENTE);
        Cliente c2 = crearCliente("Carlos", "Sánchez", "carlos@mail.com", "2222", true, TipoRol.VENDEDOR);
        usuarioRepository.saveAll(List.of(c1, c2));

        Pageable pageable = PageRequest.of(0, 10);
        Page<?> result = usuarioRepository.filtrarUsuarios(null, null, null, null, null, null, pageable);

        assertThat(result.getTotalElements()).isEqualTo(2);
    }

    @Test
    void testContarUsuariosPorRol() {
        usuarioRepository.saveAll(List.of(
                crearCliente("A", "B", "a@mail.com", "100", true, TipoRol.CLIENTE),
                crearCliente("C", "D", "b@mail.com", "101", true, TipoRol.ADMIN),
                crearCliente("E", "F", "c@mail.com", "102", true, TipoRol.ADMIN)
        ));

        List<Object[]> conteo = usuarioRepository.contarUsuariosPorRol();
        assertThat(conteo).hasSize(2);

        long total = conteo.stream()
                .mapToLong(obj -> (Long) obj[1])
                .sum();

        assertThat(total).isEqualTo(3);
    }
}
