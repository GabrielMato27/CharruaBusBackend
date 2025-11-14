package proyecto2025.charruabus.Repository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.test.annotation.DirtiesContext;
import proyecto2025.charruabus.Model.*;
import proyecto2025.charruabus.Type.TipoDepartamento;
import proyecto2025.charruabus.Type.TipoEstadoAsiento;
import proyecto2025.charruabus.Type.TipoMovimientoOmnibus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_CLASS)
class ViajeRepositoryTest {

    @Autowired
    private ViajeRepository viajeRepository;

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
    private AsientoRepository asientoRepository;

    private LocalDateTime now() {
        return LocalDateTime.now().withNano(0);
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

    private Viaje crearViajeConOmnibusYParadas(Omnibus omnibus, List<Localidad> localidades) {
        MovimientoOmnibus movimiento = movimientoOmnibusRepository.save(
                MovimientoOmnibus.builder()
                        .omnibus(omnibus)
                        .tipo(TipoMovimientoOmnibus.VIAJE)
                        .fechaInicio(now())
                        .fechaFin(now().plusDays(1))
                        .origen(localidades.get(0))
                        .destino(localidades.get(localidades.size() - 1))
                        .build()
        );

        Viaje viaje = viajeRepository.save(
                Viaje.builder()
                        .movimiento(movimiento)
                        .fechaHoraSalida(now().plusHours(1))
                        .fechaHoraLlegada(now().plusHours(1 + localidades.size()))
                        .precio(BigDecimal.valueOf(1000))
                        .cantidadPasajesVendibles(20)
                        .ventaDisponible(true)
                        .build()
        );

        List<Parada> paradas = new ArrayList<>();
        for (int i = 0; i < localidades.size(); i++) {
            paradas.add(Parada.builder()
                    .viaje(viaje)
                    .localidad(localidades.get(i))
                    .orden(i + 1)
                    .horaProgramada(now().plusHours(1 + i))
                    .build());
        }

        paradaRepository.saveAll(paradas);
        viaje.setParadas(paradas);

        return viajeRepository.save(viaje);
    }


    @Test
    void testBuscarViajesDisponiblesConFiltros() {
        Localidad locA = crearLocalidad("A", TipoDepartamento.ARTIGAS);
        Localidad locB = crearLocalidad("B", TipoDepartamento.CANELONES);
        Localidad locC = crearLocalidad("C", TipoDepartamento.FLORES);

        Viaje viaje1 = crearViajeConParadas(List.of(locA, locB, locC), 10, 2);

        crearViajeConParadas(List.of(locC, locB, locA), 10, 0);

        Viaje viaje3 = crearViajeConParadas(List.of(locA, locB), 10, 0);
        viaje3.setFechaHoraSalida(now().plusDays(3));
        viaje3.setFechaHoraLlegada(now().plusDays(3).plusHours(2));
        viajeRepository.save(viaje3);

        Viaje viaje4 = crearViajeConParadas(List.of(locA, locC, locB), 15, 5);

        crearViajeConParadas(List.of(locA, locC, locB), 15, 15);

        Page<Viaje> result = viajeRepository.buscarViajesDisponiblesConFiltros(
                locA.getId(),
                locB.getId(),
                now(),
                now().plusDays(2),
                5,
                TipoEstadoAsiento.DISPONIBLE,
                Pageable.ofSize(10)
        );

        assertThat(result).hasSize(2);
        assertThat(result.getContent())
                .extracting(Viaje::getId)
                .containsExactlyInAnyOrder(viaje1.getId(), viaje4.getId());
    }

    @Test
    void testBuscarViajesConFiltros() {
        Localidad locA = crearLocalidad("A", TipoDepartamento.ARTIGAS);
        Localidad locB = crearLocalidad("B", TipoDepartamento.CANELONES);
        Localidad locC = crearLocalidad("C", TipoDepartamento.FLORES);

        Omnibus omnibus1 = omnibusRepository.save(Omnibus.builder()
                .matricula("BUS-1")
                .cantidadAsientos(20)
                .activo(true)
                .build());

        Omnibus omnibus2 = omnibusRepository.save(Omnibus.builder()
                .matricula("BUS-2")
                .cantidadAsientos(20)
                .activo(true)
                .build());

        Viaje viaje1 = crearViajeConOmnibusYParadas(omnibus1, List.of(locA, locB, locC));

        Viaje viaje2 = crearViajeConOmnibusYParadas(omnibus2, List.of(locC, locB, locA));

        Viaje viaje3 = crearViajeConOmnibusYParadas(omnibus1, List.of(locA, locC, locB));

        Viaje viaje4 = crearViajeConOmnibusYParadas(omnibus1, List.of(locA, locB));
        viaje4.setFechaHoraSalida(now().plusDays(3));
        viaje4.setFechaHoraLlegada(now().plusDays(3).plusHours(2));
        viajeRepository.save(viaje4);

        Page<Viaje> result = viajeRepository.buscarViajesConFiltros(
                omnibus1.getId(),
                locA.getId(),    
                locB.getId(),    
                now(),
                now().plusDays(2),
                Pageable.ofSize(10)
        );

        assertThat(result).hasSize(2);
        assertThat(result.getContent())
                .extracting(Viaje::getId)
                .containsExactlyInAnyOrder(viaje1.getId(), viaje3.getId());

        Page<Viaje> soloDestino = viajeRepository.buscarViajesConFiltros(
                null,
                null,
                locB.getId(),
                null,
                null,
                Pageable.ofSize(10)
        );

        assertThat(soloDestino.getContent())
                .extracting(Viaje::getId)
                .contains(viaje1.getId(), viaje3.getId());

        Page<Viaje> soloOrigen = viajeRepository.buscarViajesConFiltros(
                null,
                locC.getId(),
                null,
                null,
                null,
                Pageable.ofSize(10)
        );

        assertThat(soloOrigen.getContent())
                .extracting(Viaje::getId)
                .contains(viaje2.getId(), viaje3.getId());

        Page<Viaje> sinOrigenNiDestino = viajeRepository.buscarViajesConFiltros(
                null,
                null,
                null,
                now(),
                now().plusDays(2),
                Pageable.ofSize(10)
        );

        assertThat(sinOrigenNiDestino.getContent())
                .extracting(Viaje::getId)
                .contains(viaje1.getId(), viaje2.getId(), viaje3.getId());
    }

    @Test
    void testFindByVentaDisponibleTrueAndFechaHoraSalidaLessThanEqual() {
        Localidad origen = crearLocalidad("Orig", TipoDepartamento.ARTIGAS);
        Localidad destino = crearLocalidad("Dest", TipoDepartamento.CANELONES);

        Viaje viaje1 = crearViajeConParadas(List.of(origen, destino), 10, 0);
        viaje1.setFechaHoraSalida(now().plusHours(1));
        viaje1.setFechaHoraLlegada(now().plusHours(3));
        viaje1.setVentaDisponible(true);
        viajeRepository.save(viaje1);

        Viaje viaje2 = crearViajeConParadas(List.of(origen, destino), 10, 0);
        viaje2.setFechaHoraSalida(now().plusDays(2));
        viaje2.setFechaHoraLlegada(now().plusDays(2).plusHours(2));
        viaje2.setVentaDisponible(true);
        viajeRepository.save(viaje2);

        Viaje viaje3 = crearViajeConParadas(List.of(origen, destino), 10, 0);
        viaje3.setFechaHoraSalida(now().plusHours(2));
        viaje3.setFechaHoraLlegada(now().plusHours(4));
        viaje3.setVentaDisponible(false);
        viajeRepository.save(viaje3);

        List<Viaje> encontrados = viajeRepository.findByVentaDisponibleTrueAndFechaHoraSalidaLessThanEqual(now().plusDays(1));

        assertThat(encontrados).hasSize(1);
        assertThat(encontrados.get(0).getId()).isEqualTo(viaje1.getId());
    }

    @Test
    void testContarTotalAsientosVendibles() {
        Localidad locA = crearLocalidad("Artigas", TipoDepartamento.ARTIGAS);
        Localidad locB = crearLocalidad("Canelones", TipoDepartamento.CANELONES);
        Localidad locC = crearLocalidad("Flores", TipoDepartamento.FLORES);

        crearViajeConParadas(List.of(locA, locB), 10, 5);

        crearViajeConParadas(List.of(locA, locC), 20, 0);

        Viaje viajeFueraDeRango = crearViajeConParadas(List.of(locB, locC), 10, 0);
        viajeFueraDeRango.setFechaHoraSalida(now().minusDays(10));
        viajeRepository.save(viajeFueraDeRango);

        long total = viajeRepository.contarTotalAsientosVendibles(
                now().minusDays(1),
                now().plusDays(2),
                TipoDepartamento.ARTIGAS,
                null
        );

        assertThat(total).isEqualTo(30);
    }
}
