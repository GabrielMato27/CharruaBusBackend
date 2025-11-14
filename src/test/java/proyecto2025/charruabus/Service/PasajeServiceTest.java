package proyecto2025.charruabus.Service;

import com.stripe.exception.ApiConnectionException;
import com.stripe.model.Refund;
import com.stripe.param.RefundCreateParams;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import proyecto2025.charruabus.Dto.Estadisticas.EstadisticaPasajeDto;
import proyecto2025.charruabus.Dto.Pasaje.FiltroBusquedaPasajeDto;
import proyecto2025.charruabus.Dto.Pasaje.FiltroPasajeViajeDto;
import proyecto2025.charruabus.Dto.Pasaje.PasajeDto;
import proyecto2025.charruabus.Exception.BusinessException;
import proyecto2025.charruabus.Exception.InternalServerErrorException;
import proyecto2025.charruabus.Model.*;
import proyecto2025.charruabus.Publisher.NotificacionPublisher;
import proyecto2025.charruabus.Repository.*;
import proyecto2025.charruabus.Type.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.offset;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PasajeServiceTest {

    @Mock
    private PasajeRepository pasajeRepository;

    @Mock
    private CompraRepository compraRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private PdfService pdfService;

    @Mock
    private NotificacionService notificacionService;

    @Mock
    private ConfiguracionSistemaService configuracionSistemaService;

    @Mock
    private ViajeRepository viajeRepository;

    @Mock
    private ViajeAsientoRepository viajeAsientoRepository;

    @Mock
    private NotificacionUsuarioService notificacionUsuarioService;

    @Mock
    private NotificacionPublisher notificacionPublisher;

    @InjectMocks
    private PasajeService service;

    private Usuario cliente;
    private Usuario administrador;
    private Compra compra;
    private Pasaje pasaje;
    private Pasaje pasaje2;
    private ViajeAsiento viajeAsiento;
    private ViajeAsiento viajeAsiento2;

    @BeforeEach
    void setup() {
        cliente = Cliente.builder()
                .id(42L)
                .email("cli@ejemplo.com")
                .rol(TipoRol.CLIENTE)
                .build();
        administrador = Administrador.builder()
                .id(43L)
                .email("adm@ejemplo.com")
                .rol(TipoRol.ADMIN)
                .build();
        compra = Compra.builder()
                .id(99L)
                .cliente((Cliente) cliente)
                .estado(TipoEstadoCompra.COMPLETADA)
                .pasajes(new ArrayList<>())
                .estado(TipoEstadoCompra.COMPLETADA)
                .paymentIntentId("pi_12345")
                .precioActual(BigDecimal.valueOf(100))
                .precioOriginal(BigDecimal.valueOf(100))
                .build();

        Viaje viaje = new Viaje();
        viaje.setFechaHoraSalida(LocalDateTime.now().plusHours(48));
        viaje.setVentaDisponible(true);

        viajeAsiento = new ViajeAsiento();
        viajeAsiento.setEstado(TipoEstadoAsiento.RESERVADO);
        viajeAsiento.setViaje(viaje);

        viajeAsiento2 = new ViajeAsiento();
        viajeAsiento2.setEstado(TipoEstadoAsiento.RESERVADO);
        viajeAsiento2.setViaje(viaje);

        Parada origen = new Parada();
        origen.setLocalidad(new Localidad(1L, "Rivera", TipoDepartamento.RIVERA));
        origen.setHoraProgramada(viaje.getFechaHoraSalida());

        Parada destino = new Parada();
        destino.setLocalidad(new Localidad(2L, "Canelones", TipoDepartamento.CANELONES));
        destino.setHoraProgramada(viaje.getFechaHoraSalida().plusHours(2));

        pasaje = Pasaje.builder()
                .id(123L)
                .estadoPasaje(TipoEstadoPasaje.CONFIRMADO)
                .compra(compra)
                .viajeAsiento(viajeAsiento)
                .subtotal(BigDecimal.valueOf(100))
                .paradaOrigen(origen)
                .paradaDestino(destino)
                .build();

        pasaje2 = Pasaje.builder()
                .id(124L)
                .estadoPasaje(TipoEstadoPasaje.CONFIRMADO)
                .compra(compra)
                .viajeAsiento(viajeAsiento2)
                .subtotal(BigDecimal.valueOf(100))
                .build();
        compra.setPasajes(List.of(pasaje, pasaje2));
    }

    @Test
    void testGenerarPasajePdf() throws Exception {
        when(pasajeRepository.findById(123L)).thenReturn(Optional.of(pasaje));
        when(usuarioRepository.findByEmail("cli@ejemplo.com"))
                .thenReturn(Optional.of(cliente));
        when(compraRepository.findById(99L)).thenReturn(Optional.of(compra));

        byte[] contenido = new byte[]{0x00, 0x01, 0x02};
        when(pdfService.generarPdfPasaje(compra, pasaje)).thenReturn(contenido);

        byte[] resultado = service.generarPasajePdf(123L, "cli@ejemplo.com");
        assertArrayEquals(contenido, resultado);

        verify(pdfService).generarPdfPasaje(compra, pasaje);
    }

    @Test
    void testGenerarPasajePdfNoEncontrado() {
        when(pasajeRepository.findById(anyLong())).thenReturn(Optional.empty());
        EntityNotFoundException ex = assertThrows(
                EntityNotFoundException.class,
                () -> service.generarPasajePdf(1L, "cualquiera")
        );
        assertTrue(ex.getMessage().contains("Pasaje no encontrado"));
    }

    @Test
    void testGenerarPasajePdfAccesoDenegado() {
        compra.setCliente(Cliente.builder().id(50L).email("otro@ejemplo.com").rol(TipoRol.CLIENTE).build());
        when(pasajeRepository.findById(123L)).thenReturn(Optional.of(pasaje));
        when(usuarioRepository.findByEmail("cli@ejemplo.com")).thenReturn(Optional.of(cliente));

        AccessDeniedException ex = assertThrows(AccessDeniedException.class,
                () -> service.generarPasajePdf(123L, "cli@ejemplo.com"));

        assertTrue(ex.getMessage().contains("No autorizado"));
    }

    @Test
    void testGenerarPasajePdfEstadoNoConfirmado() {
        pasaje.setEstadoPasaje(TipoEstadoPasaje.PENDIENTE);
        when(pasajeRepository.findById(123L)).thenReturn(Optional.of(pasaje));
        when(usuarioRepository.findByEmail("cli@ejemplo.com")).thenReturn(Optional.of(cliente));

        BusinessException ex = assertThrows(
                BusinessException.class,
                () -> service.generarPasajePdf(123L, "cli@ejemplo.com")
        );
        assertTrue(ex.getMessage().contains("No se puede generar el PDF del pasaje porque el estado del pasaje es PENDIENTE"));
    }

    @Test
    void testGenerarPasajePdfCompraInvalida() {
        compra.setEstado(TipoEstadoCompra.PENDIENTE);
        when(pasajeRepository.findById(123L)).thenReturn(Optional.of(pasaje));
        when(usuarioRepository.findByEmail("cli@ejemplo.com")).thenReturn(Optional.of(cliente));
        when(compraRepository.findById(99L)).thenReturn(Optional.of(compra));

        BusinessException ex = assertThrows(
                BusinessException.class,
                () -> service.generarPasajePdf(123L, "cli@ejemplo.com")
        );
        assertTrue(ex.getMessage().contains("No se puede generar el PDF del pasaje porque la compra está en estado PENDIENTE"));
    }

    @Test
    void testClientePuedeVerSuHistorialConExito() throws Exception {
        when(usuarioRepository.findByEmail("cli@ej.com")).thenReturn(Optional.of(cliente));

        Pageable pageable = PageRequest.of(0, 10);
        Page<Pasaje> paginaEntidades = new PageImpl<>(List.of(pasaje), pageable, 1);
        lenient().when(pasajeRepository.buscarPorClienteConFiltros(
                eq(42L), anyList(), any(), any(), any(), any(), eq(pageable)))
                .thenReturn(paginaEntidades);

        FiltroBusquedaPasajeDto filtro = new FiltroBusquedaPasajeDto();
        filtro.setEstados(Collections.emptyList());

        Page<PasajeDto> resultado = service.obtenerHistorialPasajes(
                42L, "cli@ej.com", filtro, pageable);

        assertEquals(1, resultado.getTotalElements());
        assertEquals(123L, resultado.getContent().getFirst().getId());
    }

    @Test
    void testAdministradorPuedeVerCualquierHistorialConExito() throws Exception {
        when(usuarioRepository.findByEmail("adm@ejemplo.com")).thenReturn(Optional.of(administrador));

        Pageable pageable = PageRequest.of(0, 10);
        Page<Pasaje> paginaEntidades = new PageImpl<>(List.of(pasaje), pageable, 1);
        when(pasajeRepository.buscarPorClienteConFiltros(
                eq(999L), anyList(), any(), any(), any(), any(), eq(pageable)))
                .thenReturn(paginaEntidades);

        FiltroBusquedaPasajeDto filtro = new FiltroBusquedaPasajeDto();
        filtro.setEstados(Collections.emptyList());

        Page<PasajeDto> resultado = service.obtenerHistorialPasajes(
                999L, "adm@ejemplo.com", filtro, pageable);

        assertEquals(1, resultado.getTotalElements());
        assertEquals(123L, resultado.getContent().get(0).getId());
    }

    @Test
    void testLanzarEntityNotFoundCuandoUsuarioNoExiste() {
        when(usuarioRepository.findByEmail("inexistente@ej.com"))
                .thenReturn(Optional.empty());

        FiltroBusquedaPasajeDto filtro = new FiltroBusquedaPasajeDto();
        Pageable pageable = PageRequest.of(0, 10);
        EntityNotFoundException ex = assertThrows(
                EntityNotFoundException.class,
                () -> service.obtenerHistorialPasajes(
                        42L, "inexistente@ej.com", filtro, pageable)
        );
        assertTrue(ex.getMessage().contains("Usuario no encontrado"));
    }

    @Test
    void testLanzarAccessDeniedCuandoClienteVeHistorialDeOtro() {
        when(usuarioRepository.findByEmail("cli@ej.com"))
                .thenReturn(Optional.of(cliente));

        Pageable pageable = PageRequest.of(0, 10);
        FiltroBusquedaPasajeDto filtro = new FiltroBusquedaPasajeDto();
        AccessDeniedException ex = assertThrows(
                AccessDeniedException.class,
                () -> service.obtenerHistorialPasajes(
                        999L, "cli@ej.com", filtro, pageable)
        );
        assertTrue(ex.getMessage().contains("No autorizado"));
    }

    @Test
    void testObtenerPasajesPorViajeConExito() {
        Long viajeId = 77L;
        when(viajeRepository.existsById(viajeId)).thenReturn(true);

        Pageable pageable = PageRequest.of(0, 5);
        Page<Pasaje> paginaEntidades = new PageImpl<>(List.of(pasaje), pageable, 1);
        when(pasajeRepository.findByViajeIdConFiltros(
                eq(viajeId),
                any(),
                anyList(),
                any(), any(), any(), any(),
                eq(pageable)
        )).thenReturn(paginaEntidades);

        FiltroPasajeViajeDto filtro = new FiltroPasajeViajeDto();
        filtro.setEstados(Collections.emptyList());

        Page<PasajeDto> resultado = service.obtenerPasajesPorViaje(viajeId, filtro, pageable);

        assertEquals(1, resultado.getTotalElements());
        assertEquals(123L, resultado.getContent().get(0).getId());

        verify(viajeRepository).existsById(viajeId);
        verify(pasajeRepository).findByViajeIdConFiltros(
                eq(viajeId),
                any(),
                anyList(),
                any(), any(), any(), any(),
                eq(pageable)
        );
    }

    @Test
    void testObtenerPasajesPorViajeViajeNoExiste() {
        Long viajeId = 999L;
        when(viajeRepository.existsById(viajeId)).thenReturn(false);

        FiltroPasajeViajeDto filtro = new FiltroPasajeViajeDto();
        Pageable pageable = PageRequest.of(0, 5);

        EntityNotFoundException ex = assertThrows(
                EntityNotFoundException.class,
                () -> service.obtenerPasajesPorViaje(viajeId, filtro, pageable)
        );
        assertTrue(ex.getMessage().contains("No se encontró ningún viaje con ID: " + viajeId));

        verify(viajeRepository).existsById(viajeId);
        verifyNoMoreInteractions(pasajeRepository);
    }

    @Test
    void testReembolsarPasajeNoExiste() {
        when(pasajeRepository.findById(1L)).thenReturn(Optional.empty());
        EntityNotFoundException ex = assertThrows(EntityNotFoundException.class,
                () -> service.reembolsarPasaje(1L));
        assertTrue(ex.getMessage().contains("Pasaje no encontrado: " + 1));
    }

    @Test
    void testReembolsarPasajeUsado() {
        pasaje.getViajeAsiento()
                .getViaje()
                .setFechaHoraSalida(LocalDateTime.now().minusHours(1));

        when(pasajeRepository.findById(1L)).thenReturn(Optional.of(pasaje));

        assertThrows(BusinessException.class,
                () -> service.reembolsarPasaje(1L),
                "No se puede reembolsar un pasaje cuyo viaje ya paso.");
    }

    @Test
    void testReembolsarPasajeYaDevuelto() {
        pasaje.setEstadoPasaje(TipoEstadoPasaje.DEVUELTO);
        when(pasajeRepository.findById(1L)).thenReturn(Optional.of(pasaje));
        assertThrows(BusinessException.class, () -> service.reembolsarPasaje(1L),
                "No se puede reembolsar un pasaje ya devuelto.");
    }

    @Test
    void testReembolsarPasajeCompraEstadoInvalida() {
        compra.setEstado(TipoEstadoCompra.PENDIENTE);
        when(pasajeRepository.findById(1L)).thenReturn(Optional.of(pasaje));
        assertThrows(BusinessException.class, () -> service.reembolsarPasaje(1L),
                "Solo se puede reembolsar pasajes de una compra COMPLETADA o PARCIALMENTE_REEMBOLSADA");
    }

    @Test
    void testReembolsarPasajeCompraSinPaymentIntent() {
        compra.setPaymentIntentId(null);
        when(pasajeRepository.findById(1L)).thenReturn(Optional.of(pasaje));
        assertThrows(BusinessException.class, () -> service.reembolsarPasaje(1L),
                "No existe paymentIntent asociado a esta compra");
    }

    @Test
    void testReembolsarPasajePenalidadMayorOIgualSubtotal() {
        when(configuracionSistemaService.getValorConfiguracionInt("horas_penalizacion", 24)).thenReturn(24);
        when(configuracionSistemaService.getValorConfiguracionInt("penalizacion_porcentaje", 20)).thenReturn(100);
        pasaje.getViajeAsiento().getViaje().setFechaHoraSalida(LocalDateTime.now().plusHours(1));
        when(pasajeRepository.findById(1L)).thenReturn(Optional.of(pasaje));

        BusinessException ex = assertThrows(BusinessException.class, () -> service.reembolsarPasaje(1L));
        assertEquals(ex.getMessage(), "La penalidad (" + pasaje.getSubtotal().setScale(2, RoundingMode.HALF_UP) + " UYU) bordea o supera el subtotal, no puede reembolsarse.");
    }

    @Test
    void testReembolsarPasajeExito() throws Exception {
        when(configuracionSistemaService.getValorConfiguracionInt("horas_penalizacion", 24)).thenReturn(24);
        when(configuracionSistemaService.getValorConfiguracionInt("penalizacion_porcentaje", 20)).thenReturn(10);
        pasaje.getViajeAsiento().getViaje().setFechaHoraSalida(LocalDateTime.now().plusHours(10));

        when(pasajeRepository.findById(1L)).thenReturn(Optional.of(pasaje));
        when(pasajeRepository.findByCompraId(compra.getId())).thenReturn(List.of(pasaje));

        try (MockedStatic<Refund> mockStripe = mockStatic(Refund.class)) {
            mockStripe.when(() -> Refund.create(any(RefundCreateParams.class))).thenReturn(new Refund());

            service.reembolsarPasaje(1L);
        }

        assertEquals(TipoEstadoAsiento.DISPONIBLE, viajeAsiento.getEstado());
        verify(viajeAsientoRepository).saveAndFlush(viajeAsiento);

        assertEquals(TipoEstadoPasaje.DEVUELTO, pasaje.getEstadoPasaje());
        verify(pasajeRepository).saveAndFlush(pasaje);

        ArgumentCaptor<Compra> captor = ArgumentCaptor.forClass(Compra.class);
        verify(compraRepository).saveAndFlush(captor.capture());
        Compra saved = captor.getValue();

        BigDecimal penalidad = pasaje.getSubtotal()
                .multiply(BigDecimal.valueOf(10))
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);

        assertEquals(compra.getId(), saved.getId());
        assertEquals(compra.getPrecioOriginal().subtract(pasaje.getSubtotal().subtract(penalidad)), saved.getPrecioActual());
        assertEquals(TipoEstadoCompra.REEMBOLSADA, saved.getEstado());

        verify(notificacionUsuarioService).guardar(
                eq(compra.getCliente()),
                eq(compra.getId()),
                startsWith("🔄 Pasaje Reembolsado"),
                contains("ha sido reembolsado"),
                eq(TipoNotificacion.DEVOLUCION)
        );
        verify(notificacionPublisher).publish(anyLong(), any(), any());
        verify(notificacionService).enviarNotificacionPushAsync(eq(compra.getId()), any(), any());
    }

    @Test
    void testReembolsarPasajeExitoSinPenalidad() throws Exception {
        when(configuracionSistemaService.getValorConfiguracionInt("horas_penalizacion", 24)).thenReturn(24);
        when(configuracionSistemaService.getValorConfiguracionInt("penalizacion_porcentaje", 20)).thenReturn(10);
        pasaje.getViajeAsiento().getViaje().setFechaHoraSalida(LocalDateTime.now().plusHours(50));

        when(pasajeRepository.findById(1L)).thenReturn(Optional.of(pasaje));
        when(pasajeRepository.findByCompraId(compra.getId())).thenReturn(List.of(pasaje));

        try (MockedStatic<Refund> mockStripe = mockStatic(Refund.class)) {
            mockStripe.when(() -> Refund.create(any(RefundCreateParams.class))).thenReturn(new Refund());

            service.reembolsarPasaje(1L);
        }

        assertEquals(TipoEstadoAsiento.DISPONIBLE, viajeAsiento.getEstado());
        verify(viajeAsientoRepository).saveAndFlush(viajeAsiento);

        assertEquals(TipoEstadoPasaje.DEVUELTO, pasaje.getEstadoPasaje());
        verify(pasajeRepository).saveAndFlush(pasaje);

        ArgumentCaptor<Compra> captor = ArgumentCaptor.forClass(Compra.class);
        verify(compraRepository).saveAndFlush(captor.capture());
        Compra saved = captor.getValue();

        assertEquals(compra.getId(), saved.getId());
        assertEquals(BigDecimal.ZERO, saved.getPrecioActual().stripTrailingZeros());
        assertEquals(TipoEstadoCompra.REEMBOLSADA, saved.getEstado());

        verify(notificacionUsuarioService).guardar(
                eq(compra.getCliente()),
                eq(compra.getId()),
                startsWith("🔄 Pasaje Reembolsado"),
                contains("ha sido reembolsado"),
                eq(TipoNotificacion.DEVOLUCION)
        );
        verify(notificacionPublisher).publish(anyLong(), any(), any());
        verify(notificacionService).enviarNotificacionPushAsync(eq(compra.getId()), any(), any());
    }

    @Test
    void testReembolsarPasajeCambiaCompraAParcialmenteReembolsada() throws Exception {
        when(pasajeRepository.findById(1L)).thenReturn(Optional.of(pasaje));
        when(pasajeRepository.findByCompraId(99L)).thenReturn(compra.getPasajes());

        pasaje.getViajeAsiento().getViaje().setFechaHoraSalida(LocalDateTime.now().plusHours(10));

        when(configuracionSistemaService.getValorConfiguracionInt("horas_penalizacion", 24))
                .thenReturn(24);
        when(configuracionSistemaService.getValorConfiguracionInt("penalizacion_porcentaje", 20))
                .thenReturn(10);

        try (MockedStatic<Refund> refundMock = mockStatic(Refund.class)) {
            refundMock.when(() -> Refund.create(any(RefundCreateParams.class))).thenReturn(mock(Refund.class));

            service.reembolsarPasaje(1L);
        }

        assertEquals(TipoEstadoAsiento.DISPONIBLE, viajeAsiento.getEstado());
        verify(viajeAsientoRepository).saveAndFlush(viajeAsiento);

        assertEquals(TipoEstadoPasaje.DEVUELTO, pasaje.getEstadoPasaje());
        verify(pasajeRepository).saveAndFlush(pasaje);

        ArgumentCaptor<Compra> captor = ArgumentCaptor.forClass(Compra.class);
        verify(compraRepository).saveAndFlush(captor.capture());
        Compra saved = captor.getValue();

        BigDecimal penalidad = pasaje.getSubtotal()
                .multiply(BigDecimal.valueOf(10))
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);

        assertEquals(compra.getId(), saved.getId());
        assertEquals(compra.getPrecioOriginal().subtract(pasaje.getSubtotal().subtract(penalidad)), saved.getPrecioActual());
        assertEquals(TipoEstadoCompra.PARCIALMENTE_REEMBOLSADA, saved.getEstado());

        verify(notificacionUsuarioService).guardar(
                eq(compra.getCliente()),
                eq(compra.getId()),
                startsWith("🔄 Pasaje Reembolsado"),
                contains("ha sido reembolsado"),
                eq(TipoNotificacion.DEVOLUCION)
        );
        verify(notificacionPublisher).publish(anyLong(), any(), any());
        verify(notificacionService).enviarNotificacionPushAsync(eq(compra.getId()), any(), any());
    }

    @Test
    void testReembolsarPasajeStripeException() {
        when(configuracionSistemaService.getValorConfiguracionInt("horas_penalizacion", 24)).thenReturn(24);
        when(configuracionSistemaService.getValorConfiguracionInt("penalizacion_porcentaje", 20)).thenReturn(0);

        when(pasajeRepository.findById(1L)).thenReturn(Optional.of(pasaje));

        try (MockedStatic<Refund> mockStripe = mockStatic(Refund.class)) {
            mockStripe.when(() -> Refund.create(any(RefundCreateParams.class)))
                    .thenThrow(new ApiConnectionException("fail"));

            assertThrows(InternalServerErrorException.class, () -> service.reembolsarPasaje(1L),
                   "Error al reembolsar pasaje en Stripe: " + "fail" );
        }
    }

    @Test
    void testObtenerEstadisticaPasajesConDatos() {
        LocalDate hoy = LocalDate.now();
        LocalDate ayer = hoy.minusDays(1);

        when(pasajeRepository.contarTotalPasajesVendidos(any(), any(), eq(TipoDepartamento.MONTEVIDEO), eq(TipoDepartamento.SALTO)))
                .thenReturn(50L);
        when(pasajeRepository.contarTotalPasajesDevueltos(any(), any(), eq(TipoDepartamento.MONTEVIDEO), eq(TipoDepartamento.SALTO)))
                .thenReturn(5L);
        when(viajeRepository.contarTotalAsientosVendibles(any(), any(), eq(TipoDepartamento.MONTEVIDEO), eq(TipoDepartamento.SALTO)))
                .thenReturn(200L);

        EstadisticaPasajeDto dto = service.obtenerEstadisticaPasajes(ayer, hoy, TipoDepartamento.MONTEVIDEO, TipoDepartamento.SALTO);

        assertEquals("SALTO", dto.getDestino());
        assertEquals(50L, dto.getVendidos());
        assertEquals(5L, dto.getDevueltos());
        assertThat(dto.getTasaVenta()).isCloseTo((50.0 * 100) / 200, offset(1e-6));
        assertThat(dto.getTasaDevolucion()).isCloseTo((5.0 * 100) / 55, offset(1e-6));
    }

    @Test
    void testObtenerEstadisticaPasajesSinVentasNiDevoluciones() {
        LocalDate hoy = LocalDate.now();

        when(pasajeRepository.contarTotalPasajesVendidos(any(), any(), any(), any()))
                .thenReturn(0L);
        when(pasajeRepository.contarTotalPasajesDevueltos(any(), any(), any(), any()))
                .thenReturn(0L);
        when(viajeRepository.contarTotalAsientosVendibles(any(), any(), any(), any()))
                .thenReturn(0L);

        EstadisticaPasajeDto dto = service.obtenerEstadisticaPasajes(hoy, hoy, null, null);

        assertEquals("TODOS", dto.getDestino());
        assertEquals(0L, dto.getVendidos());
        assertEquals(0L, dto.getDevueltos());
        assertEquals(0.0, dto.getTasaVenta());
        assertEquals(0.0, dto.getTasaDevolucion());
    }

    @Test
    void testObtenerEstadisticaPasajesConDestinoNullYAsientosNoCero() {
        LocalDate hoy = LocalDate.now().minusDays(2);
        LocalDate fin = LocalDate.now();

        when(pasajeRepository.contarTotalPasajesVendidos(any(), any(), any(), isNull()))
                .thenReturn(10L);
        when(pasajeRepository.contarTotalPasajesDevueltos(any(), any(), any(), isNull()))
                .thenReturn(2L);
        when(viajeRepository.contarTotalAsientosVendibles(any(), any(), any(), isNull()))
                .thenReturn(0L);

        EstadisticaPasajeDto dto = service.obtenerEstadisticaPasajes(hoy, fin, null, null);

        assertEquals("TODOS", dto.getDestino());
        assertEquals(10L, dto.getVendidos());
        assertEquals(2L, dto.getDevueltos());
        assertEquals(0.0, dto.getTasaVenta());
        assertThat(dto.getTasaDevolucion()).isCloseTo((2.0 * 100) / 12, offset(1e-6));
    }

    @Test
    void testObtenerAgrupadosPorDepartamentoPageableOrigenYDestinoNoNull() {
        LocalDate inicio = LocalDate.now().minusDays(2);
        LocalDate fin = LocalDate.now();
        TipoDepartamento origen = TipoDepartamento.MONTEVIDEO;
        TipoDepartamento destino = TipoDepartamento.SALTO;
        Pageable pageable = PageRequest.of(0, 10);

        when(pasajeRepository.contarTotalPasajesVendidos(any(), any(), eq(origen), eq(destino)))
                .thenReturn(7L);
        when(pasajeRepository.contarTotalPasajesDevueltos(any(), any(), eq(origen), eq(destino)))
                .thenReturn(3L);
        when(viajeRepository.contarTotalAsientosVendibles(any(), any(), eq(origen), eq(destino)))
                .thenReturn(20L);

        Page<EstadisticaPasajeDto> page = service.obtenerAgrupadosPorDepartamentoPageable(
                inicio, fin, origen, destino, "vendidos", true, pageable);

        assertEquals(1, page.getTotalElements());
        EstadisticaPasajeDto dto = page.getContent().get(0);
        assertEquals("SALTO", dto.getDestino());
        assertEquals(7L, dto.getVendidos());
        assertEquals(3L, dto.getDevueltos());
    }

    @Test
    void testObtenerAgrupadosPorDepartamentoPageableSoloOrigen() {
        LocalDate inicio = LocalDate.now().minusDays(5);
        LocalDate fin = LocalDate.now().minusDays(1);
        TipoDepartamento origen = TipoDepartamento.CANELONES;
        Pageable pageable = PageRequest.of(0, 5);

        EstadisticaPasajeDto dto1 = new EstadisticaPasajeDto("SALTO", 4, 1, 20.0, 20.0);
        Page<EstadisticaPasajeDto> mockPage = new PageImpl<>(List.of(dto1), pageable, 1);
        when(pasajeRepository.contarAgrupadoPorDestinoPageable(
                any(), any(), eq(origen), eq("destino"), eq(false), eq(pageable)))
                .thenReturn(mockPage);

        Page<EstadisticaPasajeDto> result = service.obtenerAgrupadosPorDepartamentoPageable(
                inicio, fin, origen, null, "destino", false, pageable);

        assertSame(mockPage, result);
        verify(pasajeRepository).contarAgrupadoPorDestinoPageable(
                any(LocalDateTime.class), any(LocalDateTime.class),
                eq(origen), eq("destino"), eq(false), eq(pageable));
    }

    @Test
    void testObtenerAgrupadosPorDepartamentoPageableOrigenNull() {
        LocalDate inicio = LocalDate.now().minusDays(3);
        LocalDate fin = LocalDate.now();
        Pageable pageable = PageRequest.of(0, 3);

        when(pasajeRepository.contarTotalPasajesVendidos(any(), any(), isNull(), isNull()))
                .thenReturn(2L);
        when(pasajeRepository.contarTotalPasajesDevueltos(any(), any(), isNull(), isNull()))
                .thenReturn(2L);
        when(viajeRepository.contarTotalAsientosVendibles(any(), any(), isNull(), isNull()))
                .thenReturn(10L);

        Page<EstadisticaPasajeDto> page = service.obtenerAgrupadosPorDepartamentoPageable(
                inicio, fin, null, null, "ignored", true, pageable);

        assertEquals(1, page.getTotalElements());
        EstadisticaPasajeDto dto = page.getContent().get(0);
        assertEquals("TODOS", dto.getDestino());
        assertEquals(2L, dto.getVendidos());
        assertEquals(2L, dto.getDevueltos());
        assertThat(dto.getTasaVenta()).isCloseTo(20.0, offset(1e-6));
        assertThat(dto.getTasaDevolucion()).isCloseTo(50.0, offset(1e-6));
    }

    @Test
    void testObtenerAgrupadosPorDepartamentoOrdenadoOrigenYDestinoNoNull() {
        LocalDate inicio = LocalDate.now().minusDays(7);
        LocalDate fin = LocalDate.now();
        TipoDepartamento origen = TipoDepartamento.PAYSANDU;
        TipoDepartamento destino = TipoDepartamento.ROCHA;

        when(pasajeRepository.contarTotalPasajesVendidos(any(), any(), eq(origen), eq(destino)))
                .thenReturn(5L);
        when(pasajeRepository.contarTotalPasajesDevueltos(any(), any(), eq(origen), eq(destino)))
                .thenReturn(2L);
        when(viajeRepository.contarTotalAsientosVendibles(any(), any(), eq(origen), eq(destino)))
                .thenReturn(20L);

        List<EstadisticaPasajeDto> lista = service.obtenerAgrupadosPorDepartamentoOrdenado(
                inicio, fin, origen, destino, "vendidos", true);

        assertEquals(1, lista.size());
        EstadisticaPasajeDto dto = lista.get(0);
        assertEquals("ROCHA", dto.getDestino());
        assertEquals(5L, dto.getVendidos());
        assertEquals(2L, dto.getDevueltos());
        assertThat(dto.getTasaVenta()).isCloseTo(25.0, offset(1e-6));
        assertThat(dto.getTasaDevolucion()).isCloseTo( (2.0/7.0)*100, offset(1e-6));
    }

    @Test
    void testObtenerAgrupadosPorDepartamentoOrdenadoSoloOrigen() {
        LocalDate inicio = LocalDate.now().minusDays(10);
        LocalDate fin = LocalDate.now().minusDays(1);
        TipoDepartamento origen = TipoDepartamento.DURAZNO;

        EstadisticaPasajeDto dto1 = new EstadisticaPasajeDto("MONTEVIDEO", 10, 1, 50.0, 9.09);
        EstadisticaPasajeDto dto2 = new EstadisticaPasajeDto("SALTO",      5, 0, 25.0, 0.0);
        List<EstadisticaPasajeDto> esperado = List.of(dto1, dto2);

        when(pasajeRepository.contarAgrupadoPorDestinoOrdenado(
                any(LocalDateTime.class),
                any(LocalDateTime.class),
                eq(origen),
                eq("destino"),
                eq(false))
        ).thenReturn(esperado);

        List<EstadisticaPasajeDto> result = service.obtenerAgrupadosPorDepartamentoOrdenado(
                inicio, fin, origen, null, "destino", false);

        assertSame(esperado, result);

        assertEquals(2, result.size());
        assertEquals("MONTEVIDEO", result.get(0).getDestino());
        assertEquals("SALTO", result.get(1).getDestino());
    }

    @Test
    void testObtenerAgrupadosPorDepartamentoOrdenadoOrigenNull() {
        LocalDate inicio = LocalDate.now().minusDays(2);
        LocalDate fin = LocalDate.now();

        when(pasajeRepository.contarTotalPasajesVendidos(any(), any(), isNull(), isNull()))
                .thenReturn(3L);
        when(pasajeRepository.contarTotalPasajesDevueltos(any(), any(), isNull(), isNull()))
                .thenReturn(3L);
        when(viajeRepository.contarTotalAsientosVendibles(any(), any(), isNull(), isNull()))
                .thenReturn(15L);

        List<EstadisticaPasajeDto> lista = service.obtenerAgrupadosPorDepartamentoOrdenado(
                inicio, fin, null, null, "ignored", true);

        assertEquals(1, lista.size());
        EstadisticaPasajeDto dto = lista.get(0);
        assertEquals("TODOS", dto.getDestino());
        assertEquals(3L, dto.getVendidos());
        assertEquals(3L, dto.getDevueltos());
        assertThat(dto.getTasaVenta()).isCloseTo(20.0, offset(1e-6));
        assertThat(dto.getTasaDevolucion()).isCloseTo(50.0, offset(1e-6));
    }

    @Test
    void testObtenerDetallePasajeExitoComoCliente() {
        Pasaje pasaje = Pasaje.builder()
                .id(111L)
                .compra(Compra.builder()
                        .cliente((Cliente) cliente)
                        .build())
                .build();

        when(pasajeRepository.findById(111L)).thenReturn(Optional.of(pasaje));
        when(usuarioRepository.findByEmail("cli@ejemplo.com"))
                .thenReturn(Optional.of(cliente));

        PasajeDto dto = service.obtenerDetallePasaje(111L, "cli@ejemplo.com");

        assertNotNull(dto);
        assertEquals(111L, dto.getId());
        verify(pasajeRepository).findById(111L);
        verify(usuarioRepository).findByEmail("cli@ejemplo.com");
    }

    @Test
    void testObtenerDetallePasajeExitoComoAdmin() {
        Cliente otroCliente = Cliente.builder().id(999L).build();
        Pasaje pasaje = Pasaje.builder()
                .id(222L)
                .compra(Compra.builder().cliente(otroCliente).build())
                .build();

        when(pasajeRepository.findById(222L)).thenReturn(Optional.of(pasaje));
        when(usuarioRepository.findByEmail("adm@ejemplo.com"))
                .thenReturn(Optional.of(administrador));

        PasajeDto dto = service.obtenerDetallePasaje(222L, "adm@ejemplo.com");

        assertNotNull(dto);
        assertEquals(222L, dto.getId());
        verify(pasajeRepository).findById(222L);
        verify(usuarioRepository).findByEmail("adm@ejemplo.com");
    }

    @Test
    void testObtenerDetallePasajeNoExistePasaje() {
        when(pasajeRepository.findById(5L)).thenReturn(Optional.empty());

        EntityNotFoundException ex = assertThrows(
                EntityNotFoundException.class,
                () -> service.obtenerDetallePasaje(5L, "cli@ejemplo.com")
        );
        assertTrue(ex.getMessage().contains("Pasaje no encontrado: 5"));
    }

    @Test
    void testObtenerDetallePasajeNoExisteUsuario() {
        Pasaje pasaje = Pasaje.builder()
                .id(333L)
                .compra(Compra.builder().cliente((Cliente) cliente).build())
                .build();
        when(pasajeRepository.findById(333L)).thenReturn(Optional.of(pasaje));
        when(usuarioRepository.findByEmail("inexistente@ej.com"))
                .thenReturn(Optional.empty());

        EntityNotFoundException ex = assertThrows(
                EntityNotFoundException.class,
                () -> service.obtenerDetallePasaje(333L, "inexistente@ej.com")
        );
        assertTrue(ex.getMessage().contains("Usuario no encontrado: inexistente@ej.com"));
    }

    @Test
    void testObtenerDetallePasajeClienteNoEsPropietario() {
        Cliente otroCliente = Cliente.builder().id(555L).build();
        Pasaje pasaje = Pasaje.builder()
                .id(444L)
                .compra(Compra.builder().cliente(otroCliente).build())
                .build();

        when(pasajeRepository.findById(444L)).thenReturn(Optional.of(pasaje));
        when(usuarioRepository.findByEmail("cli@ejemplo.com"))
                .thenReturn(Optional.of(cliente));

        AccessDeniedException ex = assertThrows(
                AccessDeniedException.class,
                () -> service.obtenerDetallePasaje(444L, "cli@ejemplo.com")
        );
        assertTrue(ex.getMessage().contains("No autorizado"));
    }

}