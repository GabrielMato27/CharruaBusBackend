package proyecto2025.charruabus.Repository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.test.annotation.DirtiesContext;
import proyecto2025.charruabus.Dto.Estadisticas.EstadisticaPasajeDto;
import proyecto2025.charruabus.Model.*;
import proyecto2025.charruabus.Type.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_EACH_TEST_METHOD)
class PasajeRepositoryTest {
    @Autowired
    private ViajeRepository viajeRepository;

    @Autowired
    private ClienteRepository clienteRepository;

    @Autowired
    private MovimientoOmnibusRepository movimientoOmnibusRepository;

    @Autowired
    private OmnibusRepository omnibusRepository;

    @Autowired
    private LocalidadRepository localidadRepository;

    @Autowired
    private ViajeAsientoRepository viajeAsientoRepository;

    @Autowired
    private ParadaRepository paradaRepository;

    @Autowired
    private CompraRepository compraRepository;

    @Autowired
    private PasajeRepository pasajeRepository;

    @Autowired
    private AsientoRepository asientoRepository;

    private LocalDateTime now() {
        return LocalDateTime.now().withNano(0);
    }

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

    private Localidad crearLocalidad(String nombre, TipoDepartamento departamento) {
        return localidadRepository.save(
                Localidad.builder().nombre(nombre).departamento(departamento).build()
        );
    }

    private Viaje crearViajeConParadas(List<Localidad> localidades, int asientosVendibles, int ocupados) {
        Omnibus omnibus = omnibusRepository.save(
                Omnibus.builder()
                        .matricula("ABC-" + UUID.randomUUID())
                        .cantidadAsientos(50)
                        .activo(true)
                        .build());

        for (int i = 1; i <= 50; i++) {
            asientoRepository.save(Asiento.builder().numero(i).omnibus(omnibus).build());
        }

        MovimientoOmnibus movimiento = movimientoOmnibusRepository.save(
                MovimientoOmnibus.builder()
                        .omnibus(omnibus)
                        .tipo(TipoMovimientoOmnibus.VIAJE)
                        .fechaInicio(now())
                        .fechaFin(now().plusDays(1))
                        .origen(localidades.get(0))
                        .destino(localidades.get(localidades.size() - 1))
                        .build());

        Viaje viaje = viajeRepository.save(
                Viaje.builder()
                        .movimiento(movimiento)
                        .fechaHoraSalida(now().plusHours(1))
                        .fechaHoraLlegada(now().plusHours(3))
                        .precio(BigDecimal.valueOf(1200))
                        .cantidadPasajesVendibles(asientosVendibles)
                        .ventaDisponible(true)
                        .build());

        List<Parada> paradas = new ArrayList<>();
        for (int i = 0; i < localidades.size(); i++) {
            paradas.add(Parada.builder()
                    .viaje(viaje)
                    .localidad(localidades.get(i))
                    .orden(i + 1)
                    .horaProgramada(now().plusHours(i + 1))
                    .build());
        }
        paradaRepository.saveAll(paradas);
        viaje.setParadas(paradas);
        viaje = viajeRepository.save(viaje);

        List<Asiento> todos = asientoRepository.findAll();
        for (int i = 0; i < asientosVendibles; i++) {
            viajeAsientoRepository.save(ViajeAsiento.builder()
                    .viaje(viaje)
                    .asiento(todos.get(i))
                    .estado(i < ocupados ? TipoEstadoAsiento.RESERVADO : TipoEstadoAsiento.DISPONIBLE)
                    .build());
        }

        return viaje;
    }

