package proyecto2025.charruabus.Repository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.annotation.DirtiesContext;
import proyecto2025.charruabus.Model.*;
import proyecto2025.charruabus.Type.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_CLASS)
class CompraRepositoryTest {

    @Autowired
    private CompraRepository compraRepository;

    @Autowired
    private ClienteRepository clienteRepository;

    @Autowired
    private PasajeRepository pasajeRepository;

    @Autowired
    private ViajeRepository viajeRepository;

    @Autowired
    private ViajeAsientoRepository viajeAsientoRepository;

    @Autowired
    private OmnibusRepository omnibusRepository;

    @Autowired
    private MovimientoOmnibusRepository movimientoOmnibusRepository;

    @Autowired
    private AsientoRepository asientoRepository;

    @Autowired
    private LocalidadRepository localidadRepository;

    @Autowired
    private ParadaRepository paradaRepository;

    private Compra crearCompra(Cliente cliente, TipoEstadoCompra estado, BigDecimal precio, LocalDateTime fecha) {
        return Compra.builder()
                .cliente(cliente)
                .estado(estado)
                .precioActual(precio)
                .fechaCompra(fecha)
                .orderId("ORDER" + fecha.toLocalTime().toSecondOfDay())
                .build();
    }

    private Cliente crearCliente(String email) {
        Cliente cliente = Cliente.builder()
                .email(email)
                .password("secret")
                .nombre("Test")
                .apellido("Cliente")
                .documento("12345678")
                .tipoDocumento(proyecto2025.charruabus.Type.TipoDocumento.CEDULA)
                .activo(true)
                .emailVerificado(true)
                .rol(proyecto2025.charruabus.Type.TipoRol.CLIENTE)
                .build();
        return clienteRepository.save(cliente);
    }

    private Viaje crearViaje() {
        Omnibus omnibus = Omnibus.builder()
                .matricula("ABC123-" + UUID.randomUUID())
                .cantidadAsientos(50)
                .activo(true)
                .build();

        omnibusRepository.save(omnibus);


        Localidad origen = localidadRepository.save(Localidad.builder()
                .nombre("Origen")
                .departamento(TipoDepartamento.CANELONES)
                .build());

        Localidad destino = localidadRepository.save(Localidad.builder()
                .nombre("Destino")
                .departamento(TipoDepartamento.MONTEVIDEO)
                .build());

        MovimientoOmnibus movimiento = movimientoOmnibusRepository.save(MovimientoOmnibus.builder()
                .omnibus(omnibus)
                .tipo(TipoMovimientoOmnibus.VIAJE)
                .fechaInicio(LocalDateTime.now())
                .fechaFin(LocalDateTime.now().plusDays(1))
                .origen(origen)
                .destino(destino)
                .build());

        movimientoOmnibusRepository.save(movimiento);

        Viaje viaje = Viaje.builder()
                .movimiento(movimiento)
                .fechaHoraSalida(LocalDateTime.now().plusHours(2))
                .fechaHoraLlegada(LocalDateTime.now().plusHours(5))
                .precio(BigDecimal.valueOf(1500))
                .cantidadPasajesVendibles(50)
                .ventaDisponible(true)
                .build();

        viaje = viajeRepository.save(viaje);

        Parada parada1 = Parada.builder()
                .viaje(viaje)
                .localidad(origen)
                .orden(1)
                .horaProgramada(LocalDateTime.now().plusHours(2))
                .build();

        Parada parada2 = Parada.builder()
                .viaje(viaje)
                .localidad(destino)
                .orden(2)
                .horaProgramada(LocalDateTime.now().plusHours(5))
                .build();

        paradaRepository.saveAll(List.of(parada1, parada2));

        viaje.setParadas(new ArrayList<>(List.of(parada1, parada2)));

        return viajeRepository.save(viaje);
    }

