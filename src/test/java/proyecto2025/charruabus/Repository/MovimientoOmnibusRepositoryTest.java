package proyecto2025.charruabus.Repository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.annotation.DirtiesContext;
import proyecto2025.charruabus.Dto.Estadisticas.EstadisticaOmnibusDto;
import proyecto2025.charruabus.Dto.Estadisticas.EstadisticaViajePorDepartamentoDto;
import proyecto2025.charruabus.Model.Localidad;
import proyecto2025.charruabus.Model.MovimientoOmnibus;
import proyecto2025.charruabus.Model.Omnibus;
import proyecto2025.charruabus.Type.TipoDepartamento;
import proyecto2025.charruabus.Type.TipoMovimientoOmnibus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_CLASS)
class MovimientoOmnibusRepositoryTest {

    @Autowired
    private MovimientoOmnibusRepository movimientoOmnibusRepository;

    @Autowired
    private OmnibusRepository omnibusRepository;

    @Autowired
    private LocalidadRepository localidadRepository;

    private Omnibus crearOmnibus() {
        return omnibusRepository.save(Omnibus.builder()
                .matricula("TST-" + UUID.randomUUID())
                .cantidadAsientos(50)
                .activo(true)
                .build());
    }

    private Localidad crearLocalidad(String nombre) {
        return localidadRepository.save(Localidad.builder()
                .nombre(nombre)
                .departamento(TipoDepartamento.MONTEVIDEO)
                .build());
    }

    private Localidad crearLocalidadConDepartamento(String nombre, TipoDepartamento depto) {
        return localidadRepository.save(Localidad.builder()
                .nombre(nombre)
                .departamento(depto)
                .build());
    }

    private MovimientoOmnibus crearMovimiento(Omnibus omnibus, LocalDateTime inicio, LocalDateTime fin,
                                              TipoMovimientoOmnibus tipo, Localidad origen, Localidad destino) {
        return movimientoOmnibusRepository.save(MovimientoOmnibus.builder()
                .omnibus(omnibus)
                .tipo(tipo)
                .fechaInicio(inicio)
                .fechaFin(fin)
                .origen(origen)
                .destino(destino)
                .build());
    }

    private LocalDateTime now() {
        return LocalDateTime.now().withNano(0);
    }

    @Test
    void testFindByOmnibusIdAndFechaFinGreaterThanEqualAndFechaInicioLessThanEqual() {
        Omnibus omnibus = crearOmnibus();
        Localidad localidad = crearLocalidad("MVD");
        MovimientoOmnibus movimiento = crearMovimiento(omnibus, now().minusHours(1), now().plusHours(1),
                TipoMovimientoOmnibus.VIAJE, localidad, localidad);

        var result = movimientoOmnibusRepository.findByOmnibusIdAndFechaFinGreaterThanEqualAndFechaInicioLessThanEqual(
                omnibus.getId(), now().minusHours(2), now().plusHours(2));

        assertThat(result).containsExactly(movimiento);
    }

    @Test
    void testExistsByOmnibusIdAndFechaInicioAfter() {
        Omnibus omnibus = crearOmnibus();
        Localidad localidad = crearLocalidad("L");
        crearMovimiento(omnibus, now().plusDays(1), now().plusDays(2),
                TipoMovimientoOmnibus.VIAJE, localidad, localidad);

        boolean exists = movimientoOmnibusRepository.existsByOmnibusIdAndFechaInicioAfter(omnibus.getId(), now());

        assertThat(exists).isTrue();
    }

    @Test
    void testFindFirstByOmnibusIdAndTipoInAndFechaFinBeforeOrderByFechaFinDesc() {
        Omnibus omnibus = crearOmnibus();
        Localidad localidad = crearLocalidad("Y");

        MovimientoOmnibus mov = crearMovimiento(omnibus, now().minusDays(4), now().minusDays(2),
                TipoMovimientoOmnibus.MANTENIMIENTO, localidad, localidad);

        var result = movimientoOmnibusRepository.findFirstByOmnibusIdAndTipoInAndFechaFinBeforeOrderByFechaFinDesc(
                omnibus.getId(), List.of(TipoMovimientoOmnibus.MANTENIMIENTO), now());

        assertThat(result).isPresent().contains(mov);
    }

    @Test
    void testFindByOmnibusIdAndTipoInAndFechaInicioAfterAndOrigenIdNotOrderByFechaInicioAsc() {
        Omnibus omnibus = crearOmnibus();
        Localidad origen1 = crearLocalidad("Orig1");
        Localidad origen2 = crearLocalidad("Orig2");
        Localidad destino = crearLocalidad("Destino");

        MovimientoOmnibus mov = crearMovimiento(omnibus, now().plusHours(2), now().plusHours(4),
                TipoMovimientoOmnibus.MANTENIMIENTO, origen2, destino);

        var result = movimientoOmnibusRepository.findByOmnibusIdAndTipoInAndFechaInicioAfterAndOrigenIdNotOrderByFechaInicioAsc(
                omnibus.getId(), List.of(TipoMovimientoOmnibus.MANTENIMIENTO), now(), origen1.getId());

        assertThat(result).containsExactly(mov);
    }

    @Test
    void testFindViajesPorOmnibusConFiltros() {
        Omnibus omnibus = crearOmnibus();
        Localidad origen = crearLocalidad("Origen");
        Localidad destino = crearLocalidad("Destino");

        MovimientoOmnibus m1 = crearMovimiento(
                omnibus,
                now().plusDays(1),
                now().plusDays(2),
                TipoMovimientoOmnibus.VIAJE,
                origen,
                destino
        );

        MovimientoOmnibus m2 = crearMovimiento(
                omnibus,
                now().plusDays(3),
                now().plusDays(4),
                TipoMovimientoOmnibus.VIAJE,
                origen,
                destino
        );

        crearMovimiento(
                omnibus,
                now().minusDays(5),
                now().minusDays(4),
                TipoMovimientoOmnibus.MANTENIMIENTO,
                origen,
                destino
        );

        Page<MovimientoOmnibus> result = movimientoOmnibusRepository.findViajesPorOmnibusConFiltros(
                omnibus.getId(),
                now(),
                now().plusDays(5),
                List.of(TipoMovimientoOmnibus.VIAJE),
                origen.getId(),
                destino.getId(),
                PageRequest.of(0, 10)
        );

        assertThat(result).hasSize(2);
        assertThat(result.getContent())
                .extracting("id")
                .containsExactlyInAnyOrder(m1.getId(), m2.getId());
    }

    @Test
    void testFindViajesPorOmnibusConFiltrosSinTipoFiltrado() {
        Omnibus omnibus = crearOmnibus();
        Localidad origen = crearLocalidad("OrigY");
        Localidad destino = crearLocalidad("DestY");

        MovimientoOmnibus viaje = crearMovimiento(
                omnibus,
                now().plusDays(1),
                now().plusDays(2),
                TipoMovimientoOmnibus.VIAJE,
                origen,
                destino
        );

        MovimientoOmnibus mantenimiento = crearMovimiento(
                omnibus,
                now().plusDays(3),
                now().plusDays(4),
                TipoMovimientoOmnibus.MANTENIMIENTO,
                origen,
                destino
        );

        Page<MovimientoOmnibus> result = movimientoOmnibusRepository.findViajesPorOmnibusConFiltros(
                omnibus.getId(),
                now(),
                now().plusDays(5),
                null,
                origen.getId(),
                destino.getId(),
                PageRequest.of(0, 10)
        );

        assertThat(result).hasSize(2);
        assertThat(result).extracting("tipo")
                .containsExactlyInAnyOrder(TipoMovimientoOmnibus.VIAJE, TipoMovimientoOmnibus.MANTENIMIENTO);
    }

