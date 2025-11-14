package proyecto2025.charruabus.Repository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.annotation.DirtiesContext;
import proyecto2025.charruabus.Model.Cliente;
import proyecto2025.charruabus.Model.NotificacionUsuario;
import proyecto2025.charruabus.Type.TipoCategoriaCliente;
import proyecto2025.charruabus.Type.TipoDocumento;
import proyecto2025.charruabus.Type.TipoNotificacion;
import proyecto2025.charruabus.Type.TipoRol;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_CLASS)
class NotificacionUsuarioRepositoryTest {

    @Autowired
    private NotificacionUsuarioRepository notificacionUsuarioRepository;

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

    private NotificacionUsuario crearNotificacion(Cliente cliente, boolean leido, TipoNotificacion tipo, Long compraId) {
        return notificacionUsuarioRepository.save(NotificacionUsuario.builder()
                .cliente(cliente)
                .titulo("Test")
                .mensaje("Mensaje")
                .leido(leido)
                .tipo(tipo)
                .compraId(compraId)
                .build());
    }

    @Test
    void testFindByClienteId() {
        Cliente cliente = crearCliente("Juan", "Perez", "juan@mail.com", "123", true, TipoRol.CLIENTE);
        crearNotificacion(cliente, true, TipoNotificacion.CIERRE_VENTA, 100L);
        crearNotificacion(cliente, false, TipoNotificacion.CANCELACION, 101L);

        var result = notificacionUsuarioRepository.findByClienteId(cliente.getId(), PageRequest.of(0, 10));
        assertThat(result).hasSize(2);
    }

    @Test
    void testFindByClienteIdAndLeidoFalse() {
        Cliente cliente = crearCliente("Ana", "Lopez", "ana@mail.com", "456", true, TipoRol.CLIENTE);
        crearNotificacion(cliente, false, TipoNotificacion.DEVOLUCION, null);
        crearNotificacion(cliente, true, TipoNotificacion.CIERRE_VENTA, null);

        var result = notificacionUsuarioRepository.findByClienteIdAndLeidoFalse(cliente.getId());
        assertThat(result).hasSize(1);
        assertThat(result.get(0).isLeido()).isFalse();
    }

    @Test
    void testCountByClienteIdAndLeidoFalse() {
        Cliente cliente = crearCliente("Luis", "Martinez", "luis@mail.com", "789", true, TipoRol.CLIENTE);
        crearNotificacion(cliente, false, TipoNotificacion.CANCELACION, null);
        crearNotificacion(cliente, false, TipoNotificacion.DEVOLUCION, null);
        crearNotificacion(cliente, true, TipoNotificacion.CIERRE_VENTA, null);

        long count = notificacionUsuarioRepository.countByClienteIdAndLeidoFalse(cliente.getId());
        assertThat(count).isEqualTo(2L);
    }

    @Test
    void testPersistInitialTimestampAndFecha() {
        Cliente cliente = crearCliente("Laura", "Gomez", "laura@mail.com", "321", true, TipoRol.CLIENTE);
        NotificacionUsuario notificacion = crearNotificacion(cliente, false, TipoNotificacion.CIERRE_VENTA, 200L);

        assertThat(notificacion.getTimestamp()).isNotNull();
        assertThat(notificacion.getFecha()).isNotNull();
        assertThat(notificacion.getTipo()).isEqualTo(TipoNotificacion.CIERRE_VENTA);
        assertThat(notificacion.getCompraId()).isEqualTo(200L);
    }

    @Test
    void testFindEmptyIfClienteSinNotificaciones() {
        Cliente cliente = crearCliente("Carlos", "Ruiz", "carlos@mail.com", "654", true, TipoRol.CLIENTE);

        var result = notificacionUsuarioRepository.findByClienteId(cliente.getId(), PageRequest.of(0, 10));
        assertThat(result).isEmpty();

        var noLeidas = notificacionUsuarioRepository.findByClienteIdAndLeidoFalse(cliente.getId());
        assertThat(noLeidas).isEmpty();

        long count = notificacionUsuarioRepository.countByClienteIdAndLeidoFalse(cliente.getId());
        assertThat(count).isZero();
    }
}