    private Pasaje crearPasaje(Cliente cliente, Viaje viaje, Localidad origen, Localidad destino, TipoEstadoPasaje estado) {
        Asiento asiento = asientoRepository.findAll().stream()
                .filter(a -> a.getOmnibus().getId().equals(viaje.getMovimiento().getOmnibus().getId()))
                .findFirst()
                .orElseThrow();

        ViajeAsiento viajeAsiento = viajeAsientoRepository.save(ViajeAsiento.builder()
                .viaje(viaje)
                .asiento(asiento)
                .estado(TipoEstadoAsiento.CONFIRMADO)
                .build());

        Compra compra = compraRepository.save(Compra.builder()
                .cliente(cliente)
                .fechaCompra(LocalDateTime.now())
                .estado(TipoEstadoCompra.COMPLETADA)
                .precioOriginal(BigDecimal.valueOf(1000))
                .precioActual(BigDecimal.valueOf(1000))
                .build());

        List<Parada> paradas = viaje.getParadas();

        Parada paradaOrigen = paradas.get(0);
        Parada paradaDestino = paradas.get(paradas.size() - 1);

        return pasajeRepository.save(Pasaje.builder()
                .compra(compra)
                .viajeAsiento(viajeAsiento)
                .estadoPasaje(estado)
                .paradaOrigen(paradaOrigen)
                .paradaDestino(paradaDestino)
                .precio(BigDecimal.valueOf(1000))
                .descuento(BigDecimal.valueOf(0))
                .subtotal(BigDecimal.valueOf(1000))
                .build());
    }

    @Test
    void testBuscarPorClienteConFiltros() {
        Localidad origen = crearLocalidad("Origen", TipoDepartamento.ARTIGAS);
        Localidad destino = crearLocalidad("Destino", TipoDepartamento.CANELONES);
        Cliente cliente = crearCliente("Juan", "Pérez", "juan@example.com", "12345678", true, TipoRol.CLIENTE);

        Viaje viaje = crearViajeConParadas(List.of(origen, destino), 5, 0);
        crearPasaje(cliente, viaje, origen, destino, TipoEstadoPasaje.CONFIRMADO);
        crearPasaje(cliente, viaje, origen, destino, TipoEstadoPasaje.DEVUELTO);

        Page<Pasaje> confirmados = pasajeRepository.buscarPorClienteConFiltros(
                cliente.getId(),
                List.of(TipoEstadoPasaje.CONFIRMADO),
                now().minusDays(1).toLocalDate(),
                now().plusDays(1).toLocalDate(),
                origen.getId(),
                destino.getId(),
                Pageable.ofSize(10)
        );

        assertThat(confirmados).hasSize(1);
        assertThat(confirmados.getContent().get(0).getEstadoPasaje()).isEqualTo(TipoEstadoPasaje.CONFIRMADO);

        Page<Pasaje> todos = pasajeRepository.buscarPorClienteConFiltros(
                cliente.getId(),
                null,
                null,
                null,
                null,
                null,
                Pageable.ofSize(10)
        );

        assertThat(todos).hasSize(2);
    }

    @Test
    void testBuscarPorClienteConFechas() {
        Localidad origen = crearLocalidad("X", TipoDepartamento.LAVALLEJA);
        Localidad destino = crearLocalidad("Y", TipoDepartamento.MALDONADO);
        Cliente cliente = crearCliente("Ana", "Gómez", "ana@example.com", "99999999", true, TipoRol.CLIENTE);

        Viaje viajeDentro = crearViajeConParadas(List.of(origen, destino), 5, 0);
        crearPasaje(cliente, viajeDentro, origen, destino, TipoEstadoPasaje.CONFIRMADO);

        Viaje viajeFuera = crearViajeConParadas(List.of(origen, destino), 5, 0);
        viajeFuera.setFechaHoraSalida(now().plusDays(10));
        viajeFuera.setFechaHoraLlegada(now().plusDays(10).plusHours(2));
        viajeRepository.save(viajeFuera);
        crearPasaje(cliente, viajeFuera, origen, destino, TipoEstadoPasaje.CONFIRMADO);

        Page<Pasaje> filtrados = pasajeRepository.buscarPorClienteConFiltros(
                cliente.getId(),
                List.of(TipoEstadoPasaje.CONFIRMADO),
                now().minusDays(1).toLocalDate(),
                now().plusDays(1).toLocalDate(),
                null,
                null,
                Pageable.ofSize(10)
        );

        assertThat(filtrados).hasSize(1);
        assertThat(filtrados.getContent().get(0).getViajeAsiento().getViaje().getId()).isEqualTo(viajeDentro.getId());
    }