    @Test
    void testFindViajesPorOmnibusConFiltrosSinOrigenNiDestino() {
        Omnibus omnibus = crearOmnibus();
        Localidad origen = crearLocalidad("OrigZ");
        Localidad destino = crearLocalidad("DestZ");

        MovimientoOmnibus m1 = crearMovimiento(
                omnibus,
                now().plusHours(1),
                now().plusHours(2),
                TipoMovimientoOmnibus.VIAJE,
                origen,
                destino
        );

        Page<MovimientoOmnibus> result = movimientoOmnibusRepository.findViajesPorOmnibusConFiltros(
                omnibus.getId(),
                now().minusDays(1),
                now().plusDays(1),
                List.of(TipoMovimientoOmnibus.VIAJE),
                null, 
                null,
                PageRequest.of(0, 10)
        );

        assertThat(result).hasSize(1);
        assertThat(result.getContent().get(0).getId()).isEqualTo(m1.getId());
    }

    @Test
    void testFindViajesPorOmnibusConFiltrosSinNingunFiltro() {
        Omnibus omnibus = crearOmnibus();
        Localidad origen = crearLocalidad("OrigNull");
        Localidad destino = crearLocalidad("DestNull");

        MovimientoOmnibus viaje1 = crearMovimiento(
                omnibus,
                now().plusDays(1),
                now().plusDays(2),
                TipoMovimientoOmnibus.VIAJE,
                origen,
                destino
        );

        MovimientoOmnibus mantenimiento = crearMovimiento(
                omnibus,
                now().plusDays(3),
                now().plusDays(4),
                TipoMovimientoOmnibus.MANTENIMIENTO,
                origen,
                destino
        );

        MovimientoOmnibus viaje2 = crearMovimiento(
                omnibus,
                now().minusDays(1),
                now().plusHours(5),
                TipoMovimientoOmnibus.VIAJE,
                origen,
                destino
        );

        Page<MovimientoOmnibus> result = movimientoOmnibusRepository.findViajesPorOmnibusConFiltros(
                omnibus.getId(),
                null,
                null,
                null,
                null,
                null,
                PageRequest.of(0, 10)
        );

        assertThat(result).hasSize(3);
        assertThat(result).extracting("id")
                .containsExactlyInAnyOrder(viaje1.getId(), mantenimiento.getId(), viaje2.getId());
    }

    @Test
    void testFindViajesPorOmnibusConFiltrosConMultiplesOmnibus() {
        Omnibus omnibus1 = crearOmnibus();
        Omnibus omnibus2 = crearOmnibus();
        Localidad origen = crearLocalidad("MultiOrig");
        Localidad destino = crearLocalidad("MultiDest");

        MovimientoOmnibus mov1 = crearMovimiento(
                omnibus1,
                now().plusDays(1),
                now().plusDays(2),
                TipoMovimientoOmnibus.VIAJE,
                origen,
                destino
        );

        crearMovimiento(
                omnibus2,
                now().plusDays(1),
                now().plusDays(2),
                TipoMovimientoOmnibus.VIAJE,
                origen,
                destino
        );

        Page<MovimientoOmnibus> result = movimientoOmnibusRepository.findViajesPorOmnibusConFiltros(
                omnibus1.getId(),
                now(),
                now().plusDays(3),
                List.of(TipoMovimientoOmnibus.VIAJE),
                origen.getId(),
                destino.getId(),
                PageRequest.of(0, 10)
        );

        assertThat(result).hasSize(1);
        assertThat(result.getContent().get(0).getId()).isEqualTo(mov1.getId());
    }

    @Test
    void testFindViajesPorOmnibusConFiltrosSinOmnibusExistente() {
        Long idInexistente = 9999L;
        Localidad origen = crearLocalidad("OrigFake");
        Localidad destino = crearLocalidad("DestFake");

        Page<MovimientoOmnibus> result = movimientoOmnibusRepository.findViajesPorOmnibusConFiltros(
                idInexistente,
                now().minusDays(10),
                now().plusDays(10),
                List.of(TipoMovimientoOmnibus.VIAJE),
                origen.getId(),
                destino.getId(),
                PageRequest.of(0, 10)
        );

        assertThat(result).isEmpty();
    }

    @Test
    void testContarViajesAgrupadoPorDestinoPageableBasico() {
        Omnibus omnibus = crearOmnibus();
        Localidad origen = localidadRepository.save(Localidad.builder()
                .nombre("Orig")
                .departamento(TipoDepartamento.SALTO)
                .build());

        Localidad destino = localidadRepository.save(Localidad.builder()
                .nombre("Dest")
                .departamento(TipoDepartamento.CANELONES)
                .build());

        crearMovimiento(omnibus, now().minusDays(2), now().minusDays(1), TipoMovimientoOmnibus.VIAJE, origen, destino);
        crearMovimiento(omnibus, now().minusHours(3), now().plusHours(2), TipoMovimientoOmnibus.VIAJE, origen, destino);

        Page<EstadisticaViajePorDepartamentoDto> result =
                movimientoOmnibusRepository.contarViajesAgrupadoPorDestinoPageable(
                        now().minusDays(5),
                        now().plusDays(1),
                        null,
                        "cantidadViajes",
                        false,
                        PageRequest.of(0, 10)
                );

        assertThat(result).hasSize(1);
        EstadisticaViajePorDepartamentoDto dto = result.getContent().get(0);
        assertThat(dto.getDepartamento()).isEqualTo(TipoDepartamento.CANELONES.name());
        assertThat(dto.getCantidadViajes()).isEqualTo(2L);
    }

    @Test
    void testContarViajesAgrupadoPorDestinoPageableConFiltroDeOrigen() {
        Omnibus omnibus = crearOmnibus();

        Localidad origenA = crearLocalidadConDepartamento("OrigA", TipoDepartamento.SALTO);
        Localidad origenB = crearLocalidadConDepartamento("OrigB", TipoDepartamento.ARTIGAS);
        Localidad destino = crearLocalidadConDepartamento("DestX", TipoDepartamento.MALDONADO);

        crearMovimiento(omnibus, now().minusDays(1), now(), TipoMovimientoOmnibus.VIAJE, origenA, destino);
        crearMovimiento(omnibus, now().minusDays(2), now().minusDays(1), TipoMovimientoOmnibus.VIAJE, origenB, destino);

        Page<EstadisticaViajePorDepartamentoDto> result =
                movimientoOmnibusRepository.contarViajesAgrupadoPorDestinoPageable(
                        now().minusDays(5),
                        now().plusDays(1),
                        TipoDepartamento.SALTO, 
                        "departamento",
                        true,
                        PageRequest.of(0, 10)
                );

        assertThat(result).hasSize(1);
        EstadisticaViajePorDepartamentoDto dto = result.getContent().get(0);
        assertThat(dto.getDepartamento()).isEqualTo("MALDONADO");
        assertThat(dto.getCantidadViajes()).isEqualTo(1L);
    }

    @Test
    void testContarViajesAgrupadoPorDestinoPageableSinResultados() {
        Page<EstadisticaViajePorDepartamentoDto> result =
                movimientoOmnibusRepository.contarViajesAgrupadoPorDestinoPageable(
                        now().minusDays(10),
                        now().minusDays(5),
                        TipoDepartamento.RIVERA,
                        "departamento",
                        true,
                        PageRequest.of(0, 10)
                );

        assertThat(result).isEmpty();
    }

