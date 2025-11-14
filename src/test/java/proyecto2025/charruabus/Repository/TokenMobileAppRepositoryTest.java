package proyecto2025.charruabus.Repository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.annotation.DirtiesContext;
import proyecto2025.charruabus.Model.Cliente;
import proyecto2025.charruabus.Model.TokenMobileApp;
import proyecto2025.charruabus.Type.TipoCategoriaCliente;
import proyecto2025.charruabus.Type.TipoDocumento;
import proyecto2025.charruabus.Type.TipoRol;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_CLASS)
class TokenMobileAppRepositoryTest {

    @Autowired
    private TokenMobileAppRepository tokenMobileAppRepository;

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

    private TokenMobileApp crearToken(Cliente cliente, String tokenValue) {
        return tokenMobileAppRepository.save(TokenMobileApp.builder()
                .cliente(cliente)
                .token(tokenValue)
                .build());
    }

    @Test
    void testFindByDeviceTokenExiste() {
        Cliente cliente = crearCliente("Ana", "García", "ana@mail.com", "11111111", true, TipoRol.CLIENTE);
        TokenMobileApp token = crearToken(cliente, "abc123");

        Optional<TokenMobileApp> result = tokenMobileAppRepository.findByDeviceToken("abc123");

        assertThat(result).isPresent();
        assertThat(result.get().getId()).isEqualTo(token.getId());
    }

    @Test
    void testFindByDeviceTokenNoExiste() {
        Optional<TokenMobileApp> result = tokenMobileAppRepository.findByDeviceToken("inexistente");
        assertThat(result).isEmpty();
    }

    @Test
    void testFindByClienteIdTieneTokens() {
        Cliente cliente = crearCliente("Luis", "Pérez", "luis@mail.com", "22222222", true, TipoRol.CLIENTE);
        crearToken(cliente, "t1");
        crearToken(cliente, "t2");

        List<TokenMobileApp> result = tokenMobileAppRepository.findByClienteId(cliente.getId());

        assertThat(result).hasSize(2);
        assertThat(result).extracting("token").containsExactlyInAnyOrder("t1", "t2");
    }

    @Test
    void testFindByClienteIdNoTieneTokens() {
        Cliente cliente = crearCliente("Sofía", "Lopez", "sofia@mail.com", "33333333", true, TipoRol.CLIENTE);

        List<TokenMobileApp> result = tokenMobileAppRepository.findByClienteId(cliente.getId());

        assertThat(result).isEmpty();
    }
}
