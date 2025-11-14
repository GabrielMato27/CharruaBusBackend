package proyecto2025.charruabus.Service;

import proyecto2025.charruabus.Dto.Asiento.AsientoDto;
import proyecto2025.charruabus.Dto.Compra.CompraDto;
import proyecto2025.charruabus.Dto.ConfiguracionSistema.ConfiguracionSistemaDto;
import proyecto2025.charruabus.Dto.Localidad.LocalidadDto;
import proyecto2025.charruabus.Dto.Mantenimiento.MantenimientoDto;
import proyecto2025.charruabus.Dto.MovimientoOmnibus.MovimientoOmnibusDto;
import proyecto2025.charruabus.Dto.Notificacion.NotificacionUsuarioDto;
import proyecto2025.charruabus.Dto.Omnibus.OmnibusConAsientosDto;
import proyecto2025.charruabus.Dto.Omnibus.OmnibusDto;
import proyecto2025.charruabus.Dto.Pasaje.PasajeDto;
import proyecto2025.charruabus.Dto.Usuario.UsuarioDto;
import proyecto2025.charruabus.Dto.Viaje.ParadaDto;
import proyecto2025.charruabus.Model.*;

import java.util.List;

public class DtoService {
    public static UsuarioDto usuarioToDto(Usuario usuario) {
        UsuarioDto.UsuarioDtoBuilder builder = UsuarioDto.builder()
                .id(usuario.getId())
                .email(usuario.getEmail())
                .nombre(usuario.getNombre())
                .apellido(usuario.getApellido())
                .fechaNacimiento(usuario.getFechaNacimiento())
                .documento(usuario.getDocumento())
                .tipoDocumento(usuario.getTipoDocumento())
                .rol(usuario.getRol())
                .activo(usuario.isActivo());

        if (usuario instanceof Cliente cliente) {
            builder.situacionLaboral(cliente.getSituacionLaboral());
        }

        return builder.build();
    }

    public static LocalidadDto localidadToDto(Localidad localidad) {
        return LocalidadDto.builder()
                .id(localidad.getId())
                .nombre(localidad.getNombre())
                .departamento(localidad.getDepartamentoSinGuion())
                .build();
    }

    public static OmnibusDto omnibusToDto(Omnibus omnibus) {
        return OmnibusDto.builder()
                .id(omnibus.getId())
                .matricula(omnibus.getMatricula())
                .capacidad(omnibus.getCantidadAsientos())
                .activo(omnibus.isActivo())
                .build();
    }

    public static MantenimientoDto mantenimientoToDto(Mantenimiento mantenimiento) {
        return MantenimientoDto.builder()
                .idOmnibus(mantenimiento.getMovimiento().getOmnibus().getId())
                .motivo(mantenimiento.getMotivo())
                .fechaInicio(mantenimiento.getMovimiento().getFechaInicio())
                .fechaFin(mantenimiento.getMovimiento().getFechaFin())
                .build();
    }

    public static MovimientoOmnibusDto movimientoOmnibusToDto(MovimientoOmnibus movimientoOmnibus) {
        return MovimientoOmnibusDto.builder()
                .id(movimientoOmnibus.getId())
                .omnibusId(movimientoOmnibus.getOmnibus().getId())
                .fechaHoraSalida(movimientoOmnibus.getFechaInicio())
                .fechaHoraLlegada(movimientoOmnibus.getFechaFin())
                .origenId(movimientoOmnibus.getOrigen() != null ? movimientoOmnibus.getOrigen().getId() : null)
                .destinoId(movimientoOmnibus.getDestino() != null ? movimientoOmnibus.getDestino().getId() : null)
                .origen(movimientoOmnibus.getOrigen() != null ? movimientoOmnibus.getOrigen().getNombreDepartamento() : null)
                .destino(movimientoOmnibus.getDestino() != null ? movimientoOmnibus.getDestino().getNombreDepartamento() : null)
                .tipoMovimientoOmnibus(movimientoOmnibus.getTipo())
                .viajeId(movimientoOmnibus.getViaje() != null ? movimientoOmnibus.getViaje().getId() : null)
                .mantenimientoId(movimientoOmnibus.getMantenimiento() != null ? movimientoOmnibus.getMantenimiento().getId() : null)
                .build();
    }

    public static ConfiguracionSistemaDto configuracionToDto(ConfiguracionSistema e) {
        return ConfiguracionSistemaDto.builder()
                .id(e.getId())
                .nombre(e.getNombre())
                .valorInt(e.getValorInt())
                .valor(e.getValor())
                .build();
    }