    @Test
    void testContarViajesAgrupadoPorDestinoPageableOrdenPorNombre() {
        Omnibus omnibus = crearOmnibus();
        Localidad origen = crearLocalidadConDepartamento("Orig", TipoDepartamento.SALTO);

        Localidad dest1 = crearLocalidadConDepartamento("Dest1", TipoDepartamento.ARTIGAS);
        Localidad dest2 = crearLocalidadConDepartamento("Dest2", TipoDepartamento.CANELONES);

        crearMovimiento(omnibus, now().minusDays(2), now().minusDays(1), TipoMovimientoOmnibus.VIAJE, origen, dest1);
        crearMovimiento(omnibus, now().minusDays(1), now(), TipoMovimientoOmnibus.VIAJE, origen, dest2);

        Page<EstadisticaViajePorDepartamentoDto> result =
                movimientoOmnibusRepository.contarViajesAgrupadoPorDestinoPageable(
                        now().minusDays(5),
                        now().plusDays(1),
                        null,
                        "departamento",
                        true,
                        PageRequest.of(0, 10)
                );

        assertThat(result).hasSize(2);
        assertThat(result.getContent().get(0).getDepartamento()).isEqualTo("ARTIGAS");
        assertThat(result.getContent().get(1).getDepartamento()).isEqualTo("CANELONES");
    }

    @Test
    void testContarViajesAgrupadoPorDestinoPageableFueraDeRangoTemporal() {
        Omnibus omnibus = crearOmnibus();
        Localidad origen = crearLocalidadConDepartamento("Origen", TipoDepartamento.SALTO);
        Localidad destino = crearLocalidadConDepartamento("Destino", TipoDepartamento.ARTIGAS);

        crearMovimiento(omnibus, now().minusDays(10), now().minusDays(9), TipoMovimientoOmnibus.VIAJE, origen, destino);

        Page<EstadisticaViajePorDepartamentoDto> result =
                movimientoOmnibusRepository.contarViajesAgrupadoPorDestinoPageable(
                        now().minusDays(5),
                        now().plusDays(5),
                        null,
                        "cantidadViajes",
                        true,
                        PageRequest.of(0, 10)
                );

        assertThat(result).isEmpty();
    }

    @Test
    void testContarViajesAgrupadoPorDestinoPageableTipoNoViaje() {
        Omnibus omnibus = crearOmnibus();
        Localidad origen = crearLocalidadConDepartamento("Origen", TipoDepartamento.SALTO);
        Localidad destino = crearLocalidadConDepartamento("Destino", TipoDepartamento.ARTIGAS);

        crearMovimiento(omnibus, now().minusDays(1), now(), TipoMovimientoOmnibus.MANTENIMIENTO, origen, destino);

        Page<EstadisticaViajePorDepartamentoDto> result =
                movimientoOmnibusRepository.contarViajesAgrupadoPorDestinoPageable(
                        now().minusDays(2),
                        now().plusDays(2),
                        null,
                        "cantidadViajes",
                        true,
                        PageRequest.of(0, 10)
                );

        assertThat(result).isEmpty();
    }

    @Test
    void testContarViajesAgrupadoPorOrigenPageableBasico() {
        Omnibus omnibus = crearOmnibus();
        Localidad origen = crearLocalidadConDepartamento("Orig", TipoDepartamento.SALTO);
        Localidad destino = crearLocalidadConDepartamento("Dest", TipoDepartamento.CANELONES);

        crearMovimiento(omnibus, now().minusDays(2), now().minusDays(1), TipoMovimientoOmnibus.VIAJE, origen, destino);
        crearMovimiento(omnibus, now().minusHours(3), now().plusHours(2), TipoMovimientoOmnibus.VIAJE, origen, destino);

        Page<EstadisticaViajePorDepartamentoDto> result =
                movimientoOmnibusRepository.contarViajesAgrupadoPorOrigenPageable(
                        now().minusDays(5),
                        now().plusDays(1),
                        null,
                        "cantidadViajes",
                        false,
                        PageRequest.of(0, 10)
                );

        assertThat(result).hasSize(1);
        EstadisticaViajePorDepartamentoDto dto = result.getContent().get(0);
        assertThat(dto.getDepartamento()).isEqualTo(TipoDepartamento.SALTO.name());
        assertThat(dto.getCantidadViajes()).isEqualTo(2L);
    }

    @Test
    void testContarViajesAgrupadoPorOrigenPageableConFiltroDeDestino() {
        Omnibus omnibus = crearOmnibus();

        Localidad origen = crearLocalidadConDepartamento("Orig", TipoDepartamento.SALTO);
        Localidad destinoA = crearLocalidadConDepartamento("DestA", TipoDepartamento.ARTIGAS);
        Localidad destinoB = crearLocalidadConDepartamento("DestB", TipoDepartamento.MALDONADO);

        crearMovimiento(omnibus, now().minusDays(1), now(), TipoMovimientoOmnibus.VIAJE, origen, destinoA);
        crearMovimiento(omnibus, now().minusDays(2), now().minusDays(1), TipoMovimientoOmnibus.VIAJE, origen, destinoB);

        Page<EstadisticaViajePorDepartamentoDto> result =
                movimientoOmnibusRepository.contarViajesAgrupadoPorOrigenPageable(
                        now().minusDays(5),
                        now().plusDays(1),
                        TipoDepartamento.ARTIGAS, 
                        "departamento",
                        true,
                        PageRequest.of(0, 10)
                );

        assertThat(result).hasSize(1);
        EstadisticaViajePorDepartamentoDto dto = result.getContent().get(0);
        assertThat(dto.getDepartamento()).isEqualTo("SALTO");
        assertThat(dto.getCantidadViajes()).isEqualTo(1L);
    }

    @Test
    void testContarViajesAgrupadoPorOrigenPageableSinResultados() {
        Page<EstadisticaViajePorDepartamentoDto> result =
                movimientoOmnibusRepository.contarViajesAgrupadoPorOrigenPageable(
                        now().minusDays(10),
                        now().minusDays(5),
                        TipoDepartamento.RIVERA,
                        "departamento",
                        true,
                        PageRequest.of(0, 10)
                );

        assertThat(result).isEmpty();
    }

    @Test
    void testContarViajesAgrupadoPorOrigenPageableOrdenPorNombre() {
        Omnibus omnibus = crearOmnibus();

        Localidad origenA = crearLocalidadConDepartamento("OrigA", TipoDepartamento.ARTIGAS);
        Localidad origenB = crearLocalidadConDepartamento("OrigB", TipoDepartamento.CANELONES);
        Localidad destino = crearLocalidadConDepartamento("Dest", TipoDepartamento.SALTO);

        crearMovimiento(omnibus, now().minusDays(2), now().minusDays(1), TipoMovimientoOmnibus.VIAJE, origenA, destino);
        crearMovimiento(omnibus, now().minusDays(1), now(), TipoMovimientoOmnibus.VIAJE, origenB, destino);

        Page<EstadisticaViajePorDepartamentoDto> result =
                movimientoOmnibusRepository.contarViajesAgrupadoPorOrigenPageable(
                        now().minusDays(5),
                        now().plusDays(1),
                        null,
                        "departamento",
                        true,
                        PageRequest.of(0, 10)
                );

        assertThat(result).hasSize(2);
        assertThat(result.getContent().get(0).getDepartamento()).isEqualTo("ARTIGAS");
        assertThat(result.getContent().get(1).getDepartamento()).isEqualTo("CANELONES");
    }

    @Test
    void testContarViajesAgrupadoPorOrigenPageableFueraDeRangoTemporal() {
        Omnibus omnibus = crearOmnibus();
        Localidad origen = crearLocalidadConDepartamento("Orig", TipoDepartamento.SALTO);
        Localidad destino = crearLocalidadConDepartamento("Dest", TipoDepartamento.ARTIGAS);

        crearMovimiento(omnibus, now().minusDays(10), now().minusDays(9), TipoMovimientoOmnibus.VIAJE, origen, destino);

        Page<EstadisticaViajePorDepartamentoDto> result =
                movimientoOmnibusRepository.contarViajesAgrupadoPorOrigenPageable(
                        now().minusDays(5),
                        now().plusDays(5),
                        null,
                        "cantidadViajes",
                        true,
                        PageRequest.of(0, 10)
                );

        assertThat(result).isEmpty();
    }

