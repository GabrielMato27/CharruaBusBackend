package proyecto2025.charruabus.Repository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.annotation.DirtiesContext;
import proyecto2025.charruabus.Model.*;
import proyecto2025.charruabus.Type.TipoDepartamento;
import proyecto2025.charruabus.Type.TipoMovimientoOmnibus;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static java.time.LocalDateTime.now;
import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_CLASS)
class ParadaRepositoryTest {

    @Autowired
    private ParadaRepository paradaRepository;

    @Autowired
    private ViajeRepository viajeRepository;

    @Autowired
    private OmnibusRepository omnibusRepository;

    @Autowired
    private LocalidadRepository localidadRepository;

    @Autowired
    private MovimientoOmnibusRepository movimientoOmnibusRepository;

    private Viaje crearViajeConParadas(List<Localidad> localidades) {
        Omnibus omnibus = omnibusRepository.save(
                Omnibus.builder()
                        .matricula("ABC123-" + UUID.randomUUID())
                        .cantidadAsientos(50)
                        .activo(true)
                        .build()
        );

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
                        .precio(BigDecimal.valueOf(1500))
                        .cantidadPasajesVendibles(50)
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

    private Localidad crearLocalidadConDepartamento(String nombre, TipoDepartamento depto) {
        return localidadRepository.save(Localidad.builder()
                .nombre(nombre)
                .departamento(depto)
                .build());
    }

    @Test
    void testFindParadasDeViajesFuturos() {
        Localidad loc1 = crearLocalidadConDepartamento("Loc1", TipoDepartamento.CANELONES);
        Localidad loc2 = crearLocalidadConDepartamento("Loc2", TipoDepartamento.MONTEVIDEO);
        Localidad loc3 = crearLocalidadConDepartamento("Loc3", TipoDepartamento.LAVALLEJA);

        crearViajeConParadas(List.of(loc1, loc2, loc3));

        List<Parada> result = paradaRepository.findParadasDeViajesFuturos();

        assertThat(result).isNotEmpty();
        assertThat(result).extracting(p -> p.getLocalidad().getNombre())
                .containsExactlyInAnyOrder("Loc1", "Loc2", "Loc3");
    }

    @Test
    void testFindParadasDeViajesFuturosNoIncluyeViajesPasados() {
        Localidad loc1 = crearLocalidadConDepartamento("LocPasado1", TipoDepartamento.SALTO);
        Localidad loc2 = crearLocalidadConDepartamento("LocPasado2", TipoDepartamento.ARTIGAS);

        Viaje viajePasado = crearViajeConParadas(List.of(loc1, loc2));
        viajePasado.setFechaHoraSalida(now().minusDays(1));
        viajeRepository.save(viajePasado);

        List<Parada> result = paradaRepository.findParadasDeViajesFuturos();

        assertThat(result).doesNotContainAnyElementsOf(viajePasado.getParadas());
    }

    @Test
    void testFindDestinosPosterioresPorOrigen() {
        Localidad loc1 = crearLocalidadConDepartamento("Orig", TipoDepartamento.TACUAREMBO);
        Localidad loc2 = crearLocalidadConDepartamento("Inter", TipoDepartamento.RIVERA);
        Localidad loc3 = crearLocalidadConDepartamento("Dest", TipoDepartamento.ROCHA);

        Viaje viaje = crearViajeConParadas(List.of(loc1, loc2, loc3));

        List<Parada> result = paradaRepository.findDestinosPosterioresPorOrigen(loc1.getId());

        assertThat(result).hasSize(2);
        assertThat(result).extracting(p -> p.getLocalidad().getNombre())
                .containsExactlyInAnyOrder("Inter", "Dest");
    }

    @Test
    void testFindDestinosPosterioresPorOrigenOrigenEsIntermedia() {
        Localidad loc1 = crearLocalidadConDepartamento("A", TipoDepartamento.SORIANO);
        Localidad loc2 = crearLocalidadConDepartamento("B", TipoDepartamento.PAYSANDU);
        Localidad loc3 = crearLocalidadConDepartamento("C", TipoDepartamento.RIO_NEGRO);

        Viaje viaje = crearViajeConParadas(List.of(loc1, loc2, loc3));

        List<Parada> result = paradaRepository.findDestinosPosterioresPorOrigen(loc2.getId());

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getLocalidad().getNombre()).isEqualTo("C");
    }

    @Test
    void testFindDestinosPosterioresPorOrigenUltimaParadaNoDevuelveNada() {
        Localidad loc1 = crearLocalidadConDepartamento("Start", TipoDepartamento.FLORES);
        Localidad loc2 = crearLocalidadConDepartamento("Mid", TipoDepartamento.CERRO_LARGO);
        Localidad loc3 = crearLocalidadConDepartamento("End", TipoDepartamento.DURAZNO);

        Viaje viaje = crearViajeConParadas(List.of(loc1, loc2, loc3));

        List<Parada> result = paradaRepository.findDestinosPosterioresPorOrigen(loc3.getId());

        assertThat(result).isEmpty();
    }

}