    private Pasaje crearPasaje(Viaje viaje, Compra compra) {
        List<Parada> paradas = viaje.getParadas();
        assertThat(paradas.size()).isGreaterThanOrEqualTo(2);

        Asiento asiento = Asiento.builder()
                .numero(1)
                .omnibus(viaje.getMovimiento().getOmnibus())
                .build();

        asientoRepository.save(asiento);

        ViajeAsiento viajeAsiento = ViajeAsiento.builder()
                .viaje(viaje)
                .asiento(asiento)
                .estado(TipoEstadoAsiento.CONFIRMADO)
                .build();

        viajeAsientoRepository.save(viajeAsiento);

        Pasaje pasaje = Pasaje.builder()
                .compra(compra)
                .paradaOrigen(paradas.get(0))
                .paradaDestino(paradas.get(1))
                .precio(BigDecimal.valueOf(1000))
                .subtotal(BigDecimal.valueOf(1000))
                .estadoPasaje(TipoEstadoPasaje.CONFIRMADO)
                .viajeAsiento(viajeAsiento)
                .descuento(BigDecimal.valueOf(50))
                .build();

        return pasajeRepository.save(pasaje);
    }

    @Test
    void testFindByOrderId() {
        Cliente cliente = crearCliente("cliente@test.com");
        Compra compra = crearCompra(cliente, TipoEstadoCompra.PENDIENTE, BigDecimal.valueOf(1000), LocalDateTime.now());
        compraRepository.save(compra);

        var encontrado = compraRepository.findByOrderId(compra.getOrderId());
        assertThat(encontrado).isPresent();
    }

    @Test
    void testBuscarPorClienteConFiltrosMatchCompleto() {
        Cliente cliente = crearCliente("completo@test.com");
        compraRepository.save(crearCompra(cliente, TipoEstadoCompra.COMPLETADA, BigDecimal.valueOf(1500), LocalDateTime.now().minusDays(1)));

        Pageable pageable = PageRequest.of(0, 5);
        var page = compraRepository.buscarPorClienteConFiltros(
                cliente.getId(),
                List.of(TipoEstadoCompra.COMPLETADA),
                LocalDateTime.now().minusDays(2).toLocalDate(),
                LocalDateTime.now().toLocalDate(),
                BigDecimal.valueOf(1000),
                BigDecimal.valueOf(2000),
                pageable
        );

        assertThat(page.getTotalElements()).isEqualTo(1);
    }

    @Test
    void testBuscarPorClienteConFiltrosConMultiplesCompras() {
        Cliente cliente = crearCliente("multi@test.com");

        Compra compra1 = crearCompra(cliente, TipoEstadoCompra.COMPLETADA, BigDecimal.valueOf(500), LocalDateTime.now().minusDays(2));
        Compra compra2 = crearCompra(cliente, TipoEstadoCompra.COMPLETADA, BigDecimal.valueOf(1200), LocalDateTime.now().minusDays(1));
        Compra compra3 = crearCompra(cliente, TipoEstadoCompra.CANCELADA, BigDecimal.valueOf(1500), LocalDateTime.now());
        Compra compra4 = crearCompra(cliente, TipoEstadoCompra.COMPLETADA, BigDecimal.valueOf(2000), LocalDateTime.now().minusDays(5));
        Compra compra5 = crearCompra(cliente, TipoEstadoCompra.PENDIENTE, BigDecimal.valueOf(900), LocalDateTime.now().minusDays(3));

        compraRepository.saveAll(List.of(compra1, compra2, compra3, compra4, compra5));

        Pageable pageable = PageRequest.of(0, 10);
        Page<Compra> result = compraRepository.buscarPorClienteConFiltros(
                cliente.getId(),
                List.of(TipoEstadoCompra.COMPLETADA, TipoEstadoCompra.PENDIENTE),
                LocalDateTime.now().minusDays(6).toLocalDate(),
                LocalDateTime.now().toLocalDate(),
                BigDecimal.valueOf(800),
                BigDecimal.valueOf(2000),
                pageable
        );

        assertThat(result.getTotalElements()).isEqualTo(3);
        assertThat(result.getContent())
                .extracting("precioActual")
                .containsExactlyInAnyOrder(BigDecimal.valueOf(1200), BigDecimal.valueOf(2000), BigDecimal.valueOf(900));
    }