    @Test
    void testContarViajesAgrupadoPorOrigenPageableTipoNoViaje() {
        Omnibus omnibus = crearOmnibus();
        Localidad origen = crearLocalidadConDepartamento("Origen", TipoDepartamento.SALTO);
        Localidad destino = crearLocalidadConDepartamento("Destino", TipoDepartamento.ARTIGAS);

        crearMovimiento(omnibus, now().minusDays(1), now(), TipoMovimientoOmnibus.MANTENIMIENTO, origen, destino);

        Page<EstadisticaViajePorDepartamentoDto> result =
                movimientoOmnibusRepository.contarViajesAgrupadoPorOrigenPageable(
                        now().minusDays(2),
                        now().plusDays(2),
                        null,
                        "cantidadViajes",
                        true,
                        PageRequest.of(0, 10)
                );

        assertThat(result).isEmpty();
    }

    @Test
    void testContarViajesTotalesPageableResultadoUnico() {
        Omnibus omnibus = crearOmnibus();
        Localidad origen = crearLocalidadConDepartamento("Orig", TipoDepartamento.ARTIGAS);
        Localidad destino = crearLocalidadConDepartamento("Dest", TipoDepartamento.SALTO);

        crearMovimiento(omnibus, now().minusDays(1), now(), TipoMovimientoOmnibus.VIAJE, origen, destino);
        crearMovimiento(omnibus, now().minusDays(3), now().minusDays(2), TipoMovimientoOmnibus.VIAJE, origen, destino);

        Page<EstadisticaViajePorDepartamentoDto> result =
                movimientoOmnibusRepository.contarViajesTotalesPageable(
                        now().minusDays(5),
                        now().plusDays(1),
                        "cantidadViajes",
                        true,
                        PageRequest.of(0, 10)
                );

        assertThat(result).hasSize(1);
        EstadisticaViajePorDepartamentoDto dto = result.getContent().get(0);
        assertThat(dto.getDepartamento()).isEqualTo("TODOS");
        assertThat(dto.getCantidadViajes()).isEqualTo(2L);
    }

    @Test
    void testContarViajesTotalesPageableVacioPorRango() {
        Page<EstadisticaViajePorDepartamentoDto> result =
                movimientoOmnibusRepository.contarViajesTotalesPageable(
                        now().minusDays(10),
                        now().minusDays(8),
                        "cantidadViajes",
                        false,
                        PageRequest.of(0, 10)
                );

        assertThat(result).hasSize(1);
        EstadisticaViajePorDepartamentoDto dto = result.getContent().get(0);
        assertThat(dto.getDepartamento()).isEqualTo("TODOS");
        assertThat(dto.getCantidadViajes()).isEqualTo(0L);
    }

    @Test
    void testContarViajesTotalesPageableIgnoraTipoNoViaje() {
        Omnibus omnibus = crearOmnibus();
        Localidad origen = crearLocalidadConDepartamento("Orig", TipoDepartamento.ARTIGAS);
        Localidad destino = crearLocalidadConDepartamento("Dest", TipoDepartamento.SALTO);

        crearMovimiento(omnibus, now().minusDays(1), now(), TipoMovimientoOmnibus.MANTENIMIENTO, origen, destino);

        Page<EstadisticaViajePorDepartamentoDto> result =
                movimientoOmnibusRepository.contarViajesTotalesPageable(
                        now().minusDays(2),
                        now().plusDays(1),
                        "departamento",
                        true,
                        PageRequest.of(0, 10)
                );

        assertThat(result).hasSize(1);
        EstadisticaViajePorDepartamentoDto dto = result.getContent().get(0);
        assertThat(dto.getDepartamento()).isEqualTo("TODOS");
        assertThat(dto.getCantidadViajes()).isEqualTo(0L);
    }

    @Test
    void testContarViajesEntreDepartamentosBasico() {
        Omnibus omnibus = crearOmnibus();
        Localidad origen = crearLocalidadConDepartamento("Orig", TipoDepartamento.SALTO);
        Localidad destino = crearLocalidadConDepartamento("Dest", TipoDepartamento.CANELONES);

        crearMovimiento(omnibus, now().minusDays(1), now(), TipoMovimientoOmnibus.VIAJE, origen, destino);
        crearMovimiento(omnibus, now().plusHours(1), now().plusHours(2), TipoMovimientoOmnibus.VIAJE, origen, destino);

        long count = movimientoOmnibusRepository.contarViajesEntreDepartamentos(
                now().minusDays(2),
                now().plusDays(1),
                TipoDepartamento.SALTO,
                TipoDepartamento.CANELONES
        );

        assertThat(count).isEqualTo(2L);
    }

    @Test
    void testContarViajesEntreDepartamentosFueraDeRango() {
        Omnibus omnibus = crearOmnibus();
        Localidad origen = crearLocalidadConDepartamento("Orig", TipoDepartamento.SALTO);
        Localidad destino = crearLocalidadConDepartamento("Dest", TipoDepartamento.CANELONES);

        crearMovimiento(omnibus, now().minusDays(10), now().minusDays(9), TipoMovimientoOmnibus.VIAJE, origen, destino);

        long count = movimientoOmnibusRepository.contarViajesEntreDepartamentos(
                now().minusDays(5),
                now().minusDays(1),
                TipoDepartamento.SALTO,
                TipoDepartamento.CANELONES
        );

        assertThat(count).isZero();
    }

    @Test
    void testContarViajesEntreDepartamentosNoEsViaje() {
        Omnibus omnibus = crearOmnibus();
        Localidad origen = crearLocalidadConDepartamento("Orig", TipoDepartamento.SALTO);
        Localidad destino = crearLocalidadConDepartamento("Dest", TipoDepartamento.CANELONES);

        crearMovimiento(omnibus, now().minusDays(1), now(), TipoMovimientoOmnibus.MANTENIMIENTO, origen, destino);

        long count = movimientoOmnibusRepository.contarViajesEntreDepartamentos(
                now().minusDays(2),
                now().plusDays(1),
                TipoDepartamento.SALTO,
                TipoDepartamento.CANELONES
        );

        assertThat(count).isZero();
    }

    @Test
    void testContarViajesEntreDepartamentosDepartamentosDistintos() {
        Omnibus omnibus = crearOmnibus();
        Localidad origen = crearLocalidadConDepartamento("Orig", TipoDepartamento.ARTIGAS);
        Localidad destino = crearLocalidadConDepartamento("Dest", TipoDepartamento.MALDONADO);

        crearMovimiento(omnibus, now().minusDays(1), now(), TipoMovimientoOmnibus.VIAJE, origen, destino);

        long count = movimientoOmnibusRepository.contarViajesEntreDepartamentos(
                now().minusDays(2),
                now().plusDays(1),
                TipoDepartamento.SALTO,
                TipoDepartamento.CANELONES
        );

        assertThat(count).isZero();
    }