    @Test
    void testBuscarPorClienteConFiltrosSoloOrigen() {
        Localidad origen = crearLocalidad("Origen", TipoDepartamento.ARTIGAS);
        Localidad destino = crearLocalidad("Destino", TipoDepartamento.CANELONES);
        Cliente cliente = crearCliente("Juan", "Pérez", "juan@example.com", "12345678", true, TipoRol.CLIENTE);

        Viaje viaje = crearViajeConParadas(List.of(origen, destino), 5, 0);
        crearPasaje(cliente, viaje, origen, destino, TipoEstadoPasaje.CONFIRMADO);

        Page<Pasaje> result = pasajeRepository.buscarPorClienteConFiltros(
                cliente.getId(),
                null,
                null,
                null,
                origen.getId(),  
                null,
                Pageable.ofSize(10)
        );

        assertThat(result).hasSize(1);
    }

    @Test
    void testBuscarPorClienteConFiltrosSoloDestino() {
        Localidad origen = crearLocalidad("Origen", TipoDepartamento.ARTIGAS);
        Localidad destino = crearLocalidad("Destino", TipoDepartamento.CANELONES);
        Cliente cliente = crearCliente("Juan", "Pérez", "juan@example.com", "12345678", true, TipoRol.CLIENTE);

        Viaje viaje = crearViajeConParadas(List.of(origen, destino), 5, 0);
        crearPasaje(cliente, viaje, origen, destino, TipoEstadoPasaje.CONFIRMADO);

        Page<Pasaje> result = pasajeRepository.buscarPorClienteConFiltros(
                cliente.getId(),
                null,
                null,
                null,
                null,
                destino.getId(),
                Pageable.ofSize(10)
        );

        assertThat(result).hasSize(1);
    }

    @Test
    void testBuscarPorClienteConFiltrosClienteSinPasajes() {
        Cliente otroCliente = crearCliente("Otro", "Cliente", "otro@example.com", "99999999", true, TipoRol.CLIENTE);

        Page<Pasaje> result = pasajeRepository.buscarPorClienteConFiltros(
                otroCliente.getId(), null, null, null, null, null, Pageable.ofSize(10)
        );

        assertThat(result).isEmpty();
    }

    @Test
    void testBuscarPorClienteConFiltrosIgnorarPasajesDeOtroCliente() {
        Localidad origen = crearLocalidad("Orig", TipoDepartamento.ARTIGAS);
        Localidad destino = crearLocalidad("Dest", TipoDepartamento.CANELONES);

        Cliente cliente1 = crearCliente("A", "A", "a@example.com", "1", true, TipoRol.CLIENTE);
        Cliente cliente2 = crearCliente("B", "B", "b@example.com", "2", true, TipoRol.CLIENTE);

        Viaje viaje = crearViajeConParadas(List.of(origen, destino), 5, 0);
        crearPasaje(cliente1, viaje, origen, destino, TipoEstadoPasaje.CONFIRMADO);
        crearPasaje(cliente2, viaje, origen, destino, TipoEstadoPasaje.CONFIRMADO);

        Page<Pasaje> result = pasajeRepository.buscarPorClienteConFiltros(
                cliente1.getId(), null, null, null, null, null, Pageable.ofSize(10)
        );

        assertThat(result).hasSize(1);
        assertThat(result.getContent().get(0).getCompra().getCliente().getId()).isEqualTo(cliente1.getId());
    }

    @Test
    void testFindByViajeIdConFiltrosMultiplesEstados() {
        Localidad locA = crearLocalidad("A", TipoDepartamento.ARTIGAS);
        Localidad locB = crearLocalidad("B", TipoDepartamento.CANELONES);
        Cliente cliente = crearCliente("Julia", "Martinez", "julia@example.com", "999", true, TipoRol.CLIENTE);

        Viaje viaje = crearViajeConParadas(List.of(locA, locB), 10, 0);

        Pasaje p1 = crearPasaje(cliente, viaje, locA, locB, TipoEstadoPasaje.CONFIRMADO);
        Pasaje p2 = crearPasaje(cliente, viaje, locA, locB, TipoEstadoPasaje.DEVUELTO);
        crearPasaje(cliente, viaje, locA, locB, TipoEstadoPasaje.CANCELADO);

        Page<Pasaje> result = pasajeRepository.findByViajeIdConFiltros(
                viaje.getId(),
                null,
                List.of(TipoEstadoPasaje.CONFIRMADO, TipoEstadoPasaje.DEVUELTO),
                null,
                null,
                null,
                null,
                Pageable.ofSize(10)
        );

        assertThat(result).hasSize(2);
        assertThat(result.getContent())
                .extracting(Pasaje::getEstadoPasaje)
                .containsExactlyInAnyOrder(TipoEstadoPasaje.CONFIRMADO, TipoEstadoPasaje.DEVUELTO);
    }

    @Test
    void testFindByViajeIdConFiltrosDistintosViajes() {
        Localidad locA = crearLocalidad("Orig", TipoDepartamento.ARTIGAS);
        Localidad locB = crearLocalidad("Dest", TipoDepartamento.CANELONES);
        Cliente cliente = crearCliente("Diego", "Sosa", "diego@example.com", "777", true, TipoRol.CLIENTE);

        Viaje viaje1 = crearViajeConParadas(List.of(locA, locB), 10, 0);
        Viaje viaje2 = crearViajeConParadas(List.of(locA, locB), 10, 0);

        Pasaje pasajeV1 = crearPasaje(cliente, viaje1, locA, locB, TipoEstadoPasaje.CONFIRMADO);
        crearPasaje(cliente, viaje2, locA, locB, TipoEstadoPasaje.CONFIRMADO);

        Page<Pasaje> result = pasajeRepository.findByViajeIdConFiltros(
                viaje1.getId(),
                null,
                null,
                null,
                null,
                null,
                null,
                Pageable.ofSize(10)
        );

        assertThat(result).hasSize(1);
        assertThat(result.getContent().get(0).getId()).isEqualTo(pasajeV1.getId());
    }

    @Test
    void testFindByViajeIdConFiltrosConFechas() {
        Localidad locA = crearLocalidad("A", TipoDepartamento.ARTIGAS);
        Localidad locB = crearLocalidad("B", TipoDepartamento.CANELONES);
        Cliente cliente = crearCliente("Juan", "Pérez", "juan@example.com", "111", true, TipoRol.CLIENTE);

        Viaje viaje = crearViajeConParadas(List.of(locA, locB), 10, 0);
        Pasaje pasaje1 = crearPasaje(cliente, viaje, locA, locB, TipoEstadoPasaje.CONFIRMADO);

        Page<Pasaje> result = pasajeRepository.findByViajeIdConFiltros(
                viaje.getId(),
                null,
                null,
                now().minusDays(1).toLocalDate(),
                now().plusDays(1).toLocalDate(),
                null,
                null,
                Pageable.ofSize(10)
        );

        assertThat(result).hasSize(1);
        assertThat(result.getContent().get(0).getId()).isEqualTo(pasaje1.getId());
        Page<Pasaje> resultFueraRango = pasajeRepository.findByViajeIdConFiltros(
                viaje.getId(),
                null,
                null,
                now().plusDays(10).toLocalDate(),
                now().plusDays(20).toLocalDate(),
                null,
                null,
                Pageable.ofSize(10)
        );

        assertThat(resultFueraRango).isEmpty();
    }

    @Test
    void testFindByViajeIdConFiltrosConEstadoYOrigenDestino() {
        Localidad locA = crearLocalidad("A", TipoDepartamento.ARTIGAS);
        Localidad locB = crearLocalidad("B", TipoDepartamento.CANELONES);
        Cliente cliente = crearCliente("Maria", "Lopez", "maria@example.com", "222", true, TipoRol.CLIENTE);

        Viaje viaje = crearViajeConParadas(List.of(locA, locB), 10, 0);
        Pasaje pasajeConfirmado = crearPasaje(cliente, viaje, locA, locB, TipoEstadoPasaje.CONFIRMADO);
        crearPasaje(cliente, viaje, locA, locB, TipoEstadoPasaje.DEVUELTO);

        Page<Pasaje> result = pasajeRepository.findByViajeIdConFiltros(
                viaje.getId(),
                null,
                List.of(TipoEstadoPasaje.CONFIRMADO),
                null,
                null,
                pasajeConfirmado.getParadaOrigen().getId(),
                pasajeConfirmado.getParadaDestino().getId(),
                Pageable.ofSize(10)
        );

        assertThat(result).hasSize(1);
        assertThat(result.getContent().get(0).getEstadoPasaje()).isEqualTo(TipoEstadoPasaje.CONFIRMADO);
    }

    @Test
    void testFindByViajeIdDevuelvePasajesCorrectos() {
        Localidad origen = crearLocalidad("Orig", TipoDepartamento.ARTIGAS);
        Localidad destino = crearLocalidad("Dest", TipoDepartamento.CANELONES);
        Cliente cliente = crearCliente("Ana", "Torres", "ana@example.com", "888", true, TipoRol.CLIENTE);

        Viaje viaje1 = crearViajeConParadas(List.of(origen, destino), 10, 0);
        Viaje viaje2 = crearViajeConParadas(List.of(origen, destino), 10, 0);

        Pasaje p1 = crearPasaje(cliente, viaje1, origen, destino, TipoEstadoPasaje.CONFIRMADO);
        crearPasaje(cliente, viaje2, origen, destino, TipoEstadoPasaje.CONFIRMADO);

        List<Pasaje> pasajes = pasajeRepository.findByViajeId(viaje1.getId());

        assertThat(pasajes).hasSize(1);
        assertThat(pasajes.get(0).getId()).isEqualTo(p1.getId());
    }

    @Test
    void testFindPasajesFuturosByCliente() {
        Localidad origen = crearLocalidad("Orig", TipoDepartamento.ARTIGAS);
        Localidad destino = crearLocalidad("Dest", TipoDepartamento.CANELONES);
        Cliente cliente = crearCliente("Carlos", "López", "carlos@example.com", "999", true, TipoRol.CLIENTE);

        Viaje futuro = crearViajeConParadas(List.of(origen, destino), 5, 0);
        Viaje pasado = crearViajeConParadas(List.of(origen, destino), 5, 0);
        pasado.setFechaHoraSalida(now().minusDays(2));
        pasado.setFechaHoraLlegada(now().minusDays(2).plusHours(2));
        viajeRepository.save(pasado);

        Pasaje p1 = crearPasaje(cliente, futuro, origen, destino, TipoEstadoPasaje.CONFIRMADO);
        crearPasaje(cliente, pasado, origen, destino, TipoEstadoPasaje.CONFIRMADO);

        List<Pasaje> futuros = pasajeRepository.findPasajesFuturosByCliente(cliente.getId(), now());

        assertThat(futuros).hasSize(1);
        assertThat(futuros.get(0).getId()).isEqualTo(p1.getId());
    }

    @Test
    void testFindPasajesFuturosByClienteSinPasajes() {
        Cliente sinPasajes = crearCliente("Lucía", "Ramos", "lucia@example.com", "1212", true, TipoRol.CLIENTE);

        List<Pasaje> result = pasajeRepository.findPasajesFuturosByCliente(sinPasajes.getId(), now());

        assertThat(result).isEmpty();
    }

    @Test
    void testFindPasajesFuturosByClienteDevueltoOCanceladoNoIncluidos() {
        Localidad origen = crearLocalidad("Orig", TipoDepartamento.ARTIGAS);
        Localidad destino = crearLocalidad("Dest", TipoDepartamento.CANELONES);
        Cliente cliente = crearCliente("Marco", "Sosa", "marco@example.com", "5656", true, TipoRol.CLIENTE);

        Viaje viajeFuturo = crearViajeConParadas(List.of(origen, destino), 5, 0);

        crearPasaje(cliente, viajeFuturo, origen, destino, TipoEstadoPasaje.DEVUELTO);
        crearPasaje(cliente, viajeFuturo, origen, destino, TipoEstadoPasaje.CANCELADO);

        List<Pasaje> result = pasajeRepository.findPasajesFuturosByCliente(cliente.getId(), now());

        assertThat(result).isEmpty();
    }

    @Test
    void testFindPasajesFuturosByClienteFechaExactaAhoraNoIncluido() {
        Localidad origen = crearLocalidad("Orig", TipoDepartamento.ARTIGAS);
        Localidad destino = crearLocalidad("Dest", TipoDepartamento.CANELONES);
        Cliente cliente = crearCliente("Ana", "Lopez", "ana@example.com", "8888", true, TipoRol.CLIENTE);

        Viaje viaje = crearViajeConParadas(List.of(origen, destino), 5, 0);
        viaje.setFechaHoraSalida(now());
        viaje.setFechaHoraLlegada(now().plusHours(2));
        viajeRepository.save(viaje);

        crearPasaje(cliente, viaje, origen, destino, TipoEstadoPasaje.CONFIRMADO);

        List<Pasaje> result = pasajeRepository.findPasajesFuturosByCliente(cliente.getId(), now());

        assertThat(result).isEmpty();
    }

    @Test
    void testFindPasajesFuturosByClienteMultiplesPasajes() {
        Localidad origen = crearLocalidad("Orig", TipoDepartamento.ARTIGAS);
        Localidad destino = crearLocalidad("Dest", TipoDepartamento.CANELONES);
        Cliente cliente = crearCliente("Carlos", "Diaz", "carlos@example.com", "9999", true, TipoRol.CLIENTE);

        Viaje viaje1 = crearViajeConParadas(List.of(origen, destino), 5, 0);
        viaje1.setFechaHoraSalida(now().plusHours(2));
        viajeRepository.save(viaje1);

        Viaje viaje2 = crearViajeConParadas(List.of(origen, destino), 5, 0);
        viaje2.setFechaHoraSalida(now().plusDays(1));
        viajeRepository.save(viaje2);

        crearPasaje(cliente, viaje1, origen, destino, TipoEstadoPasaje.CONFIRMADO);
        crearPasaje(cliente, viaje2, origen, destino, TipoEstadoPasaje.CONFIRMADO);

        List<Pasaje> result = pasajeRepository.findPasajesFuturosByCliente(cliente.getId(), now());

        assertThat(result).hasSize(2);
    }

    @Test
    void testContarTotalPasajesVendidosConYSinFiltros() {
        LocalDateTime desde = now().minusDays(1);
        LocalDateTime hasta = now().plusDays(1);

        Localidad artigas = crearLocalidad("Artigas", TipoDepartamento.ARTIGAS);
        Localidad canelones = crearLocalidad("Canelones", TipoDepartamento.CANELONES);
        Cliente cliente = crearCliente("Lucas", "Gomez", "lucas@example.com", "1010", true, TipoRol.CLIENTE);

        Viaje v1 = crearViajeConParadas(List.of(artigas, canelones), 10, 0);
        crearPasaje(cliente, v1, artigas, canelones, TipoEstadoPasaje.CONFIRMADO);

        Viaje v2 = crearViajeConParadas(List.of(artigas, canelones), 10, 0);
        crearPasaje(cliente, v2, artigas, canelones, TipoEstadoPasaje.DEVUELTO);

        Viaje v3 = crearViajeConParadas(List.of(artigas, canelones), 10, 0);
        v3.setFechaHoraSalida(now().plusDays(5));
        viajeRepository.save(v3);
        crearPasaje(cliente, v3, artigas, canelones, TipoEstadoPasaje.CONFIRMADO);

        long totalSinFiltros = pasajeRepository.contarTotalPasajesVendidos(desde, hasta, null, null);
        assertThat(totalSinFiltros).isEqualTo(1);

        long totalPorOrigen = pasajeRepository.contarTotalPasajesVendidos(desde, hasta, TipoDepartamento.ARTIGAS, null);
        assertThat(totalPorOrigen).isEqualTo(1);

        long totalPorDestino = pasajeRepository.contarTotalPasajesVendidos(desde, hasta, null, TipoDepartamento.CANELONES);
        assertThat(totalPorDestino).isEqualTo(1);

        long totalNada = pasajeRepository.contarTotalPasajesVendidos(desde, hasta, TipoDepartamento.MONTEVIDEO, TipoDepartamento.FLORES);
        assertThat(totalNada).isZero();
    }

    @Test
    void testContarTotalPasajesDevueltosConYSinFiltros() {
        LocalDateTime desde = now().minusDays(1);
        LocalDateTime hasta = now().plusDays(1);

        Localidad artigas = crearLocalidad("Artigas", TipoDepartamento.ARTIGAS);
        Localidad canelones = crearLocalidad("Canelones", TipoDepartamento.CANELONES);
        Cliente cliente = crearCliente("Maria", "Lopez", "maria@example.com", "2020", true, TipoRol.CLIENTE);

        Viaje v1 = crearViajeConParadas(List.of(artigas, canelones), 10, 0);
        crearPasaje(cliente, v1, artigas, canelones, TipoEstadoPasaje.DEVUELTO);

        Viaje v2 = crearViajeConParadas(List.of(artigas, canelones), 10, 0);
        crearPasaje(cliente, v2, artigas, canelones, TipoEstadoPasaje.CONFIRMADO);

        Viaje v3 = crearViajeConParadas(List.of(artigas, canelones), 10, 0);
        v3.setFechaHoraSalida(now().plusDays(5));
        viajeRepository.save(v3);
        crearPasaje(cliente, v3, artigas, canelones, TipoEstadoPasaje.DEVUELTO);

        long totalSinFiltros = pasajeRepository.contarTotalPasajesDevueltos(desde, hasta, null, null);
        assertThat(totalSinFiltros).isEqualTo(1);

        long totalPorOrigen = pasajeRepository.contarTotalPasajesDevueltos(desde, hasta, TipoDepartamento.ARTIGAS, null);
        assertThat(totalPorOrigen).isEqualTo(1);

        long totalPorDestino = pasajeRepository.contarTotalPasajesDevueltos(desde, hasta, null, TipoDepartamento.CANELONES);
        assertThat(totalPorDestino).isEqualTo(1);

        long totalInexistente = pasajeRepository.contarTotalPasajesDevueltos(desde, hasta, TipoDepartamento.MALDONADO, TipoDepartamento.ROCHA);
        assertThat(totalInexistente).isZero();
    }

    @Test
    void testContarAgrupadoPorDestinoPageableOrdenadoPorCantidadYDestino() {
        LocalDateTime desde = now().minusDays(1);
        LocalDateTime hasta = now().plusDays(1);

        Localidad salto = crearLocalidad("Salto", TipoDepartamento.SALTO);
        Localidad artigas = crearLocalidad("Artigas", TipoDepartamento.ARTIGAS);
        Localidad canelones = crearLocalidad("Canelones", TipoDepartamento.CANELONES);
        Localidad flores = crearLocalidad("Flores", TipoDepartamento.FLORES);

        Cliente cliente = crearCliente("Lucía", "Gómez", "lucia@example.com", "3333", true, TipoRol.CLIENTE);

        Viaje v1 = crearViajeConParadas(List.of(artigas, canelones), 10, 0);
        crearPasaje(cliente, v1, artigas, canelones, TipoEstadoPasaje.CONFIRMADO);
        crearPasaje(cliente, v1, artigas, canelones, TipoEstadoPasaje.CONFIRMADO);

        Viaje v2 = crearViajeConParadas(List.of(artigas, flores), 10, 0);
        crearPasaje(cliente, v2, artigas, flores, TipoEstadoPasaje.CONFIRMADO);

        Viaje v3 = crearViajeConParadas(List.of(artigas, canelones), 10, 0);
        crearPasaje(cliente, v3, artigas, canelones, TipoEstadoPasaje.DEVUELTO);

        Viaje v4 = crearViajeConParadas(List.of(salto, canelones), 10, 0);
        crearPasaje(cliente, v4, salto, canelones, TipoEstadoPasaje.CONFIRMADO);
        crearPasaje(cliente, v4, salto, canelones, TipoEstadoPasaje.DEVUELTO);

        Page<EstadisticaPasajeDto> porCantidadDesc = pasajeRepository.contarAgrupadoPorDestinoPageable(
                desde, hasta, null, "vendidos", false, Pageable.ofSize(10)
        );

        assertThat(porCantidadDesc).hasSize(2);
        assertThat(porCantidadDesc.getContent().get(0).getDestino()).isEqualTo("CANELONES");
        assertThat(porCantidadDesc.getContent().get(0).getVendidos()).isEqualTo(3L);
        assertThat(porCantidadDesc.getContent().get(1).getDestino()).isEqualTo("FLORES");
        assertThat(porCantidadDesc.getContent().get(1).getVendidos()).isEqualTo(1L);

        Page<EstadisticaPasajeDto> porDestinoAsc = pasajeRepository.contarAgrupadoPorDestinoPageable(
                desde, hasta, null, "destino", true, Pageable.ofSize(10)
        );

        assertThat(porDestinoAsc).hasSize(2);
        assertThat(porDestinoAsc.getContent().get(0).getDestino()).isEqualTo("CANELONES");
        assertThat(porDestinoAsc.getContent().get(1).getDestino()).isEqualTo("FLORES");

        Page<EstadisticaPasajeDto> porOrigen = pasajeRepository.contarAgrupadoPorDestinoPageable(
                desde, hasta, TipoDepartamento.ARTIGAS, "vendidos", false, Pageable.ofSize(10)
        );

        assertThat(porOrigen.getTotalElements()).isEqualTo(2);
    }