    public static OmnibusConAsientosDto omnibusConAsientosToDto(Omnibus omnibus, Localidad ubicacionActual, List<Asiento> asientos) {
        List<AsientoDto> asientoDtos = asientos.stream()
                .map(a -> AsientoDto.builder()
                        .id(a.getId())
                        .numero(a.getNumero())
                        .build()
                )
                .toList();

        return OmnibusConAsientosDto.builder()
                .id(omnibus.getId())
                .matricula(omnibus.getMatricula())
                .capacidad(asientoDtos.size())
                .activo(omnibus.isActivo())
                .ubicacionActual(ubicacionActual.getNombreDepartamento())
                .asientos(asientoDtos)
                .build();
    }

    public static CompraDto compraToDto(Compra compra) {
        return CompraDto.builder()
                .id(compra.getId())
                .estado(compra.getEstado())
                .cantidadPasajes((int) compra.getPasajes().stream().count())
                .clienteId(compra.getCliente().getId())
                .vendedorId(compra.getVendedor() != null ? compra.getVendedor().getId() : null)
                .fechaCompra(compra.getFechaCompra())
                .precioActual(compra.getPrecioActual())
                .precioOriginal(compra.getPrecioOriginal())
                .build();
    }

    public static PasajeDto pasajeToDto(Pasaje pasaje) {
        DevolucionPasaje devolucion = pasaje.getDevolucion();

        return PasajeDto.builder()
                .id(pasaje.getId())
                .compraId(pasaje.getCompra() != null ? pasaje.getCompra().getId() : null)
                .fecha(
                        pasaje.getViajeAsiento() != null && pasaje.getViajeAsiento().getViaje() != null
                                ? pasaje.getParadaOrigen().getHoraProgramada()
                                : null
                )
                .fechaLlegada(
                        pasaje.getViajeAsiento() != null && pasaje.getViajeAsiento().getViaje() != null
                                ? pasaje.getParadaDestino().getHoraProgramada()
                                : null
                )
                .fechaCompra(pasaje.getCompra() != null ? pasaje.getCompra().getFechaCompra() : null)
                .estadoPasaje(pasaje.getEstadoPasaje())
                .numeroAsiento(
                        pasaje.getViajeAsiento() != null && pasaje.getViajeAsiento().getAsiento() != null
                                ? pasaje.getViajeAsiento().getAsiento().getNumero()
                                : null
                )
                .paradaOrigen(
                        pasaje.getParadaOrigen() != null && pasaje.getParadaOrigen().getLocalidad() != null
                                ? pasaje.getParadaOrigen().getLocalidad().getNombreDepartamento()
                                : null
                )
                .paradaDestino(
                        pasaje.getParadaDestino() != null && pasaje.getParadaDestino().getLocalidad() != null
                                ? pasaje.getParadaDestino().getLocalidad().getNombreDepartamento()
                                : null
                )
                .paradaOrigenId(
                        pasaje.getParadaOrigen() != null && pasaje.getParadaOrigen().getLocalidad() != null
                                ? pasaje.getParadaOrigen().getLocalidad().getId()
                                : null
                )
                .paradaDestinoId(
                        pasaje.getParadaDestino() != null && pasaje.getParadaDestino().getLocalidad() != null
                                ? pasaje.getParadaDestino().getLocalidad().getId()
                                : null
                )
                .precio(pasaje.getPrecio())
                .descuento(pasaje.getDescuento())
                .subtotal(pasaje.getSubtotal())
                .montoReintegrado(devolucion != null ? devolucion.getMontoReintegrado() : null)
                .fechaDevolucion(devolucion != null ? devolucion.getFechaDevolucion() : null)
                .fueReembolsado(devolucion != null)
                .build();
    }

    public static ParadaDto paradaToDto(Parada parada) {
        return ParadaDto.builder()
                .id(parada.getId())
                .nombreConDepartamento(parada.getLocalidad().getNombreDepartamento())
                .build();
    }

    public static NotificacionUsuarioDto notificacionUsuarioDto(NotificacionUsuario notificacion) {
        return NotificacionUsuarioDto.builder()
                .id(notificacion.getId())
                .compraId(notificacion.getCompraId())
                .titulo(notificacion.getTitulo())
                .mensaje(notificacion.getMensaje())
                .fecha(notificacion.getFecha())
                .timestamp(notificacion.getTimestamp())
                .leido(notificacion.isLeido())
                .tipo(notificacion.getTipo())
                .build();
    }
}