    @Test
    void testContarViajesAgrupadoPorDestinoOrdenadoBasico() {
        Omnibus omnibus = crearOmnibus();
        Localidad origen = crearLocalidadConDepartamento("Orig", TipoDepartamento.ARTIGAS);
        Localidad destino = crearLocalidadConDepartamento("Dest", TipoDepartamento.MALDONADO);

        crearMovimiento(omnibus, now().minusDays(1), now(), TipoMovimientoOmnibus.VIAJE, origen, destino);
        crearMovimiento(omnibus, now().plusHours(1), now().plusHours(2), TipoMovimientoOmnibus.VIAJE, origen, destino);

        List<EstadisticaViajePorDepartamentoDto> result =
                movimientoOmnibusRepository.contarViajesAgrupadoPorDestinoOrdenado(
                        now().minusDays(2),
                        now().plusDays(1),
                        null,
                        "cantidadViajes",
                        false
                );

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getDepartamento()).isEqualTo("MALDONADO");
        assertThat(result.get(0).getCantidadViajes()).isEqualTo(2L);
    }

    @Test
    void testContarViajesAgrupadoPorDestinoOrdenadoConFiltroDeOrigen() {
        Omnibus omnibus = crearOmnibus();
        Localidad origen1 = crearLocalidadConDepartamento("Orig1", TipoDepartamento.ARTIGAS);
        Localidad origen2 = crearLocalidadConDepartamento("Orig2", TipoDepartamento.CANELONES);
        Localidad destino = crearLocalidadConDepartamento("Dest", TipoDepartamento.SALTO);

        crearMovimiento(omnibus, now().minusDays(1), now(), TipoMovimientoOmnibus.VIAJE, origen1, destino);
        crearMovimiento(omnibus, now().minusDays(2), now().minusDays(1), TipoMovimientoOmnibus.VIAJE, origen2, destino);

        List<EstadisticaViajePorDepartamentoDto> result =
                movimientoOmnibusRepository.contarViajesAgrupadoPorDestinoOrdenado(
                        now().minusDays(5),
                        now().plusDays(1),
                        TipoDepartamento.ARTIGAS,
                        "cantidadViajes",
                        true
                );

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getDepartamento()).isEqualTo("SALTO");
        assertThat(result.get(0).getCantidadViajes()).isEqualTo(1L);
    }

    @Test
    void testContarViajesAgrupadoPorDestinoOrdenadoOrdenPorNombre() {
        Omnibus omnibus = crearOmnibus();
        Localidad origen = crearLocalidadConDepartamento("Origen", TipoDepartamento.RIVERA);
        Localidad destino1 = crearLocalidadConDepartamento("Dest1", TipoDepartamento.ARTIGAS);
        Localidad destino2 = crearLocalidadConDepartamento("Dest2", TipoDepartamento.CANELONES);

        crearMovimiento(omnibus, now().minusDays(2), now().minusDays(1), TipoMovimientoOmnibus.VIAJE, origen, destino2);
        crearMovimiento(omnibus, now().minusDays(1), now(), TipoMovimientoOmnibus.VIAJE, origen, destino1);

        List<EstadisticaViajePorDepartamentoDto> result =
                movimientoOmnibusRepository.contarViajesAgrupadoPorDestinoOrdenado(
                        now().minusDays(5),
                        now().plusDays(1),
                        null,
                        "departamento",
                        true
                );

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getDepartamento()).isEqualTo("ARTIGAS");
        assertThat(result.get(1).getDepartamento()).isEqualTo("CANELONES");
    }

    @Test
    void testContarViajesAgrupadoPorDestinoOrdenadoFueraDeRango() {
        Omnibus omnibus = crearOmnibus();
        Localidad origen = crearLocalidadConDepartamento("Orig", TipoDepartamento.FLORES);
        Localidad destino = crearLocalidadConDepartamento("Dest", TipoDepartamento.PAYSANDU);

        crearMovimiento(omnibus, now().minusDays(10), now().minusDays(9), TipoMovimientoOmnibus.VIAJE, origen, destino);

        List<EstadisticaViajePorDepartamentoDto> result =
                movimientoOmnibusRepository.contarViajesAgrupadoPorDestinoOrdenado(
                        now().minusDays(5),
                        now().plusDays(1),
                        null,
                        "cantidadViajes",
                        true
                );

        assertThat(result).isEmpty();
    }

    @Test
    void testContarViajesAgrupadoPorDestinoOrdenadoTipoNoViaje() {
        Omnibus omnibus = crearOmnibus();
        Localidad origen = crearLocalidadConDepartamento("Orig", TipoDepartamento.LAVALLEJA);
        Localidad destino = crearLocalidadConDepartamento("Dest", TipoDepartamento.ROCHA);

        crearMovimiento(omnibus, now().minusDays(1), now(), TipoMovimientoOmnibus.MANTENIMIENTO, origen, destino);

        List<EstadisticaViajePorDepartamentoDto> result =
                movimientoOmnibusRepository.contarViajesAgrupadoPorDestinoOrdenado(
                        now().minusDays(2),
                        now().plusDays(2),
                        null,
                        "cantidadViajes",
                        true
                );

        assertThat(result).isEmpty();
    }

    @Test
    void testContarViajesAgrupadoPorDestinoOrdenadoOrdenPorCantidadDesc() {
        Omnibus omnibus = crearOmnibus();
        Localidad origen = crearLocalidadConDepartamento("Orig", TipoDepartamento.MALDONADO);
        Localidad destino1 = crearLocalidadConDepartamento("Dest1", TipoDepartamento.ARTIGAS);
        Localidad destino2 = crearLocalidadConDepartamento("Dest2", TipoDepartamento.CANELONES);

        crearMovimiento(omnibus, now().minusDays(4), now().minusDays(3), TipoMovimientoOmnibus.VIAJE, origen, destino2);
        crearMovimiento(omnibus, now().minusDays(3), now().minusDays(2), TipoMovimientoOmnibus.VIAJE, origen, destino2);
        crearMovimiento(omnibus, now().minusDays(2), now().minusDays(1), TipoMovimientoOmnibus.VIAJE, origen, destino2);

        crearMovimiento(omnibus, now().minusDays(1), now(), TipoMovimientoOmnibus.VIAJE, origen, destino1);

        List<EstadisticaViajePorDepartamentoDto> result =
                movimientoOmnibusRepository.contarViajesAgrupadoPorDestinoOrdenado(
                        now().minusDays(5),
                        now().plusDays(1),
                        null,
                        "cantidadViajes",
                        false
                );

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getDepartamento()).isEqualTo("CANELONES");
        assertThat(result.get(0).getCantidadViajes()).isEqualTo(3L);
        assertThat(result.get(1).getDepartamento()).isEqualTo("ARTIGAS");
        assertThat(result.get(1).getCantidadViajes()).isEqualTo(1L);
    }

    @Test
    void testContarViajesAgrupadoPorOrigenOrdenadoBasico() {
        Omnibus omnibus = crearOmnibus();
        Localidad origen = crearLocalidadConDepartamento("Orig", TipoDepartamento.ARTIGAS);
        Localidad destino = crearLocalidadConDepartamento("Dest", TipoDepartamento.MALDONADO);

        crearMovimiento(omnibus, now().minusDays(1), now(), TipoMovimientoOmnibus.VIAJE, origen, destino);
        crearMovimiento(omnibus, now().plusHours(1), now().plusHours(2), TipoMovimientoOmnibus.VIAJE, origen, destino);

        List<EstadisticaViajePorDepartamentoDto> result =
                movimientoOmnibusRepository.contarViajesAgrupadoPorOrigenOrdenado(
                        now().minusDays(2),
                        now().plusDays(1),
                        null,
                        "cantidadViajes",
                        false
                );

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getDepartamento()).isEqualTo("ARTIGAS");
        assertThat(result.get(0).getCantidadViajes()).isEqualTo(2L);
    }

    @Test
    void testContarViajesAgrupadoPorOrigenOrdenadoConFiltroDeDestino() {
        Omnibus omnibus = crearOmnibus();
        Localidad destino1 = crearLocalidadConDepartamento("Dest1", TipoDepartamento.SALTO);
        Localidad destino2 = crearLocalidadConDepartamento("Dest2", TipoDepartamento.ROCHA);
        Localidad origen = crearLocalidadConDepartamento("Orig", TipoDepartamento.CANELONES);

        crearMovimiento(omnibus, now().minusDays(1), now(), TipoMovimientoOmnibus.VIAJE, origen, destino1);
        crearMovimiento(omnibus, now().minusDays(2), now().minusDays(1), TipoMovimientoOmnibus.VIAJE, origen, destino2);

        List<EstadisticaViajePorDepartamentoDto> result =
                movimientoOmnibusRepository.contarViajesAgrupadoPorOrigenOrdenado(
                        now().minusDays(5),
                        now().plusDays(1),
                        TipoDepartamento.SALTO,
                        "cantidadViajes",
                        true
                );

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getDepartamento()).isEqualTo("CANELONES");
        assertThat(result.get(0).getCantidadViajes()).isEqualTo(1L);
    }

    @Test
    void testContarViajesAgrupadoPorOrigenOrdenadoOrdenPorNombre() {
        Omnibus omnibus = crearOmnibus();
        Localidad destino = crearLocalidadConDepartamento("Dest", TipoDepartamento.ROCHA);
        Localidad origen1 = crearLocalidadConDepartamento("Orig1", TipoDepartamento.ARTIGAS);
        Localidad origen2 = crearLocalidadConDepartamento("Orig2", TipoDepartamento.CANELONES);

        crearMovimiento(omnibus, now().minusDays(2), now().minusDays(1), TipoMovimientoOmnibus.VIAJE, origen2, destino);
        crearMovimiento(omnibus, now().minusDays(1), now(), TipoMovimientoOmnibus.VIAJE, origen1, destino);

        List<EstadisticaViajePorDepartamentoDto> result =
                movimientoOmnibusRepository.contarViajesAgrupadoPorOrigenOrdenado(
                        now().minusDays(5),
                        now().plusDays(1),
                        null,
                        "departamento",
                        true
                );

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getDepartamento()).isEqualTo("ARTIGAS");
        assertThat(result.get(1).getDepartamento()).isEqualTo("CANELONES");
    }

    @Test
    void testContarViajesAgrupadoPorOrigenOrdenadoFueraDeRango() {
        Omnibus omnibus = crearOmnibus();
        Localidad origen = crearLocalidadConDepartamento("Orig", TipoDepartamento.FLORES);
        Localidad destino = crearLocalidadConDepartamento("Dest", TipoDepartamento.PAYSANDU);

        crearMovimiento(omnibus, now().minusDays(10), now().minusDays(9), TipoMovimientoOmnibus.VIAJE, origen, destino);

        List<EstadisticaViajePorDepartamentoDto> result =
                movimientoOmnibusRepository.contarViajesAgrupadoPorOrigenOrdenado(
                        now().minusDays(5),
                        now().plusDays(1),
                        null,
                        "cantidadViajes",
                        true
                );

        assertThat(result).isEmpty();
    }

    @Test
    void testContarViajesAgrupadoPorOrigenOrdenadoTipoNoViaje() {
        Omnibus omnibus = crearOmnibus();
        Localidad origen = crearLocalidadConDepartamento("Orig", TipoDepartamento.LAVALLEJA);
        Localidad destino = crearLocalidadConDepartamento("Dest", TipoDepartamento.ROCHA);

        crearMovimiento(omnibus, now().minusDays(1), now(), TipoMovimientoOmnibus.MANTENIMIENTO, origen, destino);

        List<EstadisticaViajePorDepartamentoDto> result =
                movimientoOmnibusRepository.contarViajesAgrupadoPorOrigenOrdenado(
                        now().minusDays(2),
                        now().plusDays(2),
                        null,
                        "cantidadViajes",
                        true
                );

        assertThat(result).isEmpty();
    }

    @Test
    void testContarViajesAgrupadoPorOrigenOrdenadoOrdenPorCantidadDesc() {
        Omnibus omnibus = crearOmnibus();
        Localidad destino = crearLocalidadConDepartamento("Dest", TipoDepartamento.CANELONES);
        Localidad origen1 = crearLocalidadConDepartamento("Orig1", TipoDepartamento.ARTIGAS);
        Localidad origen2 = crearLocalidadConDepartamento("Orig2", TipoDepartamento.SALTO);

        crearMovimiento(omnibus, now().minusDays(4), now().minusDays(3), TipoMovimientoOmnibus.VIAJE, origen2, destino);
        crearMovimiento(omnibus, now().minusDays(3), now().minusDays(2), TipoMovimientoOmnibus.VIAJE, origen2, destino);
        crearMovimiento(omnibus, now().minusDays(2), now().minusDays(1), TipoMovimientoOmnibus.VIAJE, origen2, destino);

        crearMovimiento(omnibus, now().minusDays(1), now(), TipoMovimientoOmnibus.VIAJE, origen1, destino);

        List<EstadisticaViajePorDepartamentoDto> result =
                movimientoOmnibusRepository.contarViajesAgrupadoPorOrigenOrdenado(
                        now().minusDays(5),
                        now().plusDays(1),
                        null,
                        "cantidadViajes",
                        false
                );

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getDepartamento()).isEqualTo("SALTO");
        assertThat(result.get(0).getCantidadViajes()).isEqualTo(3L);
        assertThat(result.get(1).getDepartamento()).isEqualTo("ARTIGAS");
        assertThat(result.get(1).getCantidadViajes()).isEqualTo(1L);
    }

    @Test
    void testContarViajesTotalesOrdenadoBasico() {
        Omnibus omnibus = crearOmnibus();
        Localidad origen = crearLocalidadConDepartamento("Orig", TipoDepartamento.ARTIGAS);
        Localidad destino = crearLocalidadConDepartamento("Dest", TipoDepartamento.MALDONADO);

        crearMovimiento(omnibus, now().minusDays(1), now(), TipoMovimientoOmnibus.VIAJE, origen, destino);
        crearMovimiento(omnibus, now().plusHours(1), now().plusHours(2), TipoMovimientoOmnibus.VIAJE, origen, destino);

        List<EstadisticaViajePorDepartamentoDto> result =
                movimientoOmnibusRepository.contarViajesTotalesOrdenado(
                        now().minusDays(2),
                        now().plusDays(1)
                );

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getDepartamento()).isEqualTo("TODOS");
        assertThat(result.get(0).getCantidadViajes()).isEqualTo(2L);
    }

    @Test
    void testContarViajesTotalesOrdenadoFueraDeRango() {
        Omnibus omnibus = crearOmnibus();
        Localidad origen = crearLocalidadConDepartamento("Orig", TipoDepartamento.FLORES);
        Localidad destino = crearLocalidadConDepartamento("Dest", TipoDepartamento.PAYSANDU);

        crearMovimiento(omnibus, now().minusDays(10), now().minusDays(9), TipoMovimientoOmnibus.VIAJE, origen, destino);

        List<EstadisticaViajePorDepartamentoDto> result =
                movimientoOmnibusRepository.contarViajesTotalesOrdenado(
                        now().minusDays(5),
                        now().plusDays(1)
                );

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getDepartamento()).isEqualTo("TODOS");
        assertThat(result.get(0).getCantidadViajes()).isEqualTo(0L);
    }

    @Test
    void testContarViajesTotalesOrdenadoConTipoNoViaje() {
        Omnibus omnibus = crearOmnibus();
        Localidad origen = crearLocalidadConDepartamento("Orig", TipoDepartamento.LAVALLEJA);
        Localidad destino = crearLocalidadConDepartamento("Dest", TipoDepartamento.ROCHA);

        crearMovimiento(omnibus, now().minusDays(1), now(), TipoMovimientoOmnibus.MANTENIMIENTO, origen, destino);

        List<EstadisticaViajePorDepartamentoDto> result =
                movimientoOmnibusRepository.contarViajesTotalesOrdenado(
                        now().minusDays(2),
                        now().plusDays(2)
                );

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getDepartamento()).isEqualTo("TODOS");
        assertThat(result.get(0).getCantidadViajes()).isEqualTo(0L);
    }

    @Test
    void testContarMantenimientosPorOmnibusPageableBasico() {
        Omnibus omnibus = crearOmnibus();
        Localidad loc = crearLocalidad("Dep");

        crearMovimiento(omnibus, now().minusDays(1), now(), TipoMovimientoOmnibus.MANTENIMIENTO, loc, loc);
        crearMovimiento(omnibus, now().plusHours(1), now().plusHours(2), TipoMovimientoOmnibus.MANTENIMIENTO, loc, loc);

        Page<EstadisticaOmnibusDto> result = movimientoOmnibusRepository.contarMantenimientosPorOmnibusPageable(
                now().minusDays(2),
                now().plusDays(1),
                "cantidad",
                false,
                PageRequest.of(0, 10)
        );

        assertThat(result).hasSize(1);
        EstadisticaOmnibusDto dto = result.getContent().get(0);
        assertThat(dto.getMatricula()).isEqualTo(omnibus.getMatricula());
        assertThat(dto.getCantidad()).isEqualTo(2L);
    }

    @Test
    void testContarMantenimientosPorOmnibusPageableOrdenPorMatriculaAsc() {
        Omnibus o1 = omnibusRepository.save(Omnibus.builder().matricula("AAA111").cantidadAsientos(10).activo(true).build());
        Omnibus o2 = omnibusRepository.save(Omnibus.builder().matricula("BBB222").cantidadAsientos(20).activo(true).build());
        Localidad l = crearLocalidad("Loc");

        crearMovimiento(o2, now(), now().plusHours(1), TipoMovimientoOmnibus.MANTENIMIENTO, l, l);
        crearMovimiento(o1, now().plusHours(2), now().plusHours(3), TipoMovimientoOmnibus.MANTENIMIENTO, l, l);

        Page<EstadisticaOmnibusDto> result = movimientoOmnibusRepository.contarMantenimientosPorOmnibusPageable(
                now().minusDays(1),
                now().plusDays(1),
                "matricula",
                true,
                PageRequest.of(0, 10)
        );

        assertThat(result).hasSize(2);
        assertThat(result.getContent().get(0).getMatricula()).isEqualTo("AAA111");
        assertThat(result.getContent().get(1).getMatricula()).isEqualTo("BBB222");
    }

    @Test
    void testContarMantenimientosPorOmnibusPageableSinResultados() {
        Page<EstadisticaOmnibusDto> result = movimientoOmnibusRepository.contarMantenimientosPorOmnibusPageable(
                now().minusDays(10),
                now().minusDays(8),
                "cantidad",
                true,
                PageRequest.of(0, 10)
        );

        assertThat(result).isEmpty();
    }

    @Test
    void testContarMantenimientosPorOmnibusPageableFiltraPorTipo() {
        Omnibus omnibus = crearOmnibus();
        Localidad loc = crearLocalidad("Lugar");

        crearMovimiento(omnibus, now().minusDays(1), now(), TipoMovimientoOmnibus.VIAJE, loc, loc);

        Page<EstadisticaOmnibusDto> result = movimientoOmnibusRepository.contarMantenimientosPorOmnibusPageable(
                now().minusDays(2),
                now().plusDays(1),
                "cantidad",
                true,
                PageRequest.of(0, 10)
        );

        assertThat(result).isEmpty();
    }

    @Test
    void testContarViajesPorOmnibusPageableBasico() {
        Omnibus omnibus = crearOmnibus();
        Localidad loc = crearLocalidad("Dep");

        crearMovimiento(omnibus, now().minusDays(1), now(), TipoMovimientoOmnibus.VIAJE, loc, loc);
        crearMovimiento(omnibus, now().plusHours(1), now().plusHours(2), TipoMovimientoOmnibus.VIAJE, loc, loc);

        Page<EstadisticaOmnibusDto> result = movimientoOmnibusRepository.contarViajesPorOmnibusPageable(
                now().minusDays(2),
                now().plusDays(1),
                "cantidad",
                false,
                PageRequest.of(0, 10)
        );

        assertThat(result).hasSize(1);
        EstadisticaOmnibusDto dto = result.getContent().get(0);
        assertThat(dto.getMatricula()).isEqualTo(omnibus.getMatricula());
        assertThat(dto.getCantidad()).isEqualTo(2L);
    }

    @Test
    void testContarViajesPorOmnibusPageableOrdenPorMatriculaAsc() {
        Omnibus o1 = omnibusRepository.save(Omnibus.builder().matricula("AAA111").cantidadAsientos(10).activo(true).build());
        Omnibus o2 = omnibusRepository.save(Omnibus.builder().matricula("BBB222").cantidadAsientos(20).activo(true).build());
        Localidad l = crearLocalidad("Loc");

        crearMovimiento(o2, now(), now().plusHours(1), TipoMovimientoOmnibus.VIAJE, l, l);
        crearMovimiento(o1, now().plusHours(2), now().plusHours(3), TipoMovimientoOmnibus.VIAJE, l, l);

        Page<EstadisticaOmnibusDto> result = movimientoOmnibusRepository.contarViajesPorOmnibusPageable(
                now().minusDays(1),
                now().plusDays(1),
                "matricula",
                true,
                PageRequest.of(0, 10)
        );

        assertThat(result).hasSize(2);
        assertThat(result.getContent().get(0).getMatricula()).isEqualTo("AAA111");
        assertThat(result.getContent().get(1).getMatricula()).isEqualTo("BBB222");
    }

    @Test
    void testContarViajesPorOmnibusPageableSinResultados() {
        Page<EstadisticaOmnibusDto> result = movimientoOmnibusRepository.contarViajesPorOmnibusPageable(
                now().minusDays(10),
                now().minusDays(8),
                "cantidad",
                true,
                PageRequest.of(0, 10)
        );

        assertThat(result).isEmpty();
    }

    @Test
    void testContarViajesPorOmnibusPageableFiltraPorTipo() {
        Omnibus omnibus = crearOmnibus();
        Localidad loc = crearLocalidad("Lugar");

        crearMovimiento(omnibus, now().minusDays(1), now(), TipoMovimientoOmnibus.MANTENIMIENTO, loc, loc);

        Page<EstadisticaOmnibusDto> result = movimientoOmnibusRepository.contarViajesPorOmnibusPageable(
                now().minusDays(2),
                now().plusDays(1),
                "cantidad",
                true,
                PageRequest.of(0, 10)
        );

        assertThat(result).isEmpty();
    }

    @Test
    void testContarViajesPorOmnibusOrdenadoBasico() {
        Omnibus omnibus = crearOmnibus();
        Localidad l = crearLocalidad("X");

        crearMovimiento(omnibus, now().minusHours(1), now().plusHours(1), TipoMovimientoOmnibus.VIAJE, l, l);
        crearMovimiento(omnibus, now().plusDays(1), now().plusDays(2), TipoMovimientoOmnibus.VIAJE, l, l);

        List<EstadisticaOmnibusDto> result = movimientoOmnibusRepository.contarViajesPorOmnibusOrdenado(
                now().minusDays(1),
                now().plusDays(3),
                "cantidad",
                false
        );

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getMatricula()).isEqualTo(omnibus.getMatricula());
        assertThat(result.get(0).getCantidad()).isEqualTo(2L);
    }

    @Test
    void testContarViajesPorOmnibusOrdenadoOrdenPorCantidadDesc() {
        Omnibus o1 = omnibusRepository.save(Omnibus.builder().matricula("BUS1").cantidadAsientos(30).activo(true).build());
        Omnibus o2 = omnibusRepository.save(Omnibus.builder().matricula("BUS2").cantidadAsientos(30).activo(true).build());
        Localidad l = crearLocalidad("Y");

        crearMovimiento(o1, now(), now().plusHours(1), TipoMovimientoOmnibus.VIAJE, l, l);
        crearMovimiento(o1, now().plusHours(2), now().plusHours(3), TipoMovimientoOmnibus.VIAJE, l, l);

        crearMovimiento(o2, now().plusHours(4), now().plusHours(5), TipoMovimientoOmnibus.VIAJE, l, l);

        List<EstadisticaOmnibusDto> result = movimientoOmnibusRepository.contarViajesPorOmnibusOrdenado(
                now().minusDays(1),
                now().plusDays(1),
                "cantidad",
                false
        );

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getMatricula()).isEqualTo("BUS1");
        assertThat(result.get(0).getCantidad()).isEqualTo(2L);
        assertThat(result.get(1).getMatricula()).isEqualTo("BUS2");
        assertThat(result.get(1).getCantidad()).isEqualTo(1L);
    }

    @Test
    void testContarViajesPorOmnibusOrdenadoOrdenPorMatriculaAsc() {
        Omnibus o1 = omnibusRepository.save(Omnibus.builder().matricula("AAA").cantidadAsientos(20).activo(true).build());
        Omnibus o2 = omnibusRepository.save(Omnibus.builder().matricula("ZZZ").cantidadAsientos(20).activo(true).build());
        Localidad l = crearLocalidad("Z");

        crearMovimiento(o2, now(), now().plusHours(1), TipoMovimientoOmnibus.VIAJE, l, l);
        crearMovimiento(o1, now().plusHours(1), now().plusHours(2), TipoMovimientoOmnibus.VIAJE, l, l);

        List<EstadisticaOmnibusDto> result = movimientoOmnibusRepository.contarViajesPorOmnibusOrdenado(
                now().minusDays(1),
                now().plusDays(1),
                "matricula",
                true
        );

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getMatricula()).isEqualTo("AAA");
        assertThat(result.get(1).getMatricula()).isEqualTo("ZZZ");
    }

    @Test
    void testContarViajesPorOmnibusOrdenadoSinResultados() {
        List<EstadisticaOmnibusDto> result = movimientoOmnibusRepository.contarViajesPorOmnibusOrdenado(
                now().minusDays(10),
                now().minusDays(5),
                "cantidad",
                true
        );

        assertThat(result).isEmpty();
    }

    @Test
    void testContarViajesPorOmnibusOrdenadoIgnoraMantenimientos() {
        Omnibus omnibus = crearOmnibus();
        Localidad l = crearLocalidad("Lugar");

        crearMovimiento(omnibus, now().minusDays(1), now(), TipoMovimientoOmnibus.MANTENIMIENTO, l, l);

        List<EstadisticaOmnibusDto> result = movimientoOmnibusRepository.contarViajesPorOmnibusOrdenado(
                now().minusDays(2),
                now().plusDays(1),
                "cantidad",
                true
        );

        assertThat(result).isEmpty();
    }

    @Test
    void testContarMantenimientosPorOmnibusOrdenadoBasico() {
        Omnibus omnibus = crearOmnibus();
        Localidad l = crearLocalidad("MVD");

        crearMovimiento(omnibus, now().minusHours(1), now().plusHours(1), TipoMovimientoOmnibus.MANTENIMIENTO, l, l);
        crearMovimiento(omnibus, now().plusDays(1), now().plusDays(2), TipoMovimientoOmnibus.MANTENIMIENTO, l, l);

        List<EstadisticaOmnibusDto> result = movimientoOmnibusRepository.contarMantenimientosPorOmnibusOrdenado(
                now().minusDays(1),
                now().plusDays(3),
                "cantidad",
                false
        );

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getMatricula()).isEqualTo(omnibus.getMatricula());
        assertThat(result.get(0).getCantidad()).isEqualTo(2L);
    }

    @Test
    void testContarMantenimientosPorOmnibusOrdenadoOrdenPorCantidadDesc() {
        Omnibus o1 = omnibusRepository.save(Omnibus.builder().matricula("BUS1").cantidadAsientos(30).activo(true).build());
        Omnibus o2 = omnibusRepository.save(Omnibus.builder().matricula("BUS2").cantidadAsientos(30).activo(true).build());
        Localidad l = crearLocalidad("Y");

        crearMovimiento(o1, now(), now().plusHours(1), TipoMovimientoOmnibus.MANTENIMIENTO, l, l);
        crearMovimiento(o1, now().plusHours(2), now().plusHours(3), TipoMovimientoOmnibus.MANTENIMIENTO, l, l);
        crearMovimiento(o2, now().plusHours(4), now().plusHours(5), TipoMovimientoOmnibus.MANTENIMIENTO, l, l);

        List<EstadisticaOmnibusDto> result = movimientoOmnibusRepository.contarMantenimientosPorOmnibusOrdenado(
                now().minusDays(1),
                now().plusDays(1),
                "cantidad",
                false
        );

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getMatricula()).isEqualTo("BUS1");
        assertThat(result.get(0).getCantidad()).isEqualTo(2L);
        assertThat(result.get(1).getMatricula()).isEqualTo("BUS2");
        assertThat(result.get(1).getCantidad()).isEqualTo(1L);
    }

    @Test
    void testContarMantenimientosPorOmnibusOrdenadoOrdenPorMatriculaAsc() {
        Omnibus o1 = omnibusRepository.save(Omnibus.builder().matricula("AAA").cantidadAsientos(20).activo(true).build());
        Omnibus o2 = omnibusRepository.save(Omnibus.builder().matricula("ZZZ").cantidadAsientos(20).activo(true).build());
        Localidad l = crearLocalidad("Z");

        crearMovimiento(o2, now(), now().plusHours(1), TipoMovimientoOmnibus.MANTENIMIENTO, l, l);
        crearMovimiento(o1, now().plusHours(1), now().plusHours(2), TipoMovimientoOmnibus.MANTENIMIENTO, l, l);

        List<EstadisticaOmnibusDto> result = movimientoOmnibusRepository.contarMantenimientosPorOmnibusOrdenado(
                now().minusDays(1),
                now().plusDays(1),
                "matricula",
                true
        );

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getMatricula()).isEqualTo("AAA");
        assertThat(result.get(1).getMatricula()).isEqualTo("ZZZ");
    }

    @Test
    void testContarMantenimientosPorOmnibusOrdenadoSinResultados() {
        List<EstadisticaOmnibusDto> result = movimientoOmnibusRepository.contarMantenimientosPorOmnibusOrdenado(
                now().minusDays(10),
                now().minusDays(5),
                "cantidad",
                true
        );

        assertThat(result).isEmpty();
    }

    @Test
    void testContarMantenimientosPorOmnibusOrdenadoIgnoraViajes() {
        Omnibus omnibus = crearOmnibus();
        Localidad l = crearLocalidad("Lugar");

        crearMovimiento(omnibus, now().minusDays(1), now(), TipoMovimientoOmnibus.VIAJE, l, l);

        List<EstadisticaOmnibusDto> result = movimientoOmnibusRepository.contarMantenimientosPorOmnibusOrdenado(
                now().minusDays(2),
                now().plusDays(1),
                "cantidad",
                true
        );

        assertThat(result).isEmpty();
    }
}