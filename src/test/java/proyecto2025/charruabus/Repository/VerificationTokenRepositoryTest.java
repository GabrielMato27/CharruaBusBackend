package proyecto2025.charruabus.Repository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.annotation.DirtiesContext;
import proyecto2025.charruabus.Model.Cliente;
import proyecto2025.charruabus.Model.VerificationToken;
import proyecto2025.charruabus.Type.TipoCategoriaCliente;
import proyecto2025.charruabus.Type.TipoDocumento;
import proyecto2025.charruabus.Type.TipoRol;
import proyecto2025.charruabus.Type.TipoTokenVerificacion;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_CLASS)
class VerificationTokenRepositoryTest {

    @Autowired
    private VerificationTokenRepository verificationTokenRepository;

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

    private VerificationToken crearToken(Cliente cliente, String token, TipoTokenVerificacion tipo, boolean usado) {
        return verificationTokenRepository.save(
                VerificationToken.builder()
                        .usuario(cliente)
                        .token(token)
                        .tipo(tipo)
                        .usado(usado)
                        .fechaExpiracion(LocalDateTime.now().plusDays(1))
                        .build()
        );
    }

    @Test
    void testFindByUsuarioIdAndTokenAndTipo() {
        Cliente cliente = crearCliente("Ana", "López", "ana@mail.com", "1111", true, TipoRol.CLIENTE);
        VerificationToken token = crearToken(cliente, "abc123", TipoTokenVerificacion.PASSWORD_RESET, false);

        Optional<VerificationToken> result = verificationTokenRepository
                .findByUsuarioIdAndTokenAndTipo(cliente.getId(), "abc123", TipoTokenVerificacion.PASSWORD_RESET);

        assertThat(result).isPresent().contains(token);
    }

    @Test
    void testFindAllByUsuarioIdAndTipoAndUsadoFalse() {
        Cliente cliente = crearCliente("Carlos", "Martínez", "carlos@mail.com", "2222", true, TipoRol.CLIENTE);
        crearToken(cliente, "token1", TipoTokenVerificacion.EMAIL_VERIFICATION, false);
        crearToken(cliente, "token2", TipoTokenVerificacion.EMAIL_VERIFICATION, true);
        crearToken(cliente, "token3", TipoTokenVerificacion.PASSWORD_RESET, false);

        List<VerificationToken> result = verificationTokenRepository
                .findAllByUsuarioIdAndTipoAndUsadoFalse(cliente.getId(), TipoTokenVerificacion.EMAIL_VERIFICATION);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getToken()).isEqualTo("token1");
    }
}
