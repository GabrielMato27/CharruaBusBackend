package proyecto2025.charruabus.Service;

import com.stripe.exception.ApiConnectionException;
import com.stripe.exception.StripeException;
import com.stripe.model.Refund;
import com.stripe.model.checkout.Session;
import com.stripe.param.RefundCreateParams;
import com.stripe.param.checkout.SessionCreateParams;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.env.Environment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import proyecto2025.charruabus.Dto.Compra.*;
import proyecto2025.charruabus.Dto.Estadisticas.EstadisticaClienteComprasDto;
import proyecto2025.charruabus.Dto.Pasaje.PasajeDto;
import proyecto2025.charruabus.Exception.BusinessException;
import proyecto2025.charruabus.Exception.InternalServerErrorException;
import proyecto2025.charruabus.Exception.PaymentFailedException;
import proyecto2025.charruabus.Model.*;
import proyecto2025.charruabus.Publisher.NotificacionPublisher;
import proyecto2025.charruabus.Repository.*;
import proyecto2025.charruabus.Type.*;
import proyecto2025.charruabus.Util.ConfigUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class CompraServiceTest {

    @InjectMocks
    private CompraService compraService;

    @Mock
    private CompraRepository compraRepository;

    @Mock
    private PasajeRepository pasajeRepository;

    @Mock
    private ViajeRepository viajeRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private ViajeAsientoRepository viajeAsientoRepository;

    @Mock
    private ConfiguracionSistemaService configuracionSistemaService;

    @Mock
    private NotificacionService notificacionService;

    @Mock
    private PdfService pdfService;

    @Mock
    private PasajeService pasajeService;

    @Mock
    private NotificacionUsuarioService notificacionUsuarioService;

    @Mock
    private NotificacionPublisher notificacionPublisher;

    private Cliente crearClienteActivo(Long id, String email) {
        Cliente cliente = new Cliente();
        cliente.setId(id);
        cliente.setEmail(email);
        cliente.setRol(TipoRol.CLIENTE);
        cliente.setSituacionLaboral(TipoCategoriaCliente.ESTUDIANTE);
        cliente.setActivo(true);
        cliente.setEmailVerificado(true);
        return cliente;
    }

    private Localidad crearLocalidad(Long id, String nombre, TipoDepartamento departamento) {
        Localidad localidad = new Localidad();
        localidad.setId(id);
        localidad.setNombre(nombre);
        localidad.setDepartamento(departamento);
        return localidad;
    }

    private Parada crearParada(Localidad localidad, int orden) {
        Parada parada = new Parada();
        parada.setLocalidad(localidad);
        parada.setOrden(orden);
        return parada;
    }

    private Viaje crearViaje(Long id, List<Parada> paradas, boolean ventaDisponible) {
        Viaje viaje = new Viaje();
        viaje.setId(id);
        viaje.setFechaHoraSalida(LocalDateTime.now().plusDays(1));
        viaje.setFechaHoraLlegada(LocalDateTime.now().plusDays(1).plusHours(3));
        viaje.setVentaDisponible(ventaDisponible);
        viaje.setParadas(paradas);
        viaje.setPrecio(BigDecimal.valueOf(1000));
        return viaje;
    }

    private ViajeAsiento crearViajeAsiento(Viaje viaje, int numeroAsiento) {
        Asiento asiento = new Asiento();
        asiento.setNumero(numeroAsiento);

        return ViajeAsiento.builder()
                .viaje(viaje)
                .asiento(asiento)
                .estado(TipoEstadoAsiento.DISPONIBLE)
                .build();
    }

    private CompraRequestDto crearCompraRequestSimple(Long clienteId, Long viajeIdaId, List<Integer> asientosIda) {
        CompraRequestDto dto = new CompraRequestDto();
        dto.setClienteId(clienteId);
        dto.setViajeIdaId(viajeIdaId);
        dto.setLocalidadOrigenId(10L);
        dto.setLocalidadDestinoId(20L);
        dto.setAsientosIda(asientosIda);
        return dto;
    }

    @Test
    void testIniciarCompraExitoso() throws Exception {
        Environment mockEnv = mock(Environment.class);
        when(mockEnv.getRequiredProperty("URL_FRONT")).thenReturn("https://mock.front");
        ConfigUtils.env = mockEnv;

        Cliente cliente = crearClienteActivo(1L, "cliente@mail.com");

        CompraRequestDto request = crearCompraRequestSimple(1L, 100L, List.of(1));

        Localidad origenLoc = crearLocalidad(10L, "Rivera", TipoDepartamento.RIVERA);
        Localidad destinoLoc = crearLocalidad(20L, "Montevideo", TipoDepartamento.MONTEVIDEO);
        Parada paradaOrigen = crearParada(origenLoc, 1);
        Parada paradaDestino = crearParada(destinoLoc, 2);

        Viaje viajeIda = crearViaje(100L, List.of(paradaOrigen, paradaDestino), true);
        ViajeAsiento viajeAsiento = crearViajeAsiento(viajeIda, 5);

        Session sessionMock = mock(Session.class);
        when(sessionMock.getId()).thenReturn("session_id");
        when(sessionMock.getPaymentIntent()).thenReturn("payment_intent");
        when(sessionMock.getUrl()).thenReturn("http://mock-url");

        when(usuarioRepository.findByEmailAndActivoTrue("cliente@mail.com"))
                .thenReturn(Optional.of(cliente));
        when(viajeRepository.findById(100L))
                .thenReturn(Optional.of(viajeIda));
        when(viajeAsientoRepository.findAndLockDisponibles(100L, List.of(1)))
                .thenReturn(List.of(viajeAsiento));
        when(configuracionSistemaService.getValorConfiguracionInt("limite_pasajes", 5))
                .thenReturn(5);
        when(configuracionSistemaService.getValorConfiguracionInt("descuento_estudiante", 0))
                .thenReturn(15);

        try (MockedStatic<Session> sessionMocked = mockStatic(Session.class)) {
            sessionMocked.when(() -> Session.create(any(SessionCreateParams.class))).thenReturn(sessionMock);

            CompraResponseDto response = compraService.iniciarCompra(
                    request, "cliente@mail.com", TipoDispositivo.WEB
            );

            assertNotNull(response);
            assertEquals("session_id", response.getSessionId());
            assertEquals("http://mock-url", response.getSessionUrl());
            verify(compraRepository).save(any(Compra.class));

            ArgumentCaptor<Compra> compraCaptor = ArgumentCaptor.forClass(Compra.class);
            verify(compraRepository).save(compraCaptor.capture());
            Compra compraGuardada = compraCaptor.getValue();

            assertEquals(0, compraGuardada.getPrecioOriginal().compareTo(BigDecimal.valueOf(850)));
        }
    }

    @Test
    void testIniciarCompraExitosoMobile() throws Exception {
        Environment mockEnv = mock(Environment.class);
        when(mockEnv.getRequiredProperty("BASE_URL")).thenReturn("https://mock.front");
        ConfigUtils.env = mockEnv;

        Cliente cliente = crearClienteActivo(1L, "cliente@mail.com");

        CompraRequestDto request = crearCompraRequestSimple(1L, 100L, List.of(1));

        Localidad origenLoc = crearLocalidad(10L, "Rivera", TipoDepartamento.RIVERA);
        Localidad destinoLoc = crearLocalidad(20L, "Montevideo", TipoDepartamento.MONTEVIDEO);
        Parada paradaOrigen = crearParada(origenLoc, 1);
        Parada paradaDestino = crearParada(destinoLoc, 2);

        Viaje viajeIda = crearViaje(100L, List.of(paradaOrigen, paradaDestino), true);
        ViajeAsiento viajeAsiento = crearViajeAsiento(viajeIda, 5);

        Session sessionMock = mock(Session.class);
        when(sessionMock.getId()).thenReturn("session_id");
        when(sessionMock.getPaymentIntent()).thenReturn("payment_intent");
        when(sessionMock.getUrl()).thenReturn("http://mock-url");

        when(usuarioRepository.findByEmailAndActivoTrue("cliente@mail.com"))
                .thenReturn(Optional.of(cliente));
        when(viajeRepository.findById(100L))
                .thenReturn(Optional.of(viajeIda));
        when(viajeAsientoRepository.findAndLockDisponibles(100L, List.of(1)))
                .thenReturn(List.of(viajeAsiento));
        when(configuracionSistemaService.getValorConfiguracionInt("limite_pasajes", 5))
                .thenReturn(5);
        when(configuracionSistemaService.getValorConfiguracionInt("descuento_estudiante", 0))
                .thenReturn(15);

        try (MockedStatic<Session> sessionMocked = mockStatic(Session.class)) {
            sessionMocked.when(() -> Session.create(any(SessionCreateParams.class))).thenReturn(sessionMock);

            CompraResponseDto response = compraService.iniciarCompra(
                    request, "cliente@mail.com", TipoDispositivo.MOBILE
            );

            assertNotNull(response);
            assertEquals("session_id", response.getSessionId());
            assertEquals("http://mock-url", response.getSessionUrl());
            verify(compraRepository).save(any(Compra.class));

            ArgumentCaptor<Compra> compraCaptor = ArgumentCaptor.forClass(Compra.class);
            verify(compraRepository).save(compraCaptor.capture());
            Compra compraGuardada = compraCaptor.getValue();

            assertEquals(0, compraGuardada.getPrecioOriginal().compareTo(BigDecimal.valueOf(850)));
        }
    }

    @Test
    void testIniciarCompraClienteNoCoincide() {
        Cliente cliente = crearClienteActivo(1L, "cliente@mock.com");

        CompraRequestDto request = crearCompraRequestSimple(99L, 100L, List.of(1));

        when(usuarioRepository.findByEmailAndActivoTrue("cliente@mock.com"))
                .thenReturn(Optional.of(cliente));

        BusinessException ex = assertThrows(BusinessException.class, () -> {
            compraService.iniciarCompra(request, "cliente@mock.com", TipoDispositivo.WEB);
        });
        assertEquals("No puede comprar a nombre de otro cliente", ex.getMessage());
    }

    @Test
    void testIniciarCompraViajeIdaInexistente() {
        Cliente cliente = crearClienteActivo(1L, "cliente@mock.com");

        CompraRequestDto request = crearCompraRequestSimple(1L, 100L, List.of(1));

        when(usuarioRepository.findByEmailAndActivoTrue("cliente@mock.com"))
                .thenReturn(Optional.of(cliente));
        when(viajeRepository.findById(100L)).thenReturn(Optional.empty());

        BusinessException ex = assertThrows(BusinessException.class, () -> {
            compraService.iniciarCompra(request, "cliente@mock.com", TipoDispositivo.WEB);
        });
        assertEquals("No existe el viaje de ida con id 100", ex.getMessage());
    }

    @Test
    void testIniciarCompraViajeIdaConFechaPasada() {
        Cliente cliente = crearClienteActivo(1L, "cliente@mock.com");

        CompraRequestDto request = crearCompraRequestSimple(1L, 100L, List.of(1));

        Parada paradaOrigen = crearParada(crearLocalidad(10L, "Rivera", TipoDepartamento.RIVERA), 1);
        Parada paradaDestino = crearParada(crearLocalidad(20L, "Montevideo", TipoDepartamento.MONTEVIDEO), 2);

        Viaje viaje = crearViaje(100L, List.of(paradaOrigen, paradaDestino), true);
        viaje.setFechaHoraSalida(LocalDateTime.now().minusHours(1));

        when(usuarioRepository.findByEmailAndActivoTrue("cliente@mock.com"))
                .thenReturn(Optional.of(cliente));
        when(viajeRepository.findById(100L)).thenReturn(Optional.of(viaje));

        BusinessException ex = assertThrows(BusinessException.class, () -> {
            compraService.iniciarCompra(request, "cliente@mock.com", TipoDispositivo.WEB);
        });
        assertEquals("El viaje de ida con id 100 ya partió o su salida es anterior a la fecha actual", ex.getMessage());
    }

    @Test
    void testIniciarCompraViajeIdaVentaNoDisponible() {
        Cliente cliente = crearClienteActivo(1L, "cliente@mock.com");

        CompraRequestDto request = crearCompraRequestSimple(1L, 100L, List.of(1));

        Parada paradaOrigen = crearParada(crearLocalidad(10L, "Rivera", TipoDepartamento.RIVERA), 1);
        Parada paradaDestino = crearParada(crearLocalidad(20L, "Montevideo", TipoDepartamento.MONTEVIDEO), 2);

        Viaje viaje = crearViaje(100L, List.of(paradaOrigen, paradaDestino), false); // no disponible

        when(usuarioRepository.findByEmailAndActivoTrue("cliente@mock.com"))
                .thenReturn(Optional.of(cliente));
        when(viajeRepository.findById(100L)).thenReturn(Optional.of(viaje));

        BusinessException ex = assertThrows(BusinessException.class, () -> {
            compraService.iniciarCompra(request, "cliente@mock.com", TipoDispositivo.WEB);
        });
        assertEquals("El viaje de ida con id 100 ya no está disponible para venta", ex.getMessage());
    }

    @Test
    void testIniciarCompraRealizadaPorVendedorParaCliente() throws Exception {
        Environment mockEnv = mock(Environment.class);
        when(mockEnv.getRequiredProperty("URL_FRONT")).thenReturn("https://mock.front");
        ConfigUtils.env = mockEnv;

        Cliente cliente = crearClienteActivo(1L, "cliente@mail.com");
        Vendedor vendedor = new Vendedor();
        vendedor.setEmail("vendedor@mail.com");
        vendedor.setRol(TipoRol.VENDEDOR);
        vendedor.setActivo(true);

        CompraRequestDto request = crearCompraRequestSimple(1L, 100L, List.of(1));

        Parada origen = crearParada(crearLocalidad(10L, "Rivera", TipoDepartamento.RIVERA), 1);
        Parada destino = crearParada(crearLocalidad(20L, "Montevideo", TipoDepartamento.MONTEVIDEO), 2);
        Viaje viaje = crearViaje(100L, List.of(origen, destino), true);
        ViajeAsiento viajeAsiento = crearViajeAsiento(viaje, 1);

        when(usuarioRepository.findByEmailAndActivoTrue("vendedor@mail.com"))
                .thenReturn(Optional.of(vendedor));
        when(usuarioRepository.findById(1L))
                .thenReturn(Optional.of(cliente));
        when(viajeRepository.findById(100L))
                .thenReturn(Optional.of(viaje));
        when(viajeAsientoRepository.findAndLockDisponibles(100L, List.of(1)))
                .thenReturn(List.of(viajeAsiento));
        when(configuracionSistemaService.getValorConfiguracionInt("limite_pasajes", 5)).thenReturn(5);

        Session mockSession = mock(Session.class);
        when(mockSession.getId()).thenReturn("session_id");
        when(mockSession.getUrl()).thenReturn("http://mock-url");
        when(mockSession.getPaymentIntent()).thenReturn("intent");

        try (MockedStatic<Session> sessionMocked = mockStatic(Session.class)) {
            sessionMocked.when(() -> Session.create(any(SessionCreateParams.class))).thenReturn(mockSession);
            CompraResponseDto response = compraService.iniciarCompra(request, "vendedor@mail.com", TipoDispositivo.WEB);
            assertNotNull(response);
            assertEquals("session_id", response.getSessionId());
            assertEquals("http://mock-url", response.getSessionUrl());
            verify(compraRepository).save(any(Compra.class));

            ArgumentCaptor<Compra> compraCaptor = ArgumentCaptor.forClass(Compra.class);
            verify(compraRepository).save(compraCaptor.capture());
            Compra compraGuardada = compraCaptor.getValue();
            assertEquals(0, compraGuardada.getPrecioOriginal().compareTo(BigDecimal.valueOf(1000)));
        }
    }

    @Test
    void testIniciarCompraConViajeDeVuelta() throws Exception {
        Environment mockEnv = mock(Environment.class);
        when(mockEnv.getRequiredProperty("URL_FRONT")).thenReturn("https://mock.front");
        ConfigUtils.env = mockEnv;

        Cliente cliente = crearClienteActivo(1L, "cliente@mail.com");

        CompraRequestDto request = crearCompraRequestSimple(1L, 100L, List.of(1));
        request.setViajeVueltaId(200L);
        request.setAsientosVuelta(List.of(2));
        request.setParadaOrigenVueltaId(20L);
        request.setParadaDestinoVueltaId(10L);

        Localidad loc1 = crearLocalidad(10L, "Rivera", TipoDepartamento.RIVERA);
        Localidad loc2 = crearLocalidad(20L, "Montevideo", TipoDepartamento.MONTEVIDEO);
        Parada p1 = crearParada(loc1, 1);
        Parada p2 = crearParada(loc2, 2);
        Parada p3 = crearParada(loc2, 1);
        Parada p4 = crearParada(loc1, 2);

        Viaje ida = crearViaje(100L, List.of(p1, p2), true);
        Viaje vuelta = crearViaje(200L, List.of(p3, p4), true);
        vuelta.setFechaHoraSalida(ida.getFechaHoraLlegada().plusHours(1));
        vuelta.setFechaHoraLlegada(ida.getFechaHoraLlegada().plusHours(4));

        ViajeAsiento idaAsiento = crearViajeAsiento(ida, 1);
        ViajeAsiento vueltaAsiento = crearViajeAsiento(vuelta, 2);

        when(usuarioRepository.findByEmailAndActivoTrue("cliente@mail.com"))
                .thenReturn(Optional.of(cliente));
        when(viajeRepository.findById(100L)).thenReturn(Optional.of(ida));
        when(viajeRepository.findById(200L)).thenReturn(Optional.of(vuelta));
        when(viajeAsientoRepository.findAndLockDisponibles(100L, List.of(1)))
                .thenReturn(List.of(idaAsiento));
        when(viajeAsientoRepository.findAndLockDisponibles(200L, List.of(2)))
                .thenReturn(List.of(vueltaAsiento));
        when(configuracionSistemaService.getValorConfiguracionInt("limite_pasajes", 5)).thenReturn(5);

        Session mockSession = mock(Session.class);
        when(mockSession.getId()).thenReturn("session_id");
        when(mockSession.getUrl()).thenReturn("http://mock-url");
        when(mockSession.getPaymentIntent()).thenReturn("intent");

        try (MockedStatic<Session> sessionMocked = mockStatic(Session.class)) {
            sessionMocked.when(() -> Session.create(any(SessionCreateParams.class))).thenReturn(mockSession);
            CompraResponseDto response = compraService.iniciarCompra(request, "cliente@mail.com", TipoDispositivo.WEB);
            assertNotNull(response);
            assertEquals("session_id", response.getSessionId());
            assertEquals("http://mock-url", response.getSessionUrl());
            verify(compraRepository).save(any(Compra.class));

            ArgumentCaptor<Compra> compraCaptor = ArgumentCaptor.forClass(Compra.class);
            verify(compraRepository).save(compraCaptor.capture());
            Compra compraGuardada = compraCaptor.getValue();
            assertEquals(0, compraGuardada.getPrecioOriginal().compareTo(BigDecimal.valueOf(2000)));
        }
    }

    @Test
    void testIniciarCompraPorJubiladoAplicaDescuento() throws Exception {
        Environment mockEnv = mock(Environment.class);
        when(mockEnv.getRequiredProperty("URL_FRONT")).thenReturn("https://mock.front");
        ConfigUtils.env = mockEnv;

        Cliente cliente = crearClienteActivo(1L, "jubi@mail.com");
        cliente.setSituacionLaboral(TipoCategoriaCliente.JUBILADO);

        CompraRequestDto request = crearCompraRequestSimple(1L, 100L, List.of(1));

        Parada origen = crearParada(crearLocalidad(10L, "Rivera", TipoDepartamento.RIVERA), 1);
        Parada destino = crearParada(crearLocalidad(20L, "Montevideo", TipoDepartamento.MONTEVIDEO), 2);
        Viaje viaje = crearViaje(100L, List.of(origen, destino), true);
        ViajeAsiento viajeAsiento = crearViajeAsiento(viaje, 1);

        when(usuarioRepository.findByEmailAndActivoTrue("jubi@mail.com"))
                .thenReturn(Optional.of(cliente));
        when(viajeRepository.findById(100L)).thenReturn(Optional.of(viaje));
        when(viajeAsientoRepository.findAndLockDisponibles(100L, List.of(1)))
                .thenReturn(List.of(viajeAsiento));
        when(configuracionSistemaService.getValorConfiguracionInt("limite_pasajes", 5)).thenReturn(5);
        when(configuracionSistemaService.getValorConfiguracionInt("descuento_jubilado", 0)).thenReturn(30);

        Session mockSession = mock(Session.class);
        when(mockSession.getId()).thenReturn("session_id");
        when(mockSession.getUrl()).thenReturn("http://mock-url");
        when(mockSession.getPaymentIntent()).thenReturn("intent");

        try (MockedStatic<Session> sessionMocked = mockStatic(Session.class)) {
            sessionMocked.when(() -> Session.create(any(SessionCreateParams.class))).thenReturn(mockSession);
            CompraResponseDto response = compraService.iniciarCompra(request, "jubi@mail.com", TipoDispositivo.WEB);
            assertNotNull(response);
            assertEquals("session_id", response.getSessionId());
            assertEquals("http://mock-url", response.getSessionUrl());
            verify(compraRepository).save(any(Compra.class));

            ArgumentCaptor<Compra> compraCaptor = ArgumentCaptor.forClass(Compra.class);
            verify(compraRepository).save(compraCaptor.capture());
            Compra compraGuardada = compraCaptor.getValue();
            assertEquals(0, compraGuardada.getPrecioOriginal().compareTo(BigDecimal.valueOf(700)));}
    }

    @Test
    void testIniciarCompraPorOtroAplicaDescuento() throws Exception {
        Environment mockEnv = mock(Environment.class);
        when(mockEnv.getRequiredProperty("URL_FRONT")).thenReturn("https://mock.front");
        ConfigUtils.env = mockEnv;

        Cliente cliente = crearClienteActivo(1L, "jubi@mail.com");
        cliente.setSituacionLaboral(TipoCategoriaCliente.OTRO);

        CompraRequestDto request = crearCompraRequestSimple(1L, 100L, List.of(1));

        Parada origen = crearParada(crearLocalidad(10L, "Rivera", TipoDepartamento.RIVERA), 1);
        Parada destino = crearParada(crearLocalidad(20L, "Montevideo", TipoDepartamento.MONTEVIDEO), 2);
        Viaje viaje = crearViaje(100L, List.of(origen, destino), true);
        ViajeAsiento viajeAsiento = crearViajeAsiento(viaje, 1);

        when(usuarioRepository.findByEmailAndActivoTrue("jubi@mail.com"))
                .thenReturn(Optional.of(cliente));
        when(viajeRepository.findById(100L)).thenReturn(Optional.of(viaje));
        when(viajeAsientoRepository.findAndLockDisponibles(100L, List.of(1)))
                .thenReturn(List.of(viajeAsiento));
        when(configuracionSistemaService.getValorConfiguracionInt("limite_pasajes", 5)).thenReturn(5);

        Session mockSession = mock(Session.class);
        when(mockSession.getId()).thenReturn("session_id");
        when(mockSession.getUrl()).thenReturn("http://mock-url");
        when(mockSession.getPaymentIntent()).thenReturn("intent");

        try (MockedStatic<Session> sessionMocked = mockStatic(Session.class)) {
            sessionMocked.when(() -> Session.create(any(SessionCreateParams.class))).thenReturn(mockSession);
            CompraResponseDto response = compraService.iniciarCompra(request, "jubi@mail.com", TipoDispositivo.WEB);
            assertNotNull(response);
            assertEquals("session_id", response.getSessionId());
            assertEquals("http://mock-url", response.getSessionUrl());
            verify(compraRepository).save(any(Compra.class));

            ArgumentCaptor<Compra> compraCaptor = ArgumentCaptor.forClass(Compra.class);
            verify(compraRepository).save(compraCaptor.capture());
            Compra compraGuardada = compraCaptor.getValue();
            assertEquals(0, compraGuardada.getPrecioOriginal().compareTo(BigDecimal.valueOf(1000)));}
    }

    @Test
    void testIniciarCompraConParadasInvalidas() {
        Cliente cliente = crearClienteActivo(1L, "cliente@mock.com");

        CompraRequestDto request = crearCompraRequestSimple(1L, 100L, List.of(1));

        Parada paradaUnica = crearParada(crearLocalidad(10L, "Rivera", TipoDepartamento.RIVERA), 1);
        Viaje viaje = crearViaje(100L, List.of(paradaUnica), true);

        when(usuarioRepository.findByEmailAndActivoTrue("cliente@mock.com"))
                .thenReturn(Optional.of(cliente));
        when(viajeRepository.findById(100L)).thenReturn(Optional.of(viaje));

        BusinessException ex = assertThrows(BusinessException.class, () -> {
            compraService.iniciarCompra(request, "cliente@mock.com", TipoDispositivo.WEB);
        });
        assertEquals("La localidad 20 no figura como parada del viaje 100", ex.getMessage());
    }

    @Test
    void testIniciarCompraAsientosNoDisponibles() {
        Cliente cliente = crearClienteActivo(1L, "cliente@mock.com");

        CompraRequestDto request = crearCompraRequestSimple(1L, 100L, List.of(1));

        Parada origen = crearParada(crearLocalidad(10L, "Rivera", TipoDepartamento.RIVERA), 1);
        Parada destino = crearParada(crearLocalidad(20L, "Montevideo", TipoDepartamento.MONTEVIDEO), 2);
        Viaje viaje = crearViaje(100L, List.of(origen, destino), true);

        when(usuarioRepository.findByEmailAndActivoTrue("cliente@mock.com"))
                .thenReturn(Optional.of(cliente));
        when(viajeRepository.findById(100L)).thenReturn(Optional.of(viaje));
        when(viajeAsientoRepository.findAndLockDisponibles(100L, List.of(1)))
                .thenReturn(List.of());

        BusinessException ex = assertThrows(BusinessException.class, () -> {
            compraService.iniciarCompra(request, "cliente@mock.com", TipoDispositivo.WEB);
        });
        assertEquals("Sólo se pueden reservar 0 asientos por viaje", ex.getMessage());
    }

    @Test
    void testIniciarCompraViajeVueltaInexistente() {
        Cliente cliente = crearClienteActivo(1L, "cliente@mail.com");

        CompraRequestDto request = crearCompraRequestSimple(1L, 100L, List.of(1));
        request.setViajeVueltaId(999L);

        Localidad loc1 = crearLocalidad(10L, "Rivera", TipoDepartamento.RIVERA);
        Localidad loc2 = crearLocalidad(20L, "Montevideo", TipoDepartamento.MONTEVIDEO);
        Parada p1 = crearParada(loc1, 1);
        Parada p2 = crearParada(loc2, 2);
        Viaje ida = crearViaje(100L, List.of(p1, p2), true);

        when(usuarioRepository.findByEmailAndActivoTrue("cliente@mail.com")).thenReturn(Optional.of(cliente));
        when(viajeRepository.findById(100L)).thenReturn(Optional.of(ida));
        when(viajeRepository.findById(999L)).thenReturn(Optional.empty());

        BusinessException ex = assertThrows(BusinessException.class, () -> {
            compraService.iniciarCompra(request, "cliente@mail.com", TipoDispositivo.WEB);
        });

        assertEquals("No existe el viaje de vuelta con id 999", ex.getMessage());
    }

    @Test
    void testIniciarCompraViajeVueltaConFechaPasada() {
        Cliente cliente = crearClienteActivo(1L, "cliente@mail.com");

        CompraRequestDto request = crearCompraRequestSimple(1L, 100L, List.of(1));
        request.setViajeVueltaId(200L);

        Parada p1 = crearParada(crearLocalidad(10L, "Rivera", TipoDepartamento.RIVERA), 1);
        Parada p2 = crearParada(crearLocalidad(20L, "Montevideo", TipoDepartamento.MONTEVIDEO), 2);

        Viaje ida = crearViaje(100L, List.of(p1, p2), true);
        Viaje vuelta = crearViaje(200L, List.of(p2, p1), true);
        vuelta.setFechaHoraSalida(LocalDateTime.now().minusDays(1));

        when(usuarioRepository.findByEmailAndActivoTrue("cliente@mail.com"))
                .thenReturn(Optional.of(cliente));
        when(viajeRepository.findById(100L)).thenReturn(Optional.of(ida));
        when(viajeRepository.findById(200L)).thenReturn(Optional.of(vuelta));

        BusinessException ex = assertThrows(BusinessException.class, () -> {
            compraService.iniciarCompra(request, "cliente@mail.com", TipoDispositivo.WEB);
        });

        assertEquals("El viaje de vuelta con id 200 ya partió o su salida es anterior a la fecha actual", ex.getMessage());
    }

    @Test
    void testIniciarCompraViajeVueltaNoDisponible() {
        Cliente cliente = crearClienteActivo(1L, "cliente@mail.com");

        CompraRequestDto request = crearCompraRequestSimple(1L, 100L, List.of(1));
        request.setViajeVueltaId(200L);

        Parada p1 = crearParada(crearLocalidad(10L, "Rivera", TipoDepartamento.RIVERA), 1);
        Parada p2 = crearParada(crearLocalidad(20L, "Montevideo", TipoDepartamento.MONTEVIDEO), 2);

        Viaje ida = crearViaje(100L, List.of(p1, p2), true);
        Viaje vuelta = crearViaje(200L, List.of(p2, p1), false);

        when(usuarioRepository.findByEmailAndActivoTrue("cliente@mail.com"))
                .thenReturn(Optional.of(cliente));
        when(viajeRepository.findById(100L)).thenReturn(Optional.of(ida));
        when(viajeRepository.findById(200L)).thenReturn(Optional.of(vuelta));

        BusinessException ex = assertThrows(BusinessException.class, () -> {
            compraService.iniciarCompra(request, "cliente@mail.com", TipoDispositivo.WEB);
        });

        assertEquals("El viaje de vuelta con id 200 ya no está disponible para venta", ex.getMessage());
    }

    @Test
    void testIniciarCompraViajeVueltaAntesDeLlegadaIda() {
        Cliente cliente = crearClienteActivo(1L, "cliente@mail.com");

        CompraRequestDto request = crearCompraRequestSimple(1L, 100L, List.of(1));
        request.setViajeVueltaId(200L);

        Parada p1 = crearParada(crearLocalidad(10L, "Rivera", TipoDepartamento.RIVERA), 1);
        Parada p2 = crearParada(crearLocalidad(20L, "Montevideo", TipoDepartamento.MONTEVIDEO), 2);

        Viaje ida = crearViaje(100L, List.of(p1, p2), true);
        ida.setFechaHoraLlegada(LocalDateTime.now().plusHours(4));
        Viaje vuelta = crearViaje(200L, List.of(p2, p1), true);
        vuelta.setFechaHoraSalida(LocalDateTime.now().plusHours(2));

        when(usuarioRepository.findByEmailAndActivoTrue("cliente@mail.com"))
                .thenReturn(Optional.of(cliente));
        when(viajeRepository.findById(100L)).thenReturn(Optional.of(ida));
        when(viajeRepository.findById(200L)).thenReturn(Optional.of(vuelta));

        BusinessException ex = assertThrows(BusinessException.class, () -> {
            compraService.iniciarCompra(request, "cliente@mail.com", TipoDispositivo.WEB);
        });
        assertEquals(
                "La salida de la vuelta (" + vuelta.getFechaHoraSalida() + ") debe ser posterior a la llegada de la ida (" + ida.getFechaHoraLlegada() + ")",
                ex.getMessage()
        );
    }

    @Test
    void testIniciarCompraAsientosParcialmenteReservados() {
        Cliente cliente = crearClienteActivo(1L, "cliente@mock.com");

        CompraRequestDto request = crearCompraRequestSimple(1L, 100L, List.of(1, 2));

        Parada origen = crearParada(crearLocalidad(10L, "Rivera", TipoDepartamento.RIVERA), 1);
        Parada destino = crearParada(crearLocalidad(20L, "Montevideo", TipoDepartamento.MONTEVIDEO), 2);
        Viaje viaje = crearViaje(100L, List.of(origen, destino), true);

        ViajeAsiento asientoDisponible = crearViajeAsiento(viaje, 1);

        when(usuarioRepository.findByEmailAndActivoTrue("cliente@mock.com"))
                .thenReturn(Optional.of(cliente));
        when(viajeRepository.findById(100L)).thenReturn(Optional.of(viaje));
        when(viajeAsientoRepository.findAndLockDisponibles(100L, List.of(1, 2)))
                .thenReturn(List.of(asientoDisponible));
        when(configuracionSistemaService.getValorConfiguracionInt("limite_pasajes", 5)).thenReturn(5);

        BusinessException ex = assertThrows(BusinessException.class, () -> {
            compraService.iniciarCompra(request, "cliente@mock.com", TipoDispositivo.WEB);
        });

        assertEquals("Sólo se pudieron reservar 1 de 2 asientos solicitados", ex.getMessage());
    }

    @Test
    void testIniciarCompraConParadaIdaDestinoAntesQueOrigen() {
        Cliente cliente = crearClienteActivo(1L, "cliente@mail.com");

        CompraRequestDto request = crearCompraRequestSimple(1L, 100L, List.of(1));

        Parada paradaOrigen = crearParada(crearLocalidad(10L, "Rivera", TipoDepartamento.RIVERA), 2);
        Parada paradaDestino = crearParada(crearLocalidad(20L, "Montevideo", TipoDepartamento.MONTEVIDEO), 1);

        Viaje viaje = crearViaje(100L, List.of(paradaOrigen, paradaDestino), true);

        when(usuarioRepository.findByEmailAndActivoTrue("cliente@mail.com"))
                .thenReturn(Optional.of(cliente));
        when(viajeRepository.findById(100L)).thenReturn(Optional.of(viaje));

        BusinessException ex = assertThrows(BusinessException.class, () -> {
            compraService.iniciarCompra(request, "cliente@mail.com", TipoDispositivo.WEB);
        });

        assertEquals("En el viaje de ida, la parada de destino (orden=1) debe ocurrir después de la de origen (orden=2).", ex.getMessage());
    }

    @Test
    void testIniciarCompraConParadaVueltaOrigenDespuesDeDestino() {
        Cliente cliente = crearClienteActivo(1L, "cliente@mail.com");

        CompraRequestDto request = crearCompraRequestSimple(1L, 100L, List.of(1));
        request.setViajeVueltaId(200L);
        request.setAsientosVuelta(List.of(2));
        request.setParadaOrigenVueltaId(20L);
        request.setParadaDestinoVueltaId(10L);

        Parada pIda1 = crearParada(crearLocalidad(10L, "Rivera", TipoDepartamento.RIVERA), 1);
        Parada pIda2 = crearParada(crearLocalidad(20L, "Montevideo", TipoDepartamento.MONTEVIDEO), 2);
        Parada pVuelta1 = crearParada(crearLocalidad(20L, "Montevideo", TipoDepartamento.MONTEVIDEO), 3);
        Parada pVuelta2 = crearParada(crearLocalidad(10L, "Rivera", TipoDepartamento.RIVERA), 1);

        Viaje ida = crearViaje(100L, List.of(pIda1, pIda2), true);
        Viaje vuelta = crearViaje(200L, List.of(pVuelta1, pVuelta2), true);
        vuelta.setFechaHoraSalida(ida.getFechaHoraLlegada().plusHours(1));
        vuelta.setFechaHoraLlegada(ida.getFechaHoraLlegada().plusHours(3));

        when(usuarioRepository.findByEmailAndActivoTrue("cliente@mail.com"))
                .thenReturn(Optional.of(cliente));
        when(viajeRepository.findById(100L)).thenReturn(Optional.of(ida));
        when(viajeRepository.findById(200L)).thenReturn(Optional.of(vuelta));

        BusinessException ex = assertThrows(BusinessException.class, () -> {
            compraService.iniciarCompra(request, "cliente@mail.com", TipoDispositivo.WEB);
        });

        assertEquals("En el viaje de vuelta, la parada de origen (orden=3) debe ocurrir después de la de destino (orden=1).", ex.getMessage());
    }

    @Test
    void testConfirmarCompraExitosa() {
        Cliente cliente = new Cliente();
        cliente.setId(10L);

        Compra compra = new Compra();
        compra.setId(1L);
        compra.setCliente(cliente);
        compra.setEstado(TipoEstadoCompra.PENDIENTE);

        Localidad loc1 = new Localidad();
        loc1.setNombre("Rivera");

        Parada parada = new Parada();
        parada.setLocalidad(loc1);

        Viaje viaje = new Viaje();
        viaje.setId(10L);
        viaje.setParadas(List.of(parada));

        Asiento asiento = new Asiento();
        asiento.setNumero(1);

        ViajeAsiento viajeAsiento = ViajeAsiento.builder()
                .viaje(viaje)
                .asiento(asiento)
                .estado(TipoEstadoAsiento.CONFIRMADO)
                .build();

        Pasaje pasaje = new Pasaje();
        pasaje.setEstadoPasaje(TipoEstadoPasaje.CONFIRMADO);
        pasaje.setViajeAsiento(viajeAsiento);

        compra.setPasajes(List.of(pasaje));

        when(compraRepository.findByOrderId("abc123")).thenReturn(Optional.of(compra));
        when(compraRepository.findById(1L)).thenReturn(Optional.of(compra));
        when(pasajeRepository.findByCompraId(1L)).thenReturn(List.of());
        when(viajeAsientoRepository.saveAllAndFlush(any())).thenReturn(List.of());
        when(pasajeRepository.saveAllAndFlush(any())).thenReturn(List.of());
        when(compraRepository.saveAndFlush(any())).thenReturn(compra);
        when(pdfService.generarPdfCompra(eq(compra), anyMap())).thenReturn("mockPdf".getBytes());

        doNothing().when(notificacionService).enviarTicketAsync(any(), eq(1L), eq(cliente));
        doNothing().when(notificacionService).enviarNotificacionPushAsync(eq(1L), anyString(), anyString());
        doNothing().when(notificacionUsuarioService).guardar(eq(cliente), eq(1L), anyString(), anyString(), any());
        doNothing().when(notificacionPublisher).publish(eq(10L), anyString(), anyString());

        Session mockSession = mock(Session.class);
        when(mockSession.getPaymentStatus()).thenReturn("paid");
        when(mockSession.getPaymentIntent()).thenReturn("pi_123");

        try (MockedStatic<Session> mockedSession = mockStatic(Session.class)) {
            mockedSession.when(() -> Session.retrieve("abc123")).thenReturn(mockSession);

            CompraResponseDto response = compraService.confirmarCompra("abc123");

            assertNotNull(response);
            assertEquals(1L, response.getCompraId());
        }
    }

    @Test
    void testConfirmarCompraExpirada() {
        Compra compra = new Compra();
        compra.setId(1L);
        compra.setOrderId("abc123");
        compra.setEstado(TipoEstadoCompra.PENDIENTE);

        when(compraRepository.findByOrderId("abc123")).thenReturn(Optional.of(compra));

        Session mockSession = mock(Session.class);
        when(mockSession.getStatus()).thenReturn("expired");

        try (MockedStatic<Session> mockedSession = mockStatic(Session.class)) {
            mockedSession.when(() -> Session.retrieve("abc123")).thenReturn(mockSession);

            PaymentFailedException ex = assertThrows(
                    PaymentFailedException.class,
                    () -> compraService.confirmarCompra("abc123")
            );
            assertEquals("El pago fue cancelado. Por favor, inténtalo de nuevo.", ex.getMessage());
        }
    }

    @Test
    void testConfirmarCompraPagoNoConfirmado() {
        Compra compra = new Compra();
        compra.setId(1L);
        compra.setOrderId("abc123");
        compra.setEstado(TipoEstadoCompra.PENDIENTE);

        when(compraRepository.findByOrderId("abc123")).thenReturn(Optional.of(compra));

        Session mockSession = mock(Session.class);
        when(mockSession.getStatus()).thenReturn("open");
        when(mockSession.getPaymentStatus()).thenReturn("unpaid");

        try (MockedStatic<Session> mockedSession = mockStatic(Session.class)) {
            mockedSession.when(() -> Session.retrieve("abc123")).thenReturn(mockSession);

            PaymentFailedException ex = assertThrows(
                    PaymentFailedException.class,
                    () -> compraService.confirmarCompra("abc123")
            );
            assertEquals("Pago aún no confirmado. Por favor, inténtalo de nuevo.", ex.getMessage());
        }
    }

    @Test
    void testConfirmarCompraFallaInterna() {
        Compra compra = new Compra();
        compra.setId(1L);
        compra.setOrderId("abc123");
        compra.setEstado(TipoEstadoCompra.PENDIENTE);

        when(compraRepository.findByOrderId("abc123")).thenReturn(Optional.of(compra));

        try (MockedStatic<Session> mockedSession = mockStatic(Session.class)) {
            mockedSession.when(() -> Session.retrieve("abc123")).thenThrow(new RuntimeException("Stripe API error"));

            InternalServerErrorException ex = assertThrows(
                    InternalServerErrorException.class,
                    () -> compraService.confirmarCompra("abc123")
            );
            assertTrue(ex.getMessage().contains("Hubo un error al intentar confirmar la compra"));
        }
    }

    @Test
    void testConfirmarCompraYaConfirmada() {
        Compra compra = new Compra();
        compra.setId(1L);
        compra.setOrderId("abc123");
        compra.setEstado(TipoEstadoCompra.COMPLETADA);

        when(compraRepository.findByOrderId("abc123")).thenReturn(Optional.of(compra));

        CompraResponseDto response = compraService.confirmarCompra("abc123");

        assertNotNull(response);
        assertEquals(1L, response.getCompraId());
    }

    @Test
    void testConfirmarCompraNoPendiente() {
        Compra compra = new Compra();
        compra.setId(1L);
        compra.setOrderId("abc123");
        compra.setEstado(TipoEstadoCompra.CANCELADA);

        when(compraRepository.findByOrderId("abc123")).thenReturn(Optional.of(compra));

        BusinessException ex = assertThrows(
                BusinessException.class,
                () -> compraService.confirmarCompra("abc123")
        );
        assertEquals("Solo se puede confirmar una compra pendiente.", ex.getMessage());
    }

    @Test
    void testActualizarEstadoYAsientosPorSessionExitoso() {
        Cliente cliente = new Cliente();
        cliente.setId(10L);

        Compra compra = new Compra();
        compra.setId(1L);
        compra.setOrderId("sess123");
        compra.setEstado(TipoEstadoCompra.PENDIENTE);
        compra.setCliente(cliente);

        Localidad loc = new Localidad();
        loc.setNombre("Rivera");

        Parada parada = new Parada();
        parada.setLocalidad(loc);

        Viaje viaje = new Viaje();
        viaje.setId(100L);
        viaje.setParadas(List.of(parada));

        Asiento asiento = new Asiento();
        asiento.setNumero(1);

        ViajeAsiento viajeAsiento = ViajeAsiento.builder()
                .viaje(viaje)
                .asiento(asiento)
                .estado(TipoEstadoAsiento.RESERVADO)
                .build();

        Pasaje pasaje = new Pasaje();
        pasaje.setViajeAsiento(viajeAsiento);
        pasaje.setEstadoPasaje(TipoEstadoPasaje.PENDIENTE);

        compra.setPasajes(List.of(pasaje));

        when(compraRepository.findByOrderId("sess123")).thenReturn(Optional.of(compra));
        when(compraRepository.findById(1L)).thenReturn(Optional.of(compra));
        when(pasajeRepository.findByCompraId(1L)).thenReturn(List.of(pasaje));
        when(viajeAsientoRepository.saveAllAndFlush(any())).thenReturn(List.of(viajeAsiento));
        when(pasajeRepository.saveAllAndFlush(any())).thenReturn(List.of(pasaje));
        when(compraRepository.saveAndFlush(any())).thenReturn(compra);
        when(pdfService.generarPdfCompra(eq(compra), anyMap())).thenReturn("pdf".getBytes());

        doNothing().when(notificacionService).enviarTicketAsync(any(), eq(1L), eq(cliente));
        doNothing().when(notificacionService).enviarNotificacionPushAsync(eq(1L), anyString(), anyString());
        doNothing().when(notificacionUsuarioService).guardar(eq(cliente), eq(1L), anyString(), anyString(), any());
        doNothing().when(notificacionPublisher).publish(eq(10L), anyString(), anyString());

        compraService.actualizarEstadoYAsientosPorSession("sess123", TipoEstadoCompra.COMPLETADA, "intent123");

        assertEquals(TipoEstadoCompra.COMPLETADA, compra.getEstado());
        assertEquals("intent123", compra.getPaymentIntentId());
        assertEquals(TipoEstadoPasaje.CONFIRMADO, pasaje.getEstadoPasaje());
        assertEquals(TipoEstadoAsiento.CONFIRMADO, viajeAsiento.getEstado());
    }

    @Test
    void testActualizarEstadoNoHaceNadaSiEstadoYaEsElMismo() {
        Compra compra = new Compra();
        compra.setId(1L);
        compra.setOrderId("sess123");
        compra.setEstado(TipoEstadoCompra.COMPLETADA);

        when(compraRepository.findByOrderId("sess123")).thenReturn(Optional.of(compra));

        compraService.actualizarEstadoYAsientosPorSession("sess123", TipoEstadoCompra.COMPLETADA, "intent123");

        verify(compraRepository, never()).saveAndFlush(any());
        verify(viajeAsientoRepository, never()).saveAllAndFlush(any());
        verify(pasajeRepository, never()).saveAllAndFlush(any());
        verify(notificacionService, never()).enviarTicketAsync(any(), anyLong(), any());
    }

    @Test
    void testActualizarEstadoNoHaceNadaSiEstadoNoEsPendiente() {
        Compra compra = new Compra();
        compra.setId(1L);
        compra.setOrderId("sess123");
        compra.setEstado(TipoEstadoCompra.CANCELADA);

        when(compraRepository.findByOrderId("sess123")).thenReturn(Optional.of(compra));

        compraService.actualizarEstadoYAsientosPorSession("sess123", TipoEstadoCompra.COMPLETADA, "intent123");

        verify(compraRepository, never()).saveAndFlush(any());
        verify(viajeAsientoRepository, never()).saveAllAndFlush(any());
        verify(pasajeRepository, never()).saveAllAndFlush(any());
        verify(notificacionService, never()).enviarTicketAsync(any(), anyLong(), any());
    }

    @Test
    void testCancelarCompraSesionAbierta() throws Exception {
        Cliente cliente = new Cliente();
        cliente.setId(1L);

        Compra compra = new Compra();
        compra.setId(10L);
        compra.setOrderId("sess123");
        compra.setEstado(TipoEstadoCompra.PENDIENTE);
        compra.setCliente(cliente);

        Localidad localidad = new Localidad();
        localidad.setNombre("Rivera");

        Parada parada = new Parada();
        parada.setLocalidad(localidad);

        Viaje viaje = new Viaje();
        viaje.setId(100L);
        viaje.setParadas(List.of(parada));

        Asiento asiento = new Asiento();
        asiento.setNumero(1);

        ViajeAsiento viajeAsiento = ViajeAsiento.builder()
                .viaje(viaje)
                .asiento(asiento)
                .estado(TipoEstadoAsiento.RESERVADO)
                .build();

        Pasaje pasaje = new Pasaje();
        pasaje.setId(50L);
        pasaje.setEstadoPasaje(TipoEstadoPasaje.PENDIENTE);
        pasaje.setViajeAsiento(viajeAsiento);
        pasaje.setCompra(compra);

        compra.setPasajes(List.of(pasaje));

        when(compraRepository.findByOrderId("sess123")).thenReturn(Optional.of(compra));
        when(pasajeRepository.findByCompraId(10L)).thenReturn(List.of(pasaje));

        doNothing().when(notificacionService).sendCompraCanceladaEmail(any(), any(), any());
        doNothing().when(notificacionService).enviarNotificacionPushAsync(anyLong(), any(), any());
        doNothing().when(notificacionUsuarioService).guardar(any(), anyLong(), any(), any(), any());
        doNothing().when(notificacionPublisher).publish(anyLong(), any(), any());

        Session mockSession = mock(Session.class);
        when(mockSession.getPaymentStatus()).thenReturn("unpaid");
        when(mockSession.getStatus()).thenReturn("open");
        doAnswer(invocation -> null).when(mockSession).expire();

        try (MockedStatic<Session> sessionMocked = mockStatic(Session.class)) {
            sessionMocked.when(() -> Session.retrieve("sess123")).thenReturn(mockSession);

            CompraResponseDto response = compraService.cancelarCompra("sess123", TipoCancelacionCompra.MANUAL);
            assertNotNull(response);
            assertEquals(10L, response.getCompraId());
            assertEquals(TipoEstadoCompra.CANCELADA, compra.getEstado());
            assertEquals(TipoEstadoPasaje.CANCELADO, pasaje.getEstadoPasaje());
            assertEquals(TipoEstadoAsiento.DISPONIBLE, viajeAsiento.getEstado());

            verify(compraRepository).save(compra);
            verify(pasajeRepository).saveAll(List.of(pasaje));
            verify(viajeAsientoRepository).saveAll(List.of(viajeAsiento));
        }
    }

    @Test
    void testCancelarCompraYaPagada() throws Exception {
        Compra compra = new Compra();
        compra.setId(10L);
        compra.setOrderId("sess123");
        compra.setEstado(TipoEstadoCompra.PENDIENTE);
        compra.setCliente(new Cliente());

        when(compraRepository.findByOrderId("sess123")).thenReturn(Optional.of(compra));

        Session mockSession = mock(Session.class);
        when(mockSession.getPaymentStatus()).thenReturn("paid");

        try (MockedStatic<Session> sessionMocked = mockStatic(Session.class)) {
            sessionMocked.when(() -> Session.retrieve("sess123")).thenReturn(mockSession);

            PaymentFailedException ex = assertThrows(PaymentFailedException.class, () -> {
                compraService.cancelarCompra("sess123", TipoCancelacionCompra.MANUAL);
            });

            assertTrue(ex.getMessage().contains("El pago ya se completó. Para revertir, inicie un reembolso."));
        }
    }

    @Test
    void testCancelarCompraYaCancelada() throws Exception {
        Compra compra = new Compra();
        compra.setId(10L);
        compra.setOrderId("sess123");
        compra.setEstado(TipoEstadoCompra.CANCELADA);
        compra.setCliente(new Cliente());

        when(compraRepository.findByOrderId("sess123")).thenReturn(Optional.of(compra));

        CompraResponseDto response = compraService.cancelarCompra("sess123", TipoCancelacionCompra.MANUAL);

        assertNotNull(response);
        assertEquals(10L, response.getCompraId());
    }

    @Test
    void testCancelarCompraSesionExpirada() throws Exception {
        Cliente cliente = new Cliente();
        cliente.setId(1L);

        Compra compra = new Compra();
        compra.setId(10L);
        compra.setOrderId("sess123");
        compra.setEstado(TipoEstadoCompra.PENDIENTE);
        compra.setCliente(cliente);

        Localidad localidad = new Localidad();
        localidad.setNombre("Rivera");

        Parada parada = new Parada();
        parada.setLocalidad(localidad);

        Viaje viaje = new Viaje();
        viaje.setId(100L);
        viaje.setParadas(List.of(parada));

        Asiento asiento = new Asiento();
        asiento.setNumero(1);

        ViajeAsiento viajeAsiento = ViajeAsiento.builder()
                .viaje(viaje)
                .asiento(asiento)
                .estado(TipoEstadoAsiento.RESERVADO)
                .build();

        Pasaje pasaje = new Pasaje();
        pasaje.setId(50L);
        pasaje.setEstadoPasaje(TipoEstadoPasaje.PENDIENTE);
        pasaje.setViajeAsiento(viajeAsiento);
        pasaje.setCompra(compra);

        compra.setPasajes(List.of(pasaje));

        when(compraRepository.findByOrderId("sess123")).thenReturn(Optional.of(compra));
        when(pasajeRepository.findByCompraId(10L)).thenReturn(List.of(pasaje));

        Session mockSession = mock(Session.class);
        when(mockSession.getPaymentStatus()).thenReturn("unpaid");
        when(mockSession.getStatus()).thenReturn("expired");

        try (MockedStatic<Session> sessionMocked = mockStatic(Session.class)) {
            sessionMocked.when(() -> Session.retrieve("sess123")).thenReturn(mockSession);

            CompraResponseDto response = compraService.cancelarCompra("sess123", TipoCancelacionCompra.MANUAL);
            assertNotNull(response);
            assertEquals(10L, response.getCompraId());
            assertEquals(TipoEstadoCompra.CANCELADA, compra.getEstado());
            assertEquals(TipoEstadoPasaje.CANCELADO, pasaje.getEstadoPasaje());
            assertEquals(TipoEstadoAsiento.DISPONIBLE, viajeAsiento.getEstado());

            verify(compraRepository).save(compra);
            verify(pasajeRepository).saveAll(List.of(pasaje));
            verify(viajeAsientoRepository).saveAll(List.of(viajeAsiento));
        }
    }

    @Test
    void testCancelarCompraNoPendiente() {
        Compra compra = new Compra();
        compra.setId(10L);
        compra.setOrderId("sess123");
        compra.setEstado(TipoEstadoCompra.COMPLETADA);

        when(compraRepository.findByOrderId("sess123")).thenReturn(Optional.of(compra));

        BusinessException ex = assertThrows(BusinessException.class, () -> {
            compraService.cancelarCompra("sess123", TipoCancelacionCompra.MANUAL);
        });

        assertTrue(ex.getMessage().contains("Solo se puede cancelar una compra pendiente."));
    }

    @Test
    void testCancelarCompraErrorStripe() throws Exception {
        Compra compra = new Compra();
        compra.setId(10L);
        compra.setOrderId("sess123");
        compra.setEstado(TipoEstadoCompra.PENDIENTE);
        compra.setCliente(new Cliente());

        when(compraRepository.findByOrderId("sess123")).thenReturn(Optional.of(compra));

        try (MockedStatic<Session> sessionMocked = mockStatic(Session.class)) {
            sessionMocked.when(() -> Session.retrieve("sess123")).thenThrow(new ApiConnectionException("Error"));

            InternalServerErrorException ex = assertThrows(InternalServerErrorException.class, () -> {
                compraService.cancelarCompra("sess123", TipoCancelacionCompra.MANUAL);
            });

            assertTrue(ex.getMessage().contains("Error al comunicarse con Stripe: Error"));
        }
    }

    @Test
    void testCancelarCompraPorSessionPendiente() {
        Cliente cliente = new Cliente();
        cliente.setId(1L);

        Compra compra = new Compra();
        compra.setId(10L);
        compra.setOrderId("sess123");
        compra.setEstado(TipoEstadoCompra.PENDIENTE);
        compra.setCliente(cliente);

        Localidad localidad = new Localidad();
        localidad.setNombre("Rivera");

        Parada parada = new Parada();
        parada.setLocalidad(localidad);

        Viaje viaje = new Viaje();
        viaje.setId(100L);
        viaje.setParadas(List.of(parada));

        Asiento asiento = new Asiento();
        asiento.setNumero(1);

        ViajeAsiento viajeAsiento = ViajeAsiento.builder()
                .viaje(viaje)
                .asiento(asiento)
                .estado(TipoEstadoAsiento.RESERVADO)
                .build();

        Pasaje pasaje = new Pasaje();
        pasaje.setId(50L);
        pasaje.setEstadoPasaje(TipoEstadoPasaje.PENDIENTE);
        pasaje.setViajeAsiento(viajeAsiento);
        pasaje.setCompra(compra);

        compra.setPasajes(List.of(pasaje));

        when(compraRepository.findByOrderId("sess123")).thenReturn(Optional.of(compra));
        when(pasajeRepository.findByCompraId(10L)).thenReturn(List.of(pasaje));

        doNothing().when(notificacionService).sendCompraCanceladaEmail(any(), any(), any());
        doNothing().when(notificacionService).enviarNotificacionPushAsync(anyLong(), any(), any());
        doNothing().when(notificacionUsuarioService).guardar(any(), anyLong(), any(), any(), any());
        doNothing().when(notificacionPublisher).publish(anyLong(), any(), any());

        compraService.cancelarCompraPorSession("sess123");

        assertEquals(TipoEstadoCompra.CANCELADA, compra.getEstado());
        assertEquals(TipoEstadoPasaje.CANCELADO, pasaje.getEstadoPasaje());
        assertEquals(TipoEstadoAsiento.DISPONIBLE, viajeAsiento.getEstado());

        verify(compraRepository).save(compra);
        verify(pasajeRepository).saveAll(List.of(pasaje));
        verify(viajeAsientoRepository).saveAll(List.of(viajeAsiento));
    }

    @Test
    void testCancelarCompraPorSessionNoCancelaSiYaEstaCanceladaOReembolsada() {
        for (TipoEstadoCompra estado : List.of(TipoEstadoCompra.CANCELADA, TipoEstadoCompra.REEMBOLSADA)) {
            Compra compra = new Compra();
            compra.setId(10L);
            compra.setOrderId("sess123");
            compra.setEstado(estado);
            compra.setCliente(new Cliente());

            when(compraRepository.findByOrderId("sess123")).thenReturn(Optional.of(compra));

            compraService.cancelarCompraPorSession("sess123");

            verify(compraRepository, never()).save(any());
            verify(pasajeRepository, never()).saveAll(any());
            verify(viajeAsientoRepository, never()).saveAll(any());
            verify(notificacionService, never()).sendCompraCanceladaEmail(any(), any(), any());
        }
    }

    @Test
    void testHistorialComprasClienteConFechas() throws AccessDeniedException {
        Cliente usuario = new Cliente();
        usuario.setId(1L);
        usuario.setRol(TipoRol.CLIENTE);

        FiltroBusquedaCompraDto filtro = new FiltroBusquedaCompraDto();
        filtro.setFechaDesde(LocalDate.of(2024, 1, 1).atStartOfDay().toLocalDate());
        filtro.setFechaHasta(LocalDate.of(2024, 12, 31).atStartOfDay().toLocalDate());
        filtro.setEstados(List.of(TipoEstadoCompra.COMPLETADA));
        filtro.setMontoMin(BigDecimal.valueOf(100));
        filtro.setMontoMax(BigDecimal.valueOf(1000));

        Compra compra = new Compra();
        compra.setId(100L);
        compra.setCliente(usuario);
        compra.setPrecioOriginal(BigDecimal.TEN);

        Pasaje pasaje = new Pasaje();
        pasaje.setId(1L);
        compra.setPasajes(List.of(pasaje));

        Page<Compra> page = new PageImpl<>(List.of(compra));

        when(usuarioRepository.findByEmail("cliente@mail.com")).thenReturn(Optional.of(usuario));
        when(compraRepository.buscarPorClienteConFiltros(eq(1L), any(), any(), any(), any(), any(), any()))
                .thenReturn(page);

        Page<CompraDto> result = compraService.obtenerHistorialCompras(
                1L, "cliente@mail.com", filtro, PageRequest.of(0, 10));

        assertEquals(1, result.getTotalElements());
    }

    @Test
    void testHistorialComprasClienteSinFechas() throws AccessDeniedException {
        Cliente usuario = new Cliente();
        usuario.setId(1L);
        usuario.setRol(TipoRol.CLIENTE);

        FiltroBusquedaCompraDto filtro = new FiltroBusquedaCompraDto();
        filtro.setEstados(List.of(TipoEstadoCompra.PENDIENTE));
        filtro.setMontoMin(BigDecimal.valueOf(50));
        filtro.setMontoMax(BigDecimal.valueOf(500));

        Compra compra = new Compra();
        compra.setId(100L);
        compra.setCliente(usuario);
        compra.setPrecioOriginal(BigDecimal.TEN);

        Pasaje pasaje = new Pasaje();
        pasaje.setId(1L);
        compra.setPasajes(List.of(pasaje));

        Page<Compra> page = new PageImpl<>(List.of(compra));

        when(usuarioRepository.findByEmail("cliente@mail.com")).thenReturn(Optional.of(usuario));
        when(compraRepository.buscarPorClienteConFiltros(eq(1L), any(), any(), any(), any(), any(), any()))
                .thenReturn(page);

        Page<CompraDto> result = compraService.obtenerHistorialCompras(
                1L, "cliente@mail.com", filtro, PageRequest.of(0, 10));

        assertEquals(1, result.getContent().size());
    }

    @Test
    void testObtenerComprasConFechas() {
        Cliente usuario = new Cliente();
        usuario.setId(1L);
        usuario.setRol(TipoRol.CLIENTE);

        Compra compra = new Compra();
        compra.setId(1L);
        compra.setCliente(usuario);
        compra.setPrecioOriginal(BigDecimal.valueOf(1000));
        compra.setPasajes(List.of(new Pasaje()));

        Page<Compra> page = new PageImpl<>(List.of(compra));

        FiltroBusquedaCompraDto filtro = new FiltroBusquedaCompraDto();
        filtro.setFechaDesde(LocalDate.now().minusDays(10).atStartOfDay().toLocalDate());
        filtro.setFechaHasta(LocalDate.now().atStartOfDay().toLocalDate());

        when(compraRepository.buscaConFiltros(
                any(), any(), any(), any(), any(), any(Pageable.class)
        )).thenReturn(page);

        Page<CompraDto> result = compraService.obtenerCompras(filtro, Pageable.unpaged());

        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        assertEquals(1L, result.getContent().get(0).getId());
    }

    @Test
    void testObtenerComprasSinFechas() {
        Cliente usuario = new Cliente();
        usuario.setId(1L);
        usuario.setRol(TipoRol.CLIENTE);

        Compra compra = new Compra();
        compra.setId(1L);
        compra.setCliente(usuario);
        compra.setPrecioOriginal(BigDecimal.valueOf(1000));
        compra.setPasajes(List.of(new Pasaje()));

        Page<Compra> page = new PageImpl<>(List.of(compra));

        FiltroBusquedaCompraDto filtro = new FiltroBusquedaCompraDto();
        filtro.setFechaDesde(null);
        filtro.setFechaHasta(null);

        when(compraRepository.buscaConFiltros(
                any(), any(), any(), any(), any(), any(Pageable.class)
        )).thenReturn(page);

        Page<CompraDto> result = compraService.obtenerCompras(filtro, Pageable.unpaged());

        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        assertEquals(1L, result.getContent().get(0).getId());
    }

    @Test
    void testEnviarRecordatorioViaje() {
        Cliente cliente = new Cliente();
        cliente.setId(1L);

        Localidad origenLoc = new Localidad();
        origenLoc.setNombre("Rivera");
        origenLoc.setDepartamento(TipoDepartamento.RIVERA);

        Localidad destinoLoc = new Localidad();
        destinoLoc.setNombre("Montevideo");
        destinoLoc.setDepartamento(TipoDepartamento.MONTEVIDEO);

        Parada paradaOrigen = new Parada();
        paradaOrigen.setLocalidad(origenLoc);

        Parada paradaDestino = new Parada();
        paradaDestino.setLocalidad(destinoLoc);

        Viaje viaje = new Viaje();
        viaje.setId(100L);
        viaje.setFechaHoraSalida(LocalDateTime.of(2025, 7, 1, 10, 30));

        Asiento asiento = new Asiento();
        asiento.setNumero(1);

        ViajeAsiento viajeAsiento = ViajeAsiento.builder()
                .viaje(viaje)
                .asiento(asiento)
                .estado(TipoEstadoAsiento.CONFIRMADO)
                .build();

        Pasaje pasaje = new Pasaje();
        pasaje.setEstadoPasaje(TipoEstadoPasaje.CONFIRMADO);
        pasaje.setViajeAsiento(viajeAsiento);
        pasaje.setParadaOrigen(paradaOrigen);
        pasaje.setParadaDestino(paradaDestino);

        Compra compra = new Compra();
        compra.setId(999L);
        compra.setCliente(cliente);
        compra.setPasajes(List.of(pasaje));

        compraService.enviarRecordatorioViaje(compra, 100L);

        verify(notificacionService).sendReminderViajeAsync(compra, List.of(pasaje));
        verify(notificacionService).enviarNotificacionPushAsync(eq(999L), contains("Recordatorio"), contains("sale el"));
        verify(notificacionUsuarioService).guardar(eq(cliente), eq(999L), any(), any(), eq(TipoNotificacion.CIERRE_VENTA));
        verify(notificacionPublisher).publish(eq(1L), any(), any());
    }

    @Test
    void testEnviarRecordatorioViajeSinPasajesConfirmados() {
        Cliente cliente = new Cliente();
        cliente.setId(1L);

        Viaje viaje = new Viaje();
        viaje.setId(200L);

        ViajeAsiento viajeAsiento = ViajeAsiento.builder()
                .viaje(viaje)
                .asiento(new Asiento())
                .estado(TipoEstadoAsiento.RESERVADO)
                .build();

        Pasaje pasaje = new Pasaje();
        pasaje.setEstadoPasaje(TipoEstadoPasaje.PENDIENTE);
        pasaje.setViajeAsiento(viajeAsiento);

        Compra compra = new Compra();
        compra.setId(999L);
        compra.setCliente(cliente);
        compra.setPasajes(List.of(pasaje));

        compraService.enviarRecordatorioViaje(compra, 100L);

        verifyNoInteractions(notificacionService);
        verifyNoInteractions(notificacionUsuarioService);
        verifyNoInteractions(notificacionPublisher);
    }

    @Test
    void testNotificarReasignacionOmnibusExitosa() {
        Cliente cliente = new Cliente();
        cliente.setId(1L);

        Localidad origenLoc = new Localidad();
        origenLoc.setNombre("Rivera");
        origenLoc.setDepartamento(TipoDepartamento.RIVERA);

        Localidad destinoLoc = new Localidad();
        destinoLoc.setNombre("Montevideo");
        destinoLoc.setDepartamento(TipoDepartamento.MONTEVIDEO);

        Parada paradaOrigen = new Parada();
        paradaOrigen.setLocalidad(origenLoc);

        Parada paradaDestino = new Parada();
        paradaDestino.setLocalidad(destinoLoc);

        Viaje viaje = new Viaje();
        viaje.setId(100L);
        viaje.setFechaHoraSalida(LocalDateTime.of(2025, 7, 20, 8, 0));

        Asiento asiento = new Asiento();
        asiento.setNumero(5);

        ViajeAsiento viajeAsiento = ViajeAsiento.builder()
                .viaje(viaje)
                .asiento(asiento)
                .estado(TipoEstadoAsiento.CONFIRMADO)
                .build();

        Pasaje pasaje = new Pasaje();
        pasaje.setEstadoPasaje(TipoEstadoPasaje.CONFIRMADO);
        pasaje.setViajeAsiento(viajeAsiento);
        pasaje.setParadaOrigen(paradaOrigen);
        pasaje.setParadaDestino(paradaDestino);

        Compra compra = new Compra();
        compra.setId(99L);
        compra.setCliente(cliente);
        compra.setPasajes(List.of(pasaje));

        compraService.notificarReasignacionOmnibus(compra, 100L);

        verify(notificacionService).sendReasignacionCompraEmailAsync(compra, List.of(pasaje));
        verify(notificacionService).enviarNotificacionPushAsync(eq(99L), contains("Reasignación"), contains("Rivera"));
        verify(notificacionUsuarioService).guardar(eq(cliente), eq(99L), contains("Reasignación"), anyString(), eq(TipoNotificacion.REASIGNACION));
        verify(notificacionPublisher).publish(eq(cliente.getId()), contains("Reasignación"), anyString());
    }

    @Test
    void testObtenerDetalleCompraExitoso() throws Exception {
        Usuario actor = new Cliente();
        actor.setId(1L);
        actor.setRol(TipoRol.CLIENTE);
        actor.setEmail("cliente@test.com");

        Cliente cliente = new Cliente();
        cliente.setId(1L);

        Compra compra = new Compra();
        compra.setId(100L);
        compra.setCliente(cliente);
        compra.setFechaCompra(LocalDateTime.now());
        compra.setPrecioActual(new BigDecimal("1500"));
        compra.setPrecioOriginal(new BigDecimal("1800"));
        compra.setEstado(TipoEstadoCompra.COMPLETADA);

        Pasaje pasaje = new Pasaje();
        pasaje.setId(99L);
        compra.setPasajes(List.of(pasaje));

        when(compraRepository.findById(100L)).thenReturn(Optional.of(compra));
        when(usuarioRepository.findByEmail("cliente@test.com")).thenReturn(Optional.of(actor));

        PasajeDto dtoMock = PasajeDto.builder().id(99L).build();
        try (MockedStatic<DtoService> mockDtoService = mockStatic(DtoService.class)) {
            mockDtoService.when(() -> DtoService.pasajeToDto(pasaje)).thenReturn(dtoMock);

            DetalleCompraDto result = compraService.obtenerDetalleCompra(100L, "cliente@test.com");

            assertNotNull(result);
            assertEquals(100L, result.getId());
            assertEquals(1, result.getCantidadPasajes());
            assertEquals(dtoMock, result.getPasajes().get(0));
        }
    }

    @Test
    void testObtenerDetalleCompraNoAutorizado() {
        Usuario actor = new Cliente();
        actor.setId(99L);
        actor.setRol(TipoRol.CLIENTE);
        actor.setEmail("actor@test.com");

        Cliente cliente = new Cliente();
        cliente.setId(1L);

        Compra compra = new Compra();
        compra.setId(100L);
        compra.setCliente(cliente);

        when(compraRepository.findById(100L)).thenReturn(Optional.of(compra));
        when(usuarioRepository.findByEmail("actor@test.com")).thenReturn(Optional.of(actor));

        AccessDeniedException ex = assertThrows(AccessDeniedException.class, () -> {
            compraService.obtenerDetalleCompra(100L, "actor@test.com");
        });

        assertTrue(ex.getMessage().contains("No autorizado"));
    }

    @Test
    void testGenerarPdfCompraExitoso() throws Exception {
        Cliente cliente = crearClienteActivo(1L, "cliente@test.com");

        Usuario usuario = new Cliente();
        usuario.setId(1L);
        usuario.setEmail("cliente@test.com");
        usuario.setRol(TipoRol.CLIENTE);

        Localidad origen = crearLocalidad(10L, "Rivera", TipoDepartamento.RIVERA);
        Localidad destino = crearLocalidad(20L, "Montevideo", TipoDepartamento.MONTEVIDEO);
        Parada paradaOrigen = crearParada(origen, 1);
        Parada paradaDestino = crearParada(destino, 2);

        Viaje viaje = crearViaje(10L, List.of(paradaOrigen, paradaDestino), true);

        ViajeAsiento viajeAsiento = crearViajeAsiento(viaje, 5);

        Pasaje pasaje = new Pasaje();
        pasaje.setId(1L);
        pasaje.setEstadoPasaje(TipoEstadoPasaje.CONFIRMADO);
        pasaje.setViajeAsiento(viajeAsiento);
        pasaje.setParadaOrigen(paradaOrigen);
        pasaje.setParadaDestino(paradaDestino);

        Compra compra = new Compra();
        compra.setId(100L);
        compra.setCliente(cliente);
        compra.setEstado(TipoEstadoCompra.COMPLETADA);
        compra.setPasajes(List.of(pasaje));

        when(compraRepository.findById(100L)).thenReturn(Optional.of(compra));
        when(usuarioRepository.findByEmail("cliente@test.com")).thenReturn(Optional.of(usuario));
        when(pdfService.generarPdfCompra(eq(compra), anyMap())).thenReturn("mockPdf".getBytes());

        byte[] result = compraService.generarPdfCompra(100L, "cliente@test.com");

        assertNotNull(result);
        assertArrayEquals("mockPdf".getBytes(), result);

        verify(pdfService).generarPdfCompra(eq(compra), anyMap());
    }

    @Test
    void testGenerarPdfCompraNoAutorizado() {
        Cliente cliente = crearClienteActivo(1L, "otro@email.com");

        Usuario actor = new Cliente();
        actor.setId(2L);
        actor.setEmail("cliente@email.com");
        actor.setRol(TipoRol.CLIENTE);

        Compra compra = new Compra();
        compra.setId(100L);
        compra.setCliente(cliente);

        when(compraRepository.findById(100L)).thenReturn(Optional.of(compra));
        when(usuarioRepository.findByEmail("cliente@email.com")).thenReturn(Optional.of(actor));

        assertThrows(AccessDeniedException.class, () ->
                compraService.generarPdfCompra(100L, "cliente@email.com")
        );
    }

    @ParameterizedTest
    @EnumSource(value = TipoEstadoCompra.class, names = { "PENDIENTE", "CANCELADA", "REEMBOLSADA" })
    void testGenerarPdfCompraEstadoInvalido(TipoEstadoCompra estado) {
        Cliente cliente = crearClienteActivo(1L, "cliente@test.com");

        Usuario actor = new Cliente();
        actor.setId(1L);
        actor.setEmail("cliente@test.com");
        actor.setRol(TipoRol.CLIENTE);

        Compra compra = new Compra();
        compra.setId(100L);
        compra.setCliente(cliente);
        compra.setEstado(estado);

        when(compraRepository.findById(100L)).thenReturn(Optional.of(compra));
        when(usuarioRepository.findByEmail("cliente@test.com")).thenReturn(Optional.of(actor));

        BusinessException ex = assertThrows(BusinessException.class, () ->
                compraService.generarPdfCompra(100L, "cliente@test.com")
        );

        assertTrue(ex.getMessage().contains("No se puede generar el PDF del pasaje"));
    }

    @ParameterizedTest
    @ValueSource(strings = { "cantidadPasajes", "totalGastado", "email", "invalido" })
    void testOrdenamientoEstadisticasClientesPorCampo(String ordenarPor) {
        Object[] row = new Object[]{"cliente@mail.com", 5L, BigDecimal.valueOf(2000)};
        List<Object[]> rawData = new ArrayList<>();
        rawData.add(row);

        when(compraRepository.obtenerEstadisticasComprasClientes(any(), any()))
                .thenReturn(rawData);

        Pageable pageable = PageRequest.of(0, 10);
        Page<EstadisticaClienteComprasDto> page = compraService
                .obtenerComprasClientesPageable(null, null, ordenarPor, false, pageable);

        assertEquals(1, page.getTotalElements());
        EstadisticaClienteComprasDto dto = page.getContent().get(0);
        assertEquals("cliente@mail.com", dto.getEmail());
        assertEquals(5L, dto.getCantidadPasajes());
        assertEquals(BigDecimal.valueOf(2000), dto.getTotalGastado());
    }

    @Test
    void testObtenerComprasClientes() {
        Object[] row1 = new Object[] { "maria@mail.com", 4L, BigDecimal.valueOf(2000) };
        Object[] row2 = new Object[] { "lucas@mail.com", 2L, BigDecimal.valueOf(900) };

        List<Object[]> rawData = List.of(row1, row2);
        when(compraRepository.obtenerEstadisticasComprasClientes(any(), any())).thenReturn(rawData);

        List<EstadisticaClienteComprasDto> result = compraService.obtenerComprasClientes(null, null);

        assertNotNull(result);
        assertEquals(2, result.size());

        EstadisticaClienteComprasDto dto1 = result.get(0);
        assertEquals("maria@mail.com", dto1.getEmail());
        assertEquals(4L, dto1.getCantidadPasajes());
        assertEquals(BigDecimal.valueOf(2000), dto1.getTotalGastado());

        EstadisticaClienteComprasDto dto2 = result.get(1);
        assertEquals("lucas@mail.com", dto2.getEmail());
        assertEquals(2L, dto2.getCantidadPasajes());
        assertEquals(BigDecimal.valueOf(900), dto2.getTotalGastado());
    }

    @Test
    void testReembolsarCompraNoExiste() {
        when(compraRepository.findById(99L)).thenReturn(Optional.empty());

        EntityNotFoundException ex = assertThrows(EntityNotFoundException.class, () -> {
            compraService.reembolsarCompra(99L);
        });

        assertEquals("Compra no encontrada: 99", ex.getMessage());
    }

    @Test
    void testReembolsarCompraConPasajesUsados() {
        Compra compra = spy(new Compra());
        compra.setId(1L);
        compra.setEstado(TipoEstadoCompra.COMPLETADA);
        doReturn(true).when(compra).containsPasajesUsados();

        when(compraRepository.findById(1L)).thenReturn(Optional.of(compra));

        BusinessException ex = assertThrows(BusinessException.class, () -> {
            compraService.reembolsarCompra(1L);
        });

        assertEquals("No se puede reembolsar la compra porque contiene pasajes ya usados o cuyo viaje ya cerro su venta. Puede intentar reembolsarlos individualmente.", ex.getMessage());
    }

    @Test
    void testReembolsarCompraExitoso() throws Exception {
        Cliente cliente = new Cliente();
        cliente.setId(1L);

        Viaje viaje = new Viaje();
        viaje.setFechaHoraSalida(LocalDateTime.now().plusDays(1));
        viaje.setVentaDisponible(true);

        ViajeAsiento asiento = ViajeAsiento.builder()
                .viaje(viaje)
                .estado(TipoEstadoAsiento.CONFIRMADO)
                .build();

        Compra compra = new Compra();
        compra.setId(10L);
        compra.setEstado(TipoEstadoCompra.COMPLETADA);
        compra.setPaymentIntentId("pi_123");
        compra.setCliente(cliente);
        compra.setPrecioActual(BigDecimal.valueOf(2000));

        Pasaje pasaje1 = new Pasaje();
        pasaje1.setEstadoPasaje(TipoEstadoPasaje.CONFIRMADO);
        pasaje1.setSubtotal(BigDecimal.valueOf(1000));
        pasaje1.setViajeAsiento(asiento);

        Pasaje pasaje2 = new Pasaje();
        pasaje2.setEstadoPasaje(TipoEstadoPasaje.CONFIRMADO);
        pasaje2.setSubtotal(BigDecimal.valueOf(1000));
        pasaje2.setViajeAsiento(asiento);

        compra.setPasajes(List.of(pasaje1, pasaje2));

        when(compraRepository.findById(10L)).thenReturn(Optional.of(compra));
        when(pasajeService.calcularPenalidadPorPasaje(any())).thenReturn(BigDecimal.valueOf(100));
        when(viajeAsientoRepository.saveAllAndFlush(any())).thenReturn(List.of());
        when(pasajeRepository.saveAllAndFlush(any())).thenReturn(List.of());
        when(compraRepository.saveAndFlush(any())).thenReturn(compra);

        try (MockedStatic<Refund> refundMocked = mockStatic(Refund.class)) {
            Refund mockRefund = mock(Refund.class);
            refundMocked.when(() -> Refund.create(any(RefundCreateParams.class))).thenReturn(mockRefund);

            compraService.reembolsarCompra(10L);
        }

        assertEquals(TipoEstadoCompra.REEMBOLSADA, compra.getEstado());
        assertEquals(BigDecimal.valueOf(200.00).setScale(2), compra.getPrecioActual());
        assertEquals(TipoEstadoAsiento.DISPONIBLE, asiento.getEstado());
        assertEquals(TipoEstadoPasaje.DEVUELTO, pasaje1.getEstadoPasaje());
        assertNotNull(pasaje1.getDevolucion());
        assertEquals(BigDecimal.valueOf(900.00).setScale(2), pasaje1.getDevolucion().getMontoReintegrado());

        assertEquals(TipoEstadoPasaje.DEVUELTO, pasaje2.getEstadoPasaje());
        assertNotNull(pasaje2.getDevolucion());
        assertEquals(BigDecimal.valueOf(900.00).setScale(2), pasaje2.getDevolucion().getMontoReintegrado());

        verify(notificacionService).enviarNotificacionPushAsync(eq(10L), any(), any());
        verify(notificacionService).sendCompraReembolsadaEmail(eq(cliente), eq(compra), eq(BigDecimal.valueOf(1800.00).setScale(2)));
        verify(notificacionUsuarioService).guardar(eq(cliente), eq(10L), any(), any(), eq(TipoNotificacion.DEVOLUCION));
        verify(notificacionPublisher).publish(eq(cliente.getId()), any(), any());
    }

    @Test
    void testReembolsarCompraConEstadoInvalido() {
        Compra compra = new Compra();
        compra.setId(1L);
        compra.setEstado(TipoEstadoCompra.CANCELADA);
        compra.setPasajes(List.of());

        when(compraRepository.findById(1L)).thenReturn(Optional.of(compra));

        BusinessException ex = assertThrows(BusinessException.class, () -> {
            compraService.reembolsarCompra(1L);
        });

        assertEquals("Solo se puede reembolsar una compra COMPLETADA o PARCIALMENTE_REEMBOLSADA", ex.getMessage());
    }

    @Test
    void testReembolsarCompraSinPaymentIntent() {
        Compra compra = new Compra();
        compra.setId(2L);
        compra.setEstado(TipoEstadoCompra.COMPLETADA);
        compra.setPaymentIntentId(null);
        compra.setPasajes(List.of());

        when(compraRepository.findById(2L)).thenReturn(Optional.of(compra));

        BusinessException ex = assertThrows(BusinessException.class, () -> {
            compraService.reembolsarCompra(2L);
        });

        assertEquals("No existe paymentIntent asociado a esta compra", ex.getMessage());
    }

    @Test
    void testReembolsarCompraErrorStripe() throws StripeException {
        Compra compra = new Compra();
        compra.setId(1L);
        compra.setEstado(TipoEstadoCompra.COMPLETADA);
        compra.setPaymentIntentId("pi_test");
        compra.setPrecioActual(BigDecimal.valueOf(1000));

        Viaje viaje = new Viaje();
        viaje.setFechaHoraSalida(LocalDateTime.now().plusDays(1));
        viaje.setVentaDisponible(true);

        ViajeAsiento viajeAsiento = ViajeAsiento.builder()
                .viaje(viaje)
                .estado(TipoEstadoAsiento.CONFIRMADO)
                .build();

        Pasaje pasaje = new Pasaje();
        pasaje.setSubtotal(BigDecimal.valueOf(1000));
        pasaje.setViajeAsiento(viajeAsiento);
        pasaje.setEstadoPasaje(TipoEstadoPasaje.CONFIRMADO);

        compra.setPasajes(List.of(pasaje));

        when(compraRepository.findById(1L)).thenReturn(Optional.of(compra));
        when(pasajeService.calcularPenalidadPorPasaje(pasaje)).thenReturn(BigDecimal.ZERO);

        try (MockedStatic<Refund> refundMock = mockStatic(Refund.class)) {
            refundMock.when(() -> Refund.create(any(RefundCreateParams.class)))
                    .thenThrow(new ApiConnectionException("Stripe error"));

            InternalServerErrorException ex = assertThrows(InternalServerErrorException.class, () -> {
                compraService.reembolsarCompra(1L);
            });

            assertTrue(ex.getMessage().contains("Stripe error"));
        }
    }

    @Test
    void testReembolsarCompraPenalidadTotal() throws Exception {
        Compra compra = new Compra();
        compra.setId(1L);
        compra.setEstado(TipoEstadoCompra.COMPLETADA);
        compra.setPaymentIntentId("pi_123");
        compra.setPrecioActual(BigDecimal.valueOf(100));

        Cliente cliente = new Cliente();
        cliente.setId(10L);
        compra.setCliente(cliente);

        Viaje viaje = new Viaje();
        viaje.setVentaDisponible(true);
        viaje.setFechaHoraSalida(LocalDateTime.now().plusDays(1));

        ViajeAsiento viajeAsiento = ViajeAsiento.builder()
                .viaje(viaje)
                .estado(TipoEstadoAsiento.CONFIRMADO)
                .build();

        Pasaje pasaje = new Pasaje();
        pasaje.setSubtotal(BigDecimal.valueOf(100));
        pasaje.setViajeAsiento(viajeAsiento);
        pasaje.setEstadoPasaje(TipoEstadoPasaje.CONFIRMADO);

        compra.setPasajes(List.of(pasaje));

        when(compraRepository.findById(1L)).thenReturn(Optional.of(compra));
        when(pasajeService.calcularPenalidadPorPasaje(pasaje))
                .thenReturn(BigDecimal.valueOf(100));

        try (MockedStatic<Refund> refundMock = mockStatic(Refund.class)) {
            refundMock.when(() -> Refund.create(any(RefundCreateParams.class)))
                    .thenReturn(mock(Refund.class));

            when(viajeAsientoRepository.saveAllAndFlush(any())).thenReturn(List.of());
            when(pasajeRepository.saveAllAndFlush(any())).thenReturn(List.of());
            when(compraRepository.saveAndFlush(any())).thenReturn(compra);

            doNothing().when(notificacionService).enviarNotificacionPushAsync(anyLong(), anyString(), anyString());
            doNothing().when(notificacionService).sendCompraReembolsadaEmail(any(), any(), any());
            doNothing().when(notificacionUsuarioService).guardar(any(), anyLong(), anyString(), anyString(), any());
            doNothing().when(notificacionPublisher).publish(anyLong(), anyString(), anyString());

            compraService.reembolsarCompra(1L);

            assertEquals(TipoEstadoCompra.REEMBOLSADA, compra.getEstado());
            assertEquals(BigDecimal.valueOf(100), pasaje.getSubtotal());
            assertEquals(BigDecimal.ZERO, pasaje.getDevolucion().getMontoReintegrado().stripTrailingZeros());
            assertEquals(BigDecimal.valueOf(100).setScale(2), compra.getPrecioActual());
            assertEquals(TipoEstadoAsiento.DISPONIBLE, viajeAsiento.getEstado());
            assertEquals(TipoEstadoPasaje.DEVUELTO, pasaje.getEstadoPasaje());
        }
    }

    @Test
    void testReembolsarCompraPenalidadMayorAlTotal() throws Exception {
        Compra compra = new Compra();
        compra.setId(1L);
        compra.setEstado(TipoEstadoCompra.COMPLETADA);
        compra.setPaymentIntentId("pi_123");
        compra.setPrecioActual(BigDecimal.valueOf(100));
        Cliente cliente = new Cliente();
        cliente.setId(10L);
        compra.setCliente(cliente);

        Viaje viaje = new Viaje();
        viaje.setFechaHoraSalida(LocalDateTime.now().plusDays(1));
        viaje.setVentaDisponible(true);

        ViajeAsiento viajeAsiento = ViajeAsiento.builder()
                .viaje(viaje)
                .estado(TipoEstadoAsiento.CONFIRMADO)
                .build();

        Pasaje pasaje = new Pasaje();
        pasaje.setSubtotal(BigDecimal.valueOf(100));
        pasaje.setViajeAsiento(viajeAsiento);
        pasaje.setEstadoPasaje(TipoEstadoPasaje.CONFIRMADO);

        compra.setPasajes(List.of(pasaje));

        when(compraRepository.findById(1L)).thenReturn(Optional.of(compra));
        when(pasajeService.calcularPenalidadPorPasaje(pasaje))
                .thenReturn(BigDecimal.valueOf(150));

        try (MockedStatic<Refund> refundMock = mockStatic(Refund.class)) {
            refundMock.when(() -> Refund.create(any(RefundCreateParams.class)))
                    .thenReturn(mock(Refund.class));

            when(viajeAsientoRepository.saveAllAndFlush(any())).thenReturn(List.of());
            when(pasajeRepository.saveAllAndFlush(any())).thenReturn(List.of());
            when(compraRepository.saveAndFlush(any())).thenReturn(compra);

            doNothing().when(notificacionService).enviarNotificacionPushAsync(anyLong(), anyString(), anyString());
            doNothing().when(notificacionService).sendCompraReembolsadaEmail(any(), any(), any());
            doNothing().when(notificacionUsuarioService).guardar(any(), anyLong(), anyString(), anyString(), any());
            doNothing().when(notificacionPublisher).publish(anyLong(), anyString(), anyString());

            compraService.reembolsarCompra(1L);

            assertEquals(TipoEstadoCompra.REEMBOLSADA, compra.getEstado());
            assertEquals(BigDecimal.valueOf(100), pasaje.getSubtotal());
            assertEquals(BigDecimal.ZERO, pasaje.getDevolucion().getMontoReintegrado().stripTrailingZeros());
            assertEquals(BigDecimal.valueOf(100).setScale(2), compra.getPrecioActual());
            assertEquals(TipoEstadoAsiento.DISPONIBLE, viajeAsiento.getEstado());
            assertEquals(TipoEstadoPasaje.DEVUELTO, pasaje.getEstadoPasaje());
        }
    }
}