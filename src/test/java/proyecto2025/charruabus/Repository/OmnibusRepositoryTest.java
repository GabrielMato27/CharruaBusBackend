package proyecto2025.charruabus.Repository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.annotation.DirtiesContext;
import proyecto2025.charruabus.Model.Asiento;
import proyecto2025.charruabus.Model.Localidad;
import proyecto2025.charruabus.Model.MovimientoOmnibus;
import proyecto2025.charruabus.Model.Omnibus;
import proyecto2025.charruabus.Type.TipoDepartamento;
import proyecto2025.charruabus.Type.TipoMovimientoOmnibus;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_CLASS)
class OmnibusRepositoryTest {

    @Autowired
    private MovimientoOmnibusRepository movimientoOmnibusRepository;

    @Autowired
    private OmnibusRepository omnibusRepository;

    @Autowired
    private LocalidadRepository localidadRepository;

    @Autowired
    private AsientoRepository asientoRepository;

    private Omnibus crearOmnibus(String matricula, boolean activo, int cantidadAsientos) {
        Omnibus omnibus = Omnibus.builder()
                .matricula(matricula)
                .activo(activo)
                .cantidadAsientos(cantidadAsientos)
                .build();

        omnibus = omnibusRepository.save(omnibus);

        List<Asiento> asientos = new ArrayList<>();
        for (int i = 1; i <= cantidadAsientos; i++) {
            Asiento asiento = asientoRepository.save(Asiento.builder()
                    .numero(i)
                    .omnibus(omnibus)
                    .build());
            asientos.add(asiento);
        }

        omnibus.setAsientos(asientos);

        return omnibus;
    }


    private Localidad crearLocalidad(String nombre) {
        return localidadRepository.save(Localidad.builder()
                .nombre(nombre)
                .departamento(TipoDepartamento.MONTEVIDEO)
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
    void testFindByIdAndActivoTrueExisteYActivo() {
        Omnibus omnibus = crearOmnibus("TST-" + UUID.randomUUID(), true, 20);

        Optional<Omnibus> result = omnibusRepository.findByIdAndActivoTrue(omnibus.getId());

        assertThat(result).isPresent();
        assertThat(result.get().getId()).isEqualTo(omnibus.getId());
        assertThat(result.get().isActivo()).isTrue();
    }

    @Test
    void testFindByIdAndActivoTrueExistePeroNoActivo() {
        Omnibus omnibus = crearOmnibus("TST-" + UUID.randomUUID(), false, 20);

        Optional<Omnibus> result = omnibusRepository.findByIdAndActivoTrue(omnibus.getId());

        assertThat(result).isEmpty();
    }

    @Test
    void testFindByIdAndActivoTrueNoExiste() {
        Optional<Omnibus> result = omnibusRepository.findByIdAndActivoTrue(-999L);

        assertThat(result).isEmpty();
    }

    @Test
    void testExistsByMatriculaExiste() {
        String matricula = "BUS-123";
        crearOmnibus(matricula, true, 20);

        boolean existe = omnibusRepository.existsByMatricula(matricula);

        assertThat(existe).isTrue();
    }

    @Test
    void testExistsByMatriculaNoExiste() {
        boolean existe = omnibusRepository.existsByMatricula("NO-EXISTE");

        assertThat(existe).isFalse();
    }

    @Test
    void testFindDisponiblesCumpleCondiciones() {
        Omnibus omnibus = crearOmnibus("MAT-001", true, 45);
        Localidad origen = crearLocalidad("OrigX");
        Localidad destino = crearLocalidad("DestX");

        LocalDateTime fechaFin = now().minusMinutes(30);
        crearMovimiento(omnibus, now().minusHours(1), fechaFin, TipoMovimientoOmnibus.VIAJE, origen, destino);

        LocalDateTime salida = now();
        LocalDateTime llegada = now().plusHours(2);

        Page<Omnibus> result = omnibusRepository.findDisponibles(
                destino.getId(),
                salida,
                llegada,
                List.of(TipoMovimientoOmnibus.VIAJE),
                40,
                PageRequest.of(0, 10)
        );

        assertThat(result).hasSize(1);
        assertThat(result.getContent().get(0).getId()).isEqualTo(omnibus.getId());
    }

    @Test
    void testFindDisponiblesOmnibusConMovimientoSuperpuesto() {
        Omnibus omnibus = crearOmnibus("MAT-002", true, 50);
        Localidad origen = crearLocalidad("OrigY");
        Localidad destino = crearLocalidad("DestY");

        crearMovimiento(omnibus, now().plusMinutes(10), now().plusHours(3),
                TipoMovimientoOmnibus.VIAJE, origen, destino);

        Page<Omnibus> result = omnibusRepository.findDisponibles(
                origen.getId(),
                now(),
                now().plusHours(2),
                List.of(TipoMovimientoOmnibus.VIAJE),
                30,
                PageRequest.of(0, 10)
        );

        assertThat(result).isEmpty();
    }

    @Test
    void testFindDisponiblesNoCumpleMinAsientos() {
        Omnibus omnibus = crearOmnibus("MAT-003", true, 20);
        Localidad origen = crearLocalidad("OrigZ");
        Localidad destino = crearLocalidad("DestZ");

        crearMovimiento(omnibus, now().minusHours(2), now().minusMinutes(10),
                TipoMovimientoOmnibus.VIAJE, origen, destino);

        Page<Omnibus> result = omnibusRepository.findDisponibles(
                origen.getId(),
                now(),
                now().plusHours(1),
                List.of(TipoMovimientoOmnibus.VIAJE),
                40,
                PageRequest.of(0, 10)
        );

        assertThat(result).isEmpty();
    }

    @Test
    void testFindDisponiblesOmnibusEnOtraLocalidad() {
        Omnibus omnibus = crearOmnibus("OTRO-001", true, 50);
        Localidad origenEsperado = crearLocalidad("OrigenEsperado");
        Localidad otroOrigen = crearLocalidad("OtroOrigen");
        Localidad destino = crearLocalidad("Destino");

        crearMovimiento(omnibus, now().minusHours(2), now().minusHours(1), TipoMovimientoOmnibus.VIAJE, otroOrigen, destino);

        Page<Omnibus> result = omnibusRepository.findDisponibles(
                origenEsperado.getId(), now(), now().plusHours(1),
                List.of(TipoMovimientoOmnibus.VIAJE), 40, PageRequest.of(0, 10)
        );

        assertThat(result).isEmpty();
    }

    @Test
    void testFindDisponiblesOmnibusInactivo() {
        Omnibus omnibus = crearOmnibus("BUS-INACTIVO", false, 50);
        Localidad origen = crearLocalidad("Origen");
        Localidad destino = crearLocalidad("Destino");

        crearMovimiento(omnibus, now().minusHours(2), now().minusMinutes(1),
                TipoMovimientoOmnibus.VIAJE, origen, destino);

        Page<Omnibus> result = omnibusRepository.findDisponibles(
                origen.getId(), now(), now().plusHours(1),
                List.of(TipoMovimientoOmnibus.VIAJE), 40, PageRequest.of(0, 10)
        );

        assertThat(result).isEmpty();
    }

    @Test
    void testFiltrarOmnibusConFechasMatriculaParcialYCantidadAsientosYActivo() {
        Omnibus omnibus = crearOmnibus("MAT-001", true, 45);
        Localidad origen = crearLocalidad("Orig1");
        Localidad destino = crearLocalidad("Dest1");

        crearMovimiento(omnibus, now().minusHours(2), now().minusHours(1), TipoMovimientoOmnibus.VIAJE, origen, destino);

        Page<Omnibus> result = omnibusRepository.filtrarOmnibusConFechas(
                "MAT",
                40,
                50,
                true,
                destino.getId(),
                now(),
                now().plusHours(2),
                List.of(TipoMovimientoOmnibus.VIAJE),
                PageRequest.of(0, 10)
        );

        assertThat(result).hasSize(1);
        assertThat(result.getContent().get(0).getMatricula()).isEqualTo("MAT-001");
    }

    @Test
    void testFiltrarOmnibusConFechasConSolapamientoDebeExcluir() {
        Omnibus omnibus = crearOmnibus("MAT-002", true, 50);
        Localidad origen = crearLocalidad("Orig2");
        Localidad destino = crearLocalidad("Dest2");

        crearMovimiento(omnibus, now().minusHours(1), now().plusHours(1), TipoMovimientoOmnibus.VIAJE, origen, destino);

        Page<Omnibus> result = omnibusRepository.filtrarOmnibusConFechas(
                "MAT",
                40,
                60,
                true,
                destino.getId(),
                now(),
                now().plusHours(2),
                List.of(TipoMovimientoOmnibus.VIAJE),
                PageRequest.of(0, 10)
        );

        assertThat(result).isEmpty();
    }

    @Test
    void testFiltrarOmnibusConFechasFueraDeLocalidad() {
        Omnibus omnibus = crearOmnibus("MAT-003", true, 60);
        Localidad origen = crearLocalidad("Orig3");
        Localidad destino = crearLocalidad("Dest3");

        crearMovimiento(omnibus, now().minusHours(2), now().minusHours(1), TipoMovimientoOmnibus.VIAJE, origen, destino);

        Localidad otraLocalidad = crearLocalidad("OtraLocalidad");

        Page<Omnibus> result = omnibusRepository.filtrarOmnibusConFechas(
                "MAT",
                50,
                70,
                true,
                otraLocalidad.getId(),
                now(),
                now().plusHours(2),
                List.of(TipoMovimientoOmnibus.VIAJE),
                PageRequest.of(0, 10)
        );

        assertThat(result).isEmpty();
    }

    @Test
    void testFiltrarOmnibusConFechasFiltrarPorActivoFalse() {
        Omnibus omnibus = crearOmnibus("MAT-004", false, 40);
        Localidad origen = crearLocalidad("Orig4");
        Localidad destino = crearLocalidad("Dest4");

        crearMovimiento(omnibus, now().minusHours(3), now().minusHours(2), TipoMovimientoOmnibus.VIAJE, origen, destino);

        Page<Omnibus> result = omnibusRepository.filtrarOmnibusConFechas(
                "MAT",
                30,
                50,
                false,
                destino.getId(),
                now(),
                now().plusHours(1),
                List.of(TipoMovimientoOmnibus.VIAJE),
                PageRequest.of(0, 10)
        );

        assertThat(result).isEmpty();
    }

    @Test
    void testFiltrarOmnibusConFechasSinFiltroMatriculaYLocalidad() {
        Omnibus omnibus = crearOmnibus("XBUS", true, 55);
        Localidad origen = crearLocalidad("Orig5");
        Localidad destino = crearLocalidad("Dest5");

        crearMovimiento(omnibus, now().minusHours(4), now().minusHours(3), TipoMovimientoOmnibus.VIAJE, origen, destino);

        Page<Omnibus> result = omnibusRepository.filtrarOmnibusConFechas(
                null,
                50,
                60,
                true,
                null,
                now(),
                now().plusHours(1),
                List.of(TipoMovimientoOmnibus.VIAJE),
                PageRequest.of(0, 10)
        );

        assertThat(result).hasSize(1);
        assertThat(result.getContent().get(0).getMatricula()).isEqualTo("XBUS");
    }

    @Test
    void testFiltrarOmnibusConFechasPorMatriculaParcial() {
        Omnibus omnibus = crearOmnibus("OMNI-999", true, 60);
        Localidad origen = crearLocalidad("OrigZ");
        Localidad destino = crearLocalidad("DestZ");

        crearMovimiento(omnibus, now().minusHours(2), now().minusMinutes(1), TipoMovimientoOmnibus.VIAJE, origen, destino);

        Page<Omnibus> result = omnibusRepository.filtrarOmnibusConFechas(
                "OMNI", 50, 70, true,
                destino.getId(), now(), now().plusHours(1),
                List.of(TipoMovimientoOmnibus.VIAJE),
                PageRequest.of(0, 10)
        );

        assertThat(result).hasSize(1);
        assertThat(result.getContent().get(0).getMatricula()).contains("OMNI");
    }

    @Test
    void testFiltrarOmnibusConFechasFueraDeRangoCantidadAsientos() {
        crearOmnibus("BUS-004", true, 20);

        Page<Omnibus> result = omnibusRepository.filtrarOmnibusConFechas(
                null, 30, 60, true,
                null, now(), now().plusHours(1),
                List.of(TipoMovimientoOmnibus.VIAJE),
                PageRequest.of(0, 10)
        );

        assertThat(result).isEmpty();
    }

    @Test
    void testFiltrarOmnibusConFechasSinFiltrosOpcionales() {
        Omnibus o1 = crearOmnibus("BUS-101", true, 40);
        Omnibus o2 = crearOmnibus("BUS-102", true, 55);
        Omnibus o3 = crearOmnibus("BUS-103", true, 60);

        Localidad origen = crearLocalidad("OrigGeneral");
        Localidad destino = crearLocalidad("DestGeneral");

        crearMovimiento(o1, now().minusHours(3), now().minusHours(1), TipoMovimientoOmnibus.VIAJE, origen, destino);
        crearMovimiento(o2, now().minusDays(1), now().minusHours(5), TipoMovimientoOmnibus.VIAJE, origen, destino);
        crearMovimiento(o3, now().minusMinutes(90), now().minusMinutes(10), TipoMovimientoOmnibus.VIAJE, origen, destino);

        Page<Omnibus> result = omnibusRepository.filtrarOmnibusConFechas(
                null,
                30,
                70,
                null,
                null,
                now(), now().plusHours(2),
                List.of(TipoMovimientoOmnibus.VIAJE),
                PageRequest.of(0, 10)
        );

        assertThat(result).hasSize(3);
        assertThat(result.getContent()).extracting(Omnibus::getMatricula)
                .containsExactlyInAnyOrder("BUS-101", "BUS-102", "BUS-103");
    }

    @Test
    void testFiltrarOmnibusSinFechasSinFiltros() {
        crearOmnibus("OMNI-01", true, 45);
        crearOmnibus("OMNI-02", true, 55);
        crearOmnibus("OMNI-03", false, 60);

        Page<Omnibus> result = omnibusRepository.filtrarOmnibusSinFechas(
                null,
                40,
                60,
                null,
                PageRequest.of(0, 10)
        );

        assertThat(result).hasSize(3);
    }

    @Test
    void testFiltrarOmnibusSinFechasFiltroActivoTrue() {
        crearOmnibus("OMNI-A1", true, 50);
        crearOmnibus("OMNI-A2", false, 52);

        Page<Omnibus> result = omnibusRepository.filtrarOmnibusSinFechas(
                null,
                40,
                60,
                true,
                PageRequest.of(0, 10)
        );

        assertThat(result).hasSize(1);
        assertThat(result.getContent().get(0).isActivo()).isTrue();
    }

    @Test
    void testFiltrarOmnibusSinFechasFiltroMatriculaParcial() {
        crearOmnibus("ABC-999", true, 50);
        crearOmnibus("XYZ-111", true, 52);

        Page<Omnibus> result = omnibusRepository.filtrarOmnibusSinFechas(
                "abc",
                40,
                60,
                null,
                PageRequest.of(0, 10)
        );

        assertThat(result).hasSize(1);
        assertThat(result.getContent().get(0).getMatricula()).contains("ABC");
    }

    @Test
    void testFiltrarOmnibusSinFechasFiltroCantidadAsientos() {
        crearOmnibus("BUS-01", true, 35);
        crearOmnibus("BUS-02", true, 45);
        crearOmnibus("BUS-03", true, 60);
        crearOmnibus("BUS-04", true, 70);

        Page<Omnibus> result = omnibusRepository.filtrarOmnibusSinFechas(
                null,
                40,
                60,
                null,
                PageRequest.of(0, 10)
        );

        assertThat(result).hasSize(2);
        assertThat(result).extracting("matricula")
                .containsExactlyInAnyOrder("BUS-02", "BUS-03");
    }

    @Test
    void testFindByIdFetchAsientosOmnibusConAsientos() {
        Omnibus omnibus = crearOmnibus("MAT-FETCH", true, 3);

        Optional<Omnibus> result = omnibusRepository.findByIdFetchAsientos(omnibus.getId());

        assertThat(result).isPresent();
        Omnibus encontrado = result.get();
        assertThat(encontrado.getAsientos()).hasSize(3);
    }

    @Test
    void testFindByIdFetchAsientosOmnibusInexistente() {
        Optional<Omnibus> result = omnibusRepository.findByIdFetchAsientos(999L);

        assertThat(result).isEmpty();
    }
}