    @Test
    void testBuscarPorClienteConFiltrosSinEstado() {
        Cliente cliente = crearCliente("sinstado@test.com");
        compraRepository.save(crearCompra(cliente, TipoEstadoCompra.PENDIENTE, BigDecimal.valueOf(800), LocalDateTime.now()));

        Pageable pageable = PageRequest.of(0, 5);
        var page = compraRepository.buscarPorClienteConFiltros(
                cliente.getId(),
                null,
                LocalDateTime.now().minusDays(1).toLocalDate(),
                LocalDateTime.now().plusDays(1).toLocalDate(),
                BigDecimal.valueOf(500),
                BigDecimal.valueOf(1000),
                pageable
        );

        assertThat(page.getTotalElements()).isEqualTo(1);
    }

    @Test
    void testBuscarPorClienteConFiltrosSinMontos() {
        Cliente cliente = crearCliente("sinmontos@test.com");
        compraRepository.save(crearCompra(cliente, TipoEstadoCompra.PENDIENTE, BigDecimal.valueOf(300), LocalDateTime.now()));

        Pageable pageable = PageRequest.of(0, 5);
        var page = compraRepository.buscarPorClienteConFiltros(
                cliente.getId(),
                List.of(TipoEstadoCompra.PENDIENTE),
                LocalDateTime.now().minusDays(1).toLocalDate(),
                LocalDateTime.now().plusDays(1).toLocalDate(),
                null,
                null,
                pageable
        );

        assertThat(page.getTotalElements()).isEqualTo(1);
    }

    @Test
    void testBuscarPorClienteConFiltrosSinFechas() {
        Cliente cliente = crearCliente("sinfechas@test.com");
        compraRepository.save(crearCompra(cliente, TipoEstadoCompra.COMPLETADA, BigDecimal.valueOf(900), LocalDateTime.now()));

        Pageable pageable = PageRequest.of(0, 5);
        var page = compraRepository.buscarPorClienteConFiltros(
                cliente.getId(),
                List.of(TipoEstadoCompra.COMPLETADA),
                null,
                null,
                BigDecimal.valueOf(800),
                BigDecimal.valueOf(1000),
                pageable
        );

        assertThat(page.getTotalElements()).isEqualTo(1);
    }

    @Test
    void testBuscarPorClienteConFiltrosSinFechasReal() {
        Cliente cliente = crearCliente("cliente1@test.com");
        Cliente otroCliente = crearCliente("cliente2@test.com");

        Compra compraValida1 = crearCompra(cliente, TipoEstadoCompra.COMPLETADA, BigDecimal.valueOf(1500), LocalDateTime.now().minusDays(1));
        Compra compraValida2 = crearCompra(cliente, TipoEstadoCompra.PENDIENTE, BigDecimal.valueOf(1000), LocalDateTime.now().minusDays(2));
        Compra compraFueraDeMonto = crearCompra(cliente, TipoEstadoCompra.PENDIENTE, BigDecimal.valueOf(500), LocalDateTime.now().minusDays(3));
        Compra compraEstadoNoIncluido = crearCompra(cliente, TipoEstadoCompra.CANCELADA, BigDecimal.valueOf(1300), LocalDateTime.now().minusDays(1));
        Compra compraOtroCliente = crearCompra(otroCliente, TipoEstadoCompra.COMPLETADA, BigDecimal.valueOf(1600), LocalDateTime.now());

        compraRepository.saveAll(List.of(
                compraValida1, compraValida2, compraFueraDeMonto, compraEstadoNoIncluido, compraOtroCliente
        ));

        Pageable pageable = PageRequest.of(0, 10);
        Page<Compra> result = compraRepository.buscarPorClienteConFiltrosSinFechas(
                cliente.getId(),
                List.of(TipoEstadoCompra.COMPLETADA, TipoEstadoCompra.PENDIENTE),
                BigDecimal.valueOf(900),
                BigDecimal.valueOf(1600),
                pageable
        );

        assertThat(result.getTotalElements()).isEqualTo(2);
        assertThat(result.getContent())
                .extracting("precioActual")
                .containsExactlyInAnyOrder(BigDecimal.valueOf(1500), BigDecimal.valueOf(1000));
    }


