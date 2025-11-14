package proyecto2025.charruabus.Repository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.annotation.DirtiesContext;
import proyecto2025.charruabus.Model.Cliente;
import proyecto2025.charruabus.Model.Token;
import proyecto2025.charruabus.Type.TipoCategoriaCliente;
import proyecto2025.charruabus.Type.TipoDocumento;
import proyecto2025.charruabus.Type.TipoRol;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_CLASS)
class TokenRepositoryTest {

    @Autowired
    private TokenRepository tokenRepository;

    @Autowired
    private ClienteRepository clienteRepository;

    private Cliente crearCliente(String nombre, String apellido, String email, String documento, boolean activo, TipoRol rol) {
        return clienteRepository.save(
                Cliente.builder()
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
                        .build()
        );
    }

    private Token crearToken(Cliente cliente, boolean revocado, LocalDateTime emision) {
        return tokenRepository.save(Token.builder()
                .usuario(cliente)
                .token(UUID.randomUUID().toString())
                .revocado(revocado)
                .fechaEmision(emision)
                .build());
    }

    @Test
    void testFindAllValidTokenByUser() {
        Cliente cliente = crearCliente("Ana", "Gomez", "ana@test.com", "123", true, TipoRol.CLIENTE);
        Token valido = crearToken(cliente, false, LocalDateTime.now());
        Token invalido = crearToken(cliente, true, LocalDateTime.now());

        List<Token> result = tokenRepository.findAllValidTokenByUser(cliente.getId());

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getId()).isEqualTo(valido.getId());
    }

    @Test
    void testFindByTokenExiste() {
        Cliente cliente = crearCliente("Juan", "Perez", "juan@test.com", "321", true, TipoRol.CLIENTE);
        Token token = crearToken(cliente, false, LocalDateTime.now());

        Optional<Token> result = tokenRepository.findByToken(token.getToken());

        assertThat(result).isPresent();
        assertThat(result.get().getId()).isEqualTo(token.getId());
    }

    @Test
    void testFindByTokenNoExiste() {
        Optional<Token> result = tokenRepository.findByToken("inexistente");
        assertThat(result).isEmpty();
    }

    @Test
    void testContarLogueosPorUsuario() {
        Cliente c1 = crearCliente("Carlos", "Uno", "c1@mail.com", "111", true, TipoRol.CLIENTE);
        Cliente c2 = crearCliente("Carlos", "Dos", "c2@mail.com", "222", true, TipoRol.CLIENTE);

        crearToken(c1, false, LocalDateTime.now().minusHours(3));
        crearToken(c1, false, LocalDateTime.now().minusHours(2));
        crearToken(c2, false, LocalDateTime.now().minusHours(1));
        crearToken(c1, true, LocalDateTime.now().minusHours(1));

        List<Object[]> result = tokenRepository.contarLogueosPorUsuario(
                LocalDateTime.now().minusDays(1),
                LocalDateTime.now().plusDays(1)
        );

        assertThat(result).hasSize(2);
        assertThat(result.get(0)[0]).isEqualTo("c1@mail.com");
        assertThat(result.get(0)[1]).isEqualTo(3L);
        assertThat(result.get(1)[0]).isEqualTo("c2@mail.com");
        assertThat(result.get(1)[1]).isEqualTo(1L);
    }

    @Test
    void testContarLogueosPorUsuarioSinResultados() {
        List<Object[]> result = tokenRepository.contarLogueosPorUsuario(
                LocalDateTime.now().minusYears(2),
                LocalDateTime.now().minusYears(1)
        );

        assertThat(result).isEmpty();
    }

    @Test
    void testContarLogueosPorUsuarioUsuariosConMismoCantidad() {
        Cliente a = crearCliente("A", "A", "a@a.com", "1", true, TipoRol.CLIENTE);
        Cliente b = crearCliente("B", "B", "b@b.com", "2", true, TipoRol.CLIENTE);

        crearToken(a, false, LocalDateTime.now());
        crearToken(b, false, LocalDateTime.now());

        List<Object[]> result = tokenRepository.contarLogueosPorUsuario(
                LocalDateTime.now().minusDays(1),
                LocalDateTime.now().plusDays(1)
        );

        assertThat(result).hasSize(2);
        assertThat(result).extracting(r -> r[1]).containsOnly(1L);
    }
}