    @Test
    void testContarAgrupadoPorDestinoOrdenado() {
        LocalDateTime desde = now().minusDays(1);
        LocalDateTime hasta = now().plusDays(1);

        Localidad artigas = crearLocalidad("Artigas", TipoDepartamento.ARTIGAS);
        Localidad canelones = crearLocalidad("Canelones", TipoDepartamento.CANELONES);
        Localidad flores = crearLocalidad("Flores", TipoDepartamento.FLORES);
        Cliente cliente = crearCliente("Sofia", "López", "sofia@example.com", "222", true, TipoRol.CLIENTE);

        Viaje v1 = crearViajeConParadas(List.of(artigas, canelones), 10, 0);
        crearPasaje(cliente, v1, artigas, canelones, TipoEstadoPasaje.CONFIRMADO);
        crearPasaje(cliente, v1, artigas, canelones, TipoEstadoPasaje.CONFIRMADO);

        Viaje v2 = crearViajeConParadas(List.of(artigas, flores), 10, 0);
        crearPasaje(cliente, v2, artigas, flores, TipoEstadoPasaje.CONFIRMADO);

        Viaje v3 = crearViajeConParadas(List.of(artigas, canelones), 10, 0);
        crearPasaje(cliente, v3, artigas, canelones, TipoEstadoPasaje.DEVUELTO);

        List<EstadisticaPasajeDto> vendidosDesc = pasajeRepository.contarAgrupadoPorDestinoOrdenado(
                desde, hasta, null, "vendidos", false
        );
        assertThat(vendidosDesc).hasSize(2);
        assertThat(vendidosDesc.get(0).getDestino()).isEqualTo("CANELONES");
        assertThat(vendidosDesc.get(0).getVendidos()).isEqualTo(2L);
        assertThat(vendidosDesc.get(1).getDestino()).isEqualTo("FLORES");

        List<EstadisticaPasajeDto> destinoAsc = pasajeRepository.contarAgrupadoPorDestinoOrdenado(
                desde, hasta, null, "destino", true
        );
        assertThat(destinoAsc).hasSize(2);
        assertThat(destinoAsc.get(0).getDestino()).isEqualTo("CANELONES");
        assertThat(destinoAsc.get(1).getDestino()).isEqualTo("FLORES");

        List<EstadisticaPasajeDto> conFiltroOrigen = pasajeRepository.contarAgrupadoPorDestinoOrdenado(
                desde, hasta, TipoDepartamento.ARTIGAS, "vendidos", false
        );
        assertThat(conFiltroOrigen).hasSize(2);
        assertThat(conFiltroOrigen.stream().map(EstadisticaPasajeDto::getDestino)).contains("CANELONES", "FLORES");
    }
}