    @Test
    void testBuscarPorClienteConFiltrosNoMatch() {
        Cliente cliente = crearCliente("nomatch@test.com");
        compraRepository.save(crearCompra(cliente, TipoEstadoCompra.COMPLETADA, BigDecimal.valueOf(500), LocalDateTime.now().minusDays(10)));

        Pageable pageable = PageRequest.of(0, 5);
        var page = compraRepository.buscarPorClienteConFiltros(
                cliente.getId(),
                List.of(TipoEstadoCompra.COMPLETADA),
                LocalDateTime.now().minusDays(2).toLocalDate(),
                LocalDateTime.now().toLocalDate(),
                BigDecimal.valueOf(600),
                BigDecimal.valueOf(1000),
                pageable
        );

        assertThat(page.getTotalElements()).isZero();
    }

    @Test
    void testBuscarPorClienteConFiltrosIgnoraComprasDeOtroCliente() {
        Cliente clienteA = crearCliente("clientea@test.com");
        Cliente clienteB = crearCliente("clienteb@test.com");

        Compra compraClienteA = crearCompra(
                clienteA,
                TipoEstadoCompra.COMPLETADA,
                BigDecimal.valueOf(1500),
                LocalDateTime.now().minusDays(1)
        );

        Compra compraClienteB = crearCompra(
                clienteB,
                TipoEstadoCompra.COMPLETADA,
                BigDecimal.valueOf(1500),
                LocalDateTime.now().minusDays(1)
        );

        compraRepository.saveAll(List.of(compraClienteA, compraClienteB));

        Pageable pageable = PageRequest.of(0, 10);
        Page<Compra> result = compraRepository.buscarPorClienteConFiltros(
                clienteA.getId(),
                List.of(TipoEstadoCompra.COMPLETADA),
                LocalDateTime.now().minusDays(5).toLocalDate(),
                LocalDateTime.now().toLocalDate(),
                BigDecimal.valueOf(1000),
                BigDecimal.valueOf(2000),
                pageable
        );

        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent().get(0).getCliente().getEmail()).isEqualTo("clientea@test.com");
    }

    @Test
    void testBuscaConFiltrosConMultiplesCompras() {
        Cliente cliente = crearCliente("filtrado@test.com");

        Compra compra1 = crearCompra(cliente, TipoEstadoCompra.PENDIENTE, BigDecimal.valueOf(900), LocalDateTime.now().minusDays(2));
        Compra compra2 = crearCompra(cliente, TipoEstadoCompra.COMPLETADA, BigDecimal.valueOf(1500), LocalDateTime.now().minusDays(1));
        Compra compra3 = crearCompra(cliente, TipoEstadoCompra.CANCELADA, BigDecimal.valueOf(800), LocalDateTime.now());
        Compra compra4 = crearCompra(cliente, TipoEstadoCompra.COMPLETADA, BigDecimal.valueOf(1800), LocalDateTime.now().minusDays(10));

        compraRepository.saveAll(List.of(compra1, compra2, compra3, compra4));

        Pageable pageable = PageRequest.of(0, 10);
        Page<Compra> result = compraRepository.buscaConFiltros(
                List.of(TipoEstadoCompra.COMPLETADA, TipoEstadoCompra.PENDIENTE),
                LocalDateTime.now().minusDays(3).toLocalDate(),
                LocalDateTime.now().toLocalDate(),
                BigDecimal.valueOf(850),
                BigDecimal.valueOf(1600),
                pageable
        );

        assertThat(result.getTotalElements()).isEqualTo(2);
        assertThat(result.getContent())
                .extracting("precioActual")
                .containsExactlyInAnyOrder(BigDecimal.valueOf(900), BigDecimal.valueOf(1500));
    }

    @Test
    void testBuscarConFiltrosSinFechas() {
        Cliente cliente = crearCliente("nofecha@test.com");

        Compra c1 = crearCompra(cliente, TipoEstadoCompra.PENDIENTE, BigDecimal.valueOf(1000), LocalDateTime.now());
        Compra c2 = crearCompra(cliente, TipoEstadoCompra.COMPLETADA, BigDecimal.valueOf(1500), LocalDateTime.now());
        Compra c3 = crearCompra(cliente, TipoEstadoCompra.CANCELADA, BigDecimal.valueOf(1800), LocalDateTime.now());

        compraRepository.saveAll(List.of(c1, c2, c3));

        Pageable pageable = PageRequest.of(0, 10);
        Page<Compra> result = compraRepository.buscarConFiltrosSinFechas(
                List.of(TipoEstadoCompra.PENDIENTE, TipoEstadoCompra.COMPLETADA),
                BigDecimal.valueOf(900),
                BigDecimal.valueOf(1600),
                pageable
        );

        assertThat(result.getTotalElements()).isEqualTo(2);
        assertThat(result.getContent())
                .extracting("estado")
                .containsExactlyInAnyOrder(TipoEstadoCompra.PENDIENTE, TipoEstadoCompra.COMPLETADA);
    }

    @Test
    void testBuscaConFiltrosSinResultados() {
        Cliente cliente = crearCliente("nomatch@test.com");

        Compra c1 = crearCompra(cliente, TipoEstadoCompra.PENDIENTE, BigDecimal.valueOf(500), LocalDateTime.now().minusDays(5));
        Compra c2 = crearCompra(cliente, TipoEstadoCompra.CANCELADA, BigDecimal.valueOf(300), LocalDateTime.now().minusDays(3));

        compraRepository.saveAll(List.of(c1, c2));

        Pageable pageable = PageRequest.of(0, 10);
        Page<Compra> result = compraRepository.buscaConFiltros(
                List.of(TipoEstadoCompra.COMPLETADA),
                LocalDateTime.now().minusDays(2).toLocalDate(),
                LocalDateTime.now().toLocalDate(),
                BigDecimal.valueOf(1000),
                BigDecimal.valueOf(2000),
                pageable
        );

        assertThat(result).isEmpty();
    }

    @Test
    void testBuscarConFiltrosSinFechasSinResultados() {
        Cliente cliente = crearCliente("sinfiltro@test.com");

        Compra c1 = crearCompra(cliente, TipoEstadoCompra.PENDIENTE, BigDecimal.valueOf(100), LocalDateTime.now());
        Compra c2 = crearCompra(cliente, TipoEstadoCompra.CANCELADA, BigDecimal.valueOf(300), LocalDateTime.now());

        compraRepository.saveAll(List.of(c1, c2));

        Pageable pageable = PageRequest.of(0, 10);
        Page<Compra> result = compraRepository.buscarConFiltrosSinFechas(
                List.of(TipoEstadoCompra.COMPLETADA), 
                BigDecimal.valueOf(800),          
                BigDecimal.valueOf(1500),
                pageable
        );

        assertThat(result).isEmpty();
    }

    @Test
    void testFindPendientesPorViajes() {
        Cliente cliente = crearCliente("viaje@test.com");

        Viaje viaje1 = crearViaje();
        Viaje viaje2 = crearViaje();

        Compra compra1 = compraRepository.save(crearCompra(cliente, TipoEstadoCompra.PENDIENTE, BigDecimal.valueOf(1000), LocalDateTime.now()));
        Pasaje pasaje1 = crearPasaje(viaje1, compra1);
        compra1.setPasajes(List.of(pasaje1));

        Compra compra2 = compraRepository.save(crearCompra(cliente, TipoEstadoCompra.PENDIENTE, BigDecimal.valueOf(900), LocalDateTime.now().minusHours(1)));
        Pasaje pasaje2 = crearPasaje(viaje2, compra2);
        compra2.setPasajes(List.of(pasaje2));

        Compra compra3 = compraRepository.save(crearCompra(cliente, TipoEstadoCompra.CANCELADA, BigDecimal.valueOf(800), LocalDateTime.now().minusHours(2)));
        Pasaje pasaje3 = crearPasaje(viaje1, compra3);
        compra3.setPasajes(List.of(pasaje3));

        List<Compra> result = compraRepository.findPendientesPorViajes(
                TipoEstadoCompra.PENDIENTE,
                List.of(viaje1.getId(), viaje2.getId())
        );

        assertThat(result).hasSize(2)
                .extracting("precioActual")
                .containsExactlyInAnyOrder(BigDecimal.valueOf(1000), BigDecimal.valueOf(900));
    }

    @Test
    void testFindComprasConPasajesConfirmados() {
        Cliente cliente = crearCliente("confirmado@test.com");
        Viaje viaje = crearViaje();

        Compra compraValida1 = compraRepository.save(crearCompra(cliente, TipoEstadoCompra.COMPLETADA, BigDecimal.valueOf(1200), LocalDateTime.now()));
        Pasaje pasajeConfirmado1 = crearPasaje(viaje, compraValida1);
        pasajeConfirmado1.setEstadoPasaje(TipoEstadoPasaje.CONFIRMADO);
        pasajeRepository.save(pasajeConfirmado1);

        Compra compraValida2 = compraRepository.save(crearCompra(cliente, TipoEstadoCompra.COMPLETADA, BigDecimal.valueOf(1500), LocalDateTime.now()));
        Pasaje pasajeConfirmado2 = crearPasaje(viaje, compraValida2);
        pasajeConfirmado2.setEstadoPasaje(TipoEstadoPasaje.CONFIRMADO);
        pasajeRepository.save(pasajeConfirmado2);

        Compra compraInvalidaEstadoCompra = compraRepository.save(crearCompra(cliente, TipoEstadoCompra.PENDIENTE, BigDecimal.valueOf(900), LocalDateTime.now()));
        Pasaje pasaje1 = crearPasaje(viaje, compraInvalidaEstadoCompra);
        pasajeRepository.save(pasaje1);

        Compra compraInvalidaEstadoPasaje = compraRepository.save(crearCompra(cliente, TipoEstadoCompra.COMPLETADA, BigDecimal.valueOf(800), LocalDateTime.now()));
        Pasaje pasaje2 = crearPasaje(viaje, compraInvalidaEstadoPasaje);
        pasaje2.setEstadoPasaje(TipoEstadoPasaje.CANCELADO);
        pasajeRepository.save(pasaje2);

        List<Compra> result = compraRepository.findComprasConPasajesConfirmados(
                TipoEstadoCompra.COMPLETADA,
                TipoEstadoPasaje.CONFIRMADO,
                List.of(viaje.getId())
        );

        assertThat(result).hasSize(2)
                .extracting("id")
                .containsExactlyInAnyOrder(compraValida1.getId(), compraValida2.getId());
    }

    @Test
    void testFindComprasPendientesExpiradas() {
        Cliente cliente = crearCliente("expiradas@test.com");

        Compra vigente = crearCompra(cliente, TipoEstadoCompra.PENDIENTE, BigDecimal.valueOf(1000), LocalDateTime.now());
        Compra expirada1 = crearCompra(cliente, TipoEstadoCompra.PENDIENTE, BigDecimal.valueOf(800), LocalDateTime.now().minusHours(2));
        Compra expirada2 = crearCompra(cliente, TipoEstadoCompra.PENDIENTE, BigDecimal.valueOf(900), LocalDateTime.now().minusDays(1));
        Compra noAplicable = crearCompra(cliente, TipoEstadoCompra.COMPLETADA, BigDecimal.valueOf(1200), LocalDateTime.now().minusDays(2));

        compraRepository.saveAll(List.of(vigente, expirada1, expirada2, noAplicable));

        LocalDateTime fechaLimite = LocalDateTime.now().minusMinutes(30);
        List<Compra> result = compraRepository.findComprasPendientesExpiradas(fechaLimite);

        assertThat(result).hasSize(2)
                .extracting("id")
                .containsExactlyInAnyOrder(expirada1.getId(), expirada2.getId());
    }

    @Test
    void testObtenerEstadisticasComprasClientes() {
        Cliente cliente1 = crearCliente("cliente1@test.com");
        Cliente cliente2 = crearCliente("cliente2@test.com");
        Viaje viaje = crearViaje();

        Compra compra1 = compraRepository.save(crearCompra(cliente1, TipoEstadoCompra.COMPLETADA, BigDecimal.valueOf(1000), LocalDateTime.now().minusDays(1)));
        Pasaje pasaje1 = crearPasaje(viaje, compra1);
        pasaje1.setEstadoPasaje(TipoEstadoPasaje.CONFIRMADO);
        pasaje1.setSubtotal(BigDecimal.valueOf(1000));
        pasajeRepository.save(pasaje1);

        Compra compra2 = compraRepository.save(crearCompra(cliente1, TipoEstadoCompra.COMPLETADA, BigDecimal.valueOf(800), LocalDateTime.now()));
        Pasaje pasaje2 = crearPasaje(viaje, compra2);
        pasaje2.setEstadoPasaje(TipoEstadoPasaje.CONFIRMADO);
        pasaje2.setSubtotal(BigDecimal.valueOf(800));
        pasajeRepository.save(pasaje2);

        Compra compra3 = compraRepository.save(crearCompra(cliente2, TipoEstadoCompra.COMPLETADA, BigDecimal.valueOf(1200), LocalDateTime.now()));
        Pasaje pasaje3 = crearPasaje(viaje, compra3);
        pasaje3.setEstadoPasaje(TipoEstadoPasaje.CONFIRMADO);
        pasaje3.setSubtotal(BigDecimal.valueOf(1200));
        pasajeRepository.save(pasaje3);

        Compra compra4 = compraRepository.save(crearCompra(cliente2, TipoEstadoCompra.CANCELADA, BigDecimal.valueOf(700), LocalDateTime.now()));
        Pasaje pasaje4 = crearPasaje(viaje, compra4);
        pasaje4.setEstadoPasaje(TipoEstadoPasaje.CANCELADO);
        pasaje4.setSubtotal(BigDecimal.valueOf(700));
        pasajeRepository.save(pasaje4);

        List<Object[]> result = compraRepository.obtenerEstadisticasComprasClientes(
                LocalDateTime.now().minusDays(2),
                LocalDateTime.now().plusDays(1)
        );

        assertThat(result).hasSize(2);

        Object[] estadistica1 = result.get(0);
        assertThat(estadistica1[0]).isEqualTo("cliente1@test.com");
        assertThat(estadistica1[1]).isEqualTo(2L);
        BigDecimal total1 = (BigDecimal) estadistica1[2];
        assertThat(total1).isEqualByComparingTo("1800");

        Object[] estadistica2 = result.get(1);
        assertThat(estadistica2[0]).isEqualTo("cliente2@test.com");
        assertThat(estadistica2[1]).isEqualTo(1L);
        BigDecimal total2 = (BigDecimal) estadistica2[2];
        assertThat(total2).isEqualByComparingTo("1200");
    }
}
