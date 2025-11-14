package proyecto2025.charruabus.Service;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import proyecto2025.charruabus.Dto.Asiento.AsientoDto;
import proyecto2025.charruabus.Dto.Viaje.*;
import proyecto2025.charruabus.Exception.BusinessException;
import proyecto2025.charruabus.Exception.WarningException;
import proyecto2025.charruabus.Model.*;
import proyecto2025.charruabus.Repository.*;
import proyecto2025.charruabus.Type.TipoEstadoAsiento;
import proyecto2025.charruabus.Type.TipoEstadoPasaje;
import proyecto2025.charruabus.Type.TipoMovimientoOmnibus;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class ViajeService {
    private final OmnibusRepository omnibusRepository;
    private final MovimientoOmnibusRepository movimientoOmnibusRepository;
    private final ViajeRepository viajeRepository;
    private final ViajeAsientoRepository viajeAsientoRepository;
    private final AsientoRepository asientoRepository;
    private final LocalidadRepository localidadRepository;
    private final PasajeRepository pasajeRepository;
    private final CompraService compraService;

    private static final List<TipoMovimientoOmnibus> TIPOS_VIAJE =
        List.of(TipoMovimientoOmnibus.INICIAL,TipoMovimientoOmnibus.VIAJE,TipoMovimientoOmnibus.EXPRESO);

    @Transactional
    public AltaViajeReponseDto altaViaje(AltaViajeDto dto) {
        // Cargar ómnibus
        Omnibus omnibus = omnibusRepository.findByIdAndActivoTrue(dto.getOmnibusId())
                .orElseThrow(() -> new EntityNotFoundException("Ómnibus no encontrado"));

        // Cargar origen y destino
        Localidad origen = localidadRepository.findById(dto.getOrigenId())
                .orElseThrow(() -> new EntityNotFoundException("Origen no encontrado"));
        Localidad destino = localidadRepository.findById(dto.getDestinoId())
                .orElseThrow(() -> new EntityNotFoundException("Destino no encontrado"));

        // Verificar solapamientos
        List<MovimientoOmnibus> conflictos = movimientoOmnibusRepository
                .findByOmnibusIdAndFechaFinGreaterThanEqualAndFechaInicioLessThanEqual(
                        omnibus.getId(),
                        dto.getFechaHoraSalida(),
                        dto.getFechaHoraLlegada()
                );

        if (!conflictos.isEmpty()) {
            throw new BusinessException("El ómnibus tiene otro viaje o mantenimiento en ese rango de fechas.");
        }

        // Validar que el origen enviado coincida con el destino de ese último movimiento
        MovimientoOmnibus ultimo = movimientoOmnibusRepository
                .findFirstByOmnibusIdAndTipoInAndFechaFinBeforeOrderByFechaFinDesc(
                        dto.getOmnibusId(),
                        TIPOS_VIAJE,
                        dto.getFechaHoraSalida()
                )
                .orElseThrow(() -> new BusinessException("No hay un registro previo para inferir la ubicación del ómnibus"));

        Long destinoAnteriorId = ultimo.getDestino().getId();

        if (!destinoAnteriorId.equals(dto.getOrigenId())) {
            throw new BusinessException(
                    String.format(
                            "Origen inválido: el ómnibus viene de '%s' (ID %d), por lo que el origen del nuevo viaje debe ser esa misma localidad.",
                            ultimo.getDestino().getNombre(),
                            destinoAnteriorId
                    )
            );
        }

        // Chequear inconsistencia de ruta futura
        List<MovimientoOmnibus> futuros = movimientoOmnibusRepository
                .findByOmnibusIdAndTipoInAndFechaInicioAfterAndOrigenIdNotOrderByFechaInicioAsc(
                        omnibus.getId(),
                        TIPOS_VIAJE,
                        dto.getFechaHoraLlegada(),
                        dto.getDestinoId()
                );

        if (!futuros.isEmpty() && !dto.isConfirm()) {
            DateTimeFormatter fmt = DateTimeFormatter
                    .ofPattern("d 'de' MMMM 'de' yyyy 'a las' HH:mm", new Locale("es","ES"));
            MovimientoOmnibus siguiente = futuros.get(0);
            String mensaje = String.format(
                    "Atención: el siguiente viaje (ID %d) inicia el %s en '%s', y su origen no coincide con el destino de este viaje.",
                    siguiente.getId(),
                    siguiente.getFechaInicio().format(fmt),
                    siguiente.getOrigen().getNombre()
            );
            throw new WarningException(mensaje);
        }

        // Ordenar paradas por campo 'orden' y calcular horarios
        List<AltaParadaDto> paradasOrdenadas = dto.getParadas().stream()
                .sorted(Comparator.comparingInt(AltaParadaDto::getOrden))
                .toList();

        int numeroDeParadas = paradasOrdenadas.size();
        // deben ser contiguos de 1 a n
        for (int i = 0; i < numeroDeParadas; i++) {
            if (paradasOrdenadas.get(i).getOrden() != i + 1) {
                throw new BusinessException("Los números de orden de las paradas deben ser consecutivos de 1 a " + numeroDeParadas);
            }
        }
        // primera debe ser origen, última destino
        if (!paradasOrdenadas.get(0).getLocalidadId().equals(dto.getOrigenId())) {
            throw new BusinessException("La primera parada debe coincidir con la localidad de origen");
        }
        if (!paradasOrdenadas.get(numeroDeParadas - 1).getLocalidadId().equals(dto.getDestinoId())) {
            throw new BusinessException("La última parada debe coincidir con la localidad de destino");
        }

        // intermedias no pueden ser origen ni destino
        if (numeroDeParadas > 2) {
            Set<Long> localidadesUnicas = new HashSet<>();
            for (AltaParadaDto paradaDto : paradasOrdenadas) {
                if (!localidadesUnicas.add(paradaDto.getLocalidadId())) {
                    throw new BusinessException("Una misma localidad no puede aparecer más de una vez entre las paradas del viaje");
                }
            }
        }

        BigDecimal precioPorTramo = dto.getPrecio()
                .divide(BigDecimal.valueOf(numeroDeParadas - 1), 2, RoundingMode.HALF_UP);

        BigDecimal limite = BigDecimal.valueOf(200);

        if (precioPorTramo.compareTo(limite) < 0) {
            throw new BusinessException(
                    "El precio por tramo es inferior al mínimo permitido. Aumenta el precio total del viaje y prueba otra vez."
            );
        }

        Duration total = Duration.between(dto.getFechaHoraSalida(), dto.getFechaHoraLlegada());
        int segmentos = paradasOrdenadas.size() - 1;
        Duration intervalo = total.dividedBy(segmentos);

        List<Parada> entidadParadas = new ArrayList<>();
        List<ParadaProgramadaDto> paradasProgramadas = new ArrayList<>();

        for (AltaParadaDto paradaDto : paradasOrdenadas) {
            int idx = paradaDto.getOrden() - 1;
            LocalDateTime horaProgramada = dto.getFechaHoraSalida().plus(intervalo.multipliedBy(idx));

            Localidad localidad = localidadRepository.findById(paradaDto.getLocalidadId())
                    .orElseThrow(() -> new EntityNotFoundException("Parada no encontrada: " + paradaDto.getLocalidadId()));

            entidadParadas.add(Parada.builder()
                    .localidad(localidad)
                    .orden(paradaDto.getOrden())
                    .horaProgramada(horaProgramada)
                    .build()
            );

            paradasProgramadas.add(ParadaProgramadaDto.builder()
                    .localidadId(localidad.getId())
                    .nombreLocalidad(localidad.getNombreDepartamento())
                    .horaProgramada(horaProgramada)
                    .orden(paradaDto.getOrden())
                    .build()
            );
        }

        // Registrar movimiento de tipo VIAJE
        MovimientoOmnibus movimientoOmnibus = MovimientoOmnibus.builder()
                .omnibus(omnibus)
                .tipo(TipoMovimientoOmnibus.VIAJE)
                .fechaInicio(dto.getFechaHoraSalida())
                .fechaFin(dto.getFechaHoraLlegada())
                .origen(origen)
                .destino(destino)
                .build();
        movimientoOmnibus = movimientoOmnibusRepository.save(movimientoOmnibus);

        // Marcar todos los asientos del ómnibus como disponibles para este viaje
        List<Asiento> asientos = asientoRepository.findByOmnibusId(omnibus.getId());

        List<ViajeAsiento> asientoViajes = asientos.stream()
                .map(a -> ViajeAsiento.builder()
                        .asiento(a)
                        .estado(TipoEstadoAsiento.DISPONIBLE)
                        .build()
                )
                .toList();

        // Construir y guardar el Viaje, vinculando el movimiento, asientos y las paradas
        Viaje viaje = Viaje.builder()
                .fechaHoraSalida(dto.getFechaHoraSalida())
                .fechaHoraLlegada(dto.getFechaHoraLlegada())
                .precio(dto.getPrecio())
                .cantidadPasajesVendibles(omnibus.getCantidadAsientos())
                .ventaDisponible(true)
                .movimiento(movimientoOmnibus)
                .paradas(entidadParadas)
                .asientos(asientoViajes)
                .build();

        entidadParadas.forEach(p -> p.setViaje(viaje));
        asientoViajes.forEach(va -> va.setViaje(viaje));
        viajeRepository.save(viaje);

        return AltaViajeReponseDto.builder()
                .fechaHoraSalida(viaje.getFechaHoraSalida())
                .fechaHoraLlegada(viaje.getFechaHoraLlegada())
                .paradas(paradasProgramadas)
                .precioTotal(dto.getPrecio())
                .build();
    }

    public Page<ViajeDisponibleDto> buscarViajesDisponibles(
            FiltroBusquedaViajeDisponibleDto filtro,Pageable pageable
    ) {
        LocalDateTime ahora = LocalDateTime.now();
        LocalDateTime inicio = filtro.getFechaHoraDesde() != null
                ? filtro.getFechaHoraDesde()
                : (filtro.getFechaViaje().isEqual(ahora.toLocalDate())
                ? ahora
                : filtro.getFechaViaje().atStartOfDay());
        LocalDateTime fin = filtro.getFechaViaje().atTime(LocalTime.MAX);

        Page<Viaje> pageViajes = viajeRepository.buscarViajesDisponiblesConFiltros(
                filtro.getIdLocalidadOrigen(),
                filtro.getIdLocalidadDestino(),
                inicio,
                fin,
                filtro.getCantidadPasajes(),
                TipoEstadoAsiento.DISPONIBLE,
                pageable
        );

        // Mapeo cada Viaje → ViajeDisponibleDto
        return pageViajes.map(v -> {
            // Busco la parada de origen y de destino (ya están garantizadas por la consulta,
            // así que no habrá null ni orden incorrecto)
            Parada origen = v.getParadas().stream()
                    .filter(p -> p.getLocalidad().getId().equals(filtro.getIdLocalidadOrigen()))
                    .findFirst().orElseThrow(); // no debería fallar
            Parada destino = v.getParadas().stream()
                    .filter(p -> p.getLocalidad().getId().equals(filtro.getIdLocalidadDestino()))
                    .findFirst().orElseThrow();

            // Calculo los asientos ocupados para mostrar "disponibles" (aunque la consulta ya aplica el filtro):
            long ocupados = v.getAsientos().stream()
                    .filter(a -> a.getEstado() != TipoEstadoAsiento.DISPONIBLE)
                    .count();
            int disponibles = v.getCantidadPasajesVendibles() - (int) ocupados;

            // Calculo el precio proporcional a los tramos entre paradas
            int tramosRecorridos = destino.getOrden() - origen.getOrden();
            int totalTramos = v.getParadas().size() - 1;
            BigDecimal precio = v.getPrecio()
                    .multiply(BigDecimal.valueOf(tramosRecorridos))
                    .divide(BigDecimal.valueOf(totalTramos), 2, RoundingMode.HALF_UP);

            // Construyo el DTO final
            return new ViajeDisponibleDto(
                    v.getId(),
                    origen.getLocalidad().getNombreDepartamento(),
                    destino.getLocalidad().getNombreDepartamento(),
                    v.getFechaHoraSalida(),
                    destino.getHoraProgramada(),
                    disponibles,
                    precio
            );
        });
    }

    public Page<ViajeDto> buscarViajes(
            FiltroBusquedaViajeDto filtro,Pageable pageable
    ) {
        Page<Viaje> pageViajes = viajeRepository.buscarViajesConFiltros(
                filtro.getOmnibusId(),
                filtro.getLocalidadOrigenId(),
                filtro.getLocalidadDestinoId(),
                filtro.getFechaDesde(),
                filtro.getFechaHasta(),
                pageable
        );

        // Mapeo cada Viaje → ViajeDto
        return pageViajes.map(v -> {
            // Busco la parada de origen y de destino (ya están garantizadas por la consulta,
            //    así que no habrá null ni orden incorrecto)
            Parada origen;
            if (filtro.getLocalidadOrigenId() == null) {
                origen = v.getParadas().stream()
                        .min(Comparator.comparing(Parada::getOrden))
                        .orElseThrow(() -> new EntityNotFoundException("Viaje sin paradas"));
            } else {
                origen = v.getParadas().stream()
                        .filter(p -> p.getLocalidad().getId().equals(filtro.getLocalidadOrigenId()))
                        .findFirst()
                        .orElseThrow(() -> new EntityNotFoundException("No existe parada de origen"));
            }

            // Si no me mandan destino, tomo la parada con mayor orden:
            Parada destino;
            if (filtro.getLocalidadDestinoId() == null) {
                destino = v.getParadas().stream()
                        .max(Comparator.comparing(Parada::getOrden))
                        .orElseThrow(() -> new EntityNotFoundException("Viaje sin paradas"));
            } else {
                destino = v.getParadas().stream()
                        .filter(p -> p.getLocalidad().getId().equals(filtro.getLocalidadDestinoId()))
                        .findFirst()
                        .orElseThrow(() -> new EntityNotFoundException("No existe parada de destino"));
            }

            // Calculo los asientos ocupados para mostrar "disponibles" (aunque la consulta ya aplica el filtro):
            long ocupados = v.getAsientos().stream()
                    .filter(a -> a.getEstado() != TipoEstadoAsiento.DISPONIBLE)
                    .count();
            int disponibles = v.getCantidadPasajesVendibles() - (int) ocupados;

            // Construyo el DTO final
            return new ViajeDto(
                    v.getId(),
                    v.getMovimiento().getOmnibus().getId(),
                    origen.getHoraProgramada(),
                    destino.getHoraProgramada(),
                    origen.getLocalidad().getNombreDepartamento(),
                    destino.getLocalidad().getNombreDepartamento(),
                    v.getCantidadPasajesVendibles(),
                    disponibles,
                    v.isVentaDisponible(),
                    v.getPrecioPorTramo(),
                    v.getPrecio()
            );
        });
    }

    public DetalleViajeDto obtenerDetalleViaje(Long id) {
        Viaje viaje = viajeRepository
                .findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Viaje con id " + id + " no encontrado"));

        long ocupados = viaje.getAsientos().stream()
                .filter(a -> a.getEstado() != TipoEstadoAsiento.DISPONIBLE)
                .count();

        long reservados = viaje.getAsientos().stream()
                .filter(a -> a.getEstado() == TipoEstadoAsiento.RESERVADO)
                .count();

        long vendidos = viaje.getAsientos().stream()
                .filter(a -> a.getEstado() == TipoEstadoAsiento.CONFIRMADO)
                .count();

        int disponibles = viaje.getCantidadPasajesVendibles() - (int) ocupados;

        // Construir el DTO principal
        DetalleViajeDto dto = DetalleViajeDto.builder()
                .id(viaje.getId())
                .omnibusId(viaje.getMovimiento().getOmnibus().getId())
                .omnibusMatricula(viaje.getMovimiento().getOmnibus().getMatricula())
                .fechaHoraSalida(viaje.getFechaHoraSalida())
                .fechaHoraLlegada(viaje.getFechaHoraLlegada())
                .precio(viaje.getPrecio())
                .precioPorTramo(viaje.getPrecioPorTramo())
                .cantidadPasajesVendibles(viaje.getCantidadPasajesVendibles())
                .cantidadAsientosVendidos((int) vendidos)
                .cantidadAsientosReservados((int) reservados)
                .cantidadAsientosDisponibles(disponibles)
                .ventaDisponible(viaje.isVentaDisponible())
                .nombreLocalidadOrigen(viaje.getMovimiento().getOrigen().getNombreDepartamento())
                .nombreLocalidadDestino(viaje.getMovimiento().getDestino().getNombreDepartamento())
                .localidadOrigenId(viaje.getMovimiento().getOrigen().getId())
                .localidadDestinoId(viaje.getMovimiento().getDestino().getId())
                .build();

        List<ParadaProgramadaDto> listaParadas = new ArrayList<>();

        for (Parada parada : viaje.getParadas()) {
            Localidad localidad = parada.getLocalidad();
            listaParadas.add(ParadaProgramadaDto.builder()
                    .localidadId(localidad.getId())
                    .nombreLocalidad(localidad.getNombreDepartamento())
                    .horaProgramada(parada.getHoraProgramada())
                    .orden(parada.getOrden())
                    .build()
            );
        }
        dto.setParadas(listaParadas);

        // Mapeo de asientos (ViajeAsiento)
        List<AsientoDto> listaAsientos = new ArrayList<>();

        for (ViajeAsiento viajeAsiento : viaje.getAsientos()) {
            Asiento asiento = viajeAsiento.getAsiento();
            listaAsientos.add(AsientoDto.builder()
                    .id(viaje.getId())
                    .numero(asiento.getNumero())
                    .estado(String.valueOf(viajeAsiento.getEstado()))
                    .build()
            );
        }

        dto.setAsientos(listaAsientos);

        return dto;
    }

    public List<ParadaDto> obtenerParadasPorViaje(Long viajeId) {
        Viaje viaje = viajeRepository.findById(viajeId)
                .orElseThrow(() -> new EntityNotFoundException("No se encontró viaje con ID: " + viajeId));

        List<Parada> paradasEntidad = viaje.getParadas();

        return paradasEntidad.stream()
                .map(parada -> DtoService.paradaToDto(parada))
                .collect(java.util.stream.Collectors.toList());
    }

    @Transactional
    public void reasignarOmnibus(Long viajeId, ReasignarRequestDto requestDto) {
        Viaje viaje = viajeRepository.findById(viajeId)
                .orElseThrow(() -> new EntityNotFoundException("Viaje no existe"));

        if (viaje.getFechaHoraSalida().isBefore(LocalDateTime.now())) {
            throw new BusinessException("No se puede reasignar un viaje iniciado");
        }

        Omnibus anterior = viaje.getMovimiento().getOmnibus();
        Omnibus nuevo = omnibusRepository.findByIdAndActivoTrue(requestDto.getNuevoOmnibusId())
                .orElseThrow(() -> new EntityNotFoundException("Ómnibus no encontrado"));

        if (Objects.equals(viaje.getMovimiento().getOmnibus().getId(), requestDto.getNuevoOmnibusId())) {
            throw new BusinessException("El bus ya esta asignado al viaje indicado");
        }

        // Validar capacidad
        long vendidos = viaje.getAsientos().stream()
                .filter(a -> a.getEstado() == TipoEstadoAsiento.CONFIRMADO)
                .count();

        long reservados = viaje.getAsientos().stream()
                .filter(a -> a.getEstado() == TipoEstadoAsiento.RESERVADO)
                .count();

        long totalAsientosReservados = vendidos + reservados;

        if (nuevo.getCantidadAsientos() < totalAsientosReservados) {
            throw new BusinessException("No hay capacidad suficiente en el ómnibus nuevo");
        }

        // Verificar solapamientos
        List<MovimientoOmnibus> conflictos = movimientoOmnibusRepository
                .findByOmnibusIdAndFechaFinGreaterThanEqualAndFechaInicioLessThanEqual(
                        nuevo.getId(),
                        viaje.getFechaHoraSalida(),
                        viaje.getFechaHoraLlegada()
                );

        if (!conflictos.isEmpty()) {
            throw new BusinessException("El nuevo ómnibus tiene otro viaje o mantenimiento en ese rango de fechas.");
        }

        // Validar que el origen del viaje coincida con el destino del último movimiento del nuevo bus
        MovimientoOmnibus ultimo = movimientoOmnibusRepository
                .findFirstByOmnibusIdAndTipoInAndFechaFinBeforeOrderByFechaFinDesc(
                        nuevo.getId(),
                        TIPOS_VIAJE,
                        viaje.getFechaHoraSalida()
                )
                .orElseThrow(() -> new BusinessException("No hay un registro previo para inferir la ubicación del ómnibus"));

        Long destinoAnteriorId = ultimo.getDestino().getId();

        if (!destinoAnteriorId.equals(viaje.getParadas().getFirst().getLocalidad().getId())) {
            throw new BusinessException(
                    String.format(
                            "Origen inválido: el nuevo ómnibus viene de '%s' (ID %d), el bus debe de estar en la localidad de origen del viaje.",
                            ultimo.getDestino().getNombre(),
                            destinoAnteriorId
                    )
            );
        }

        // Chequear inconsistencia de ruta futura
        List<MovimientoOmnibus> futuros = movimientoOmnibusRepository
                .findByOmnibusIdAndTipoInAndFechaInicioAfterAndOrigenIdNotOrderByFechaInicioAsc(
                        nuevo.getId(),
                        TIPOS_VIAJE,
                        viaje.getFechaHoraLlegada(),
                        viaje.getParadas().getLast().getLocalidad().getId()
                );

        if (!futuros.isEmpty() && !requestDto.isConfirm()) {
            DateTimeFormatter fmt = DateTimeFormatter
                    .ofPattern("d 'de' MMMM 'de' yyyy 'a las' HH:mm", new Locale("es","ES"));
            MovimientoOmnibus siguiente = futuros.get(0);
            String mensaje = String.format(
                    "Atención: el siguiente viaje (ID %d) inicia el %s en '%s', y su origen no coincide con el destino de este viaje.",
                    siguiente.getId(),
                    siguiente.getFechaInicio().format(fmt),
                    siguiente.getOrigen().getNombre()
            );
            throw new WarningException(mensaje);
        }

        // Obtengo movimiento del anterior bus
        MovimientoOmnibus movOmnibusAnterior = viaje.getMovimiento();

        // Nuevo movimiento para el bus a asignar
        MovimientoOmnibus movOmnibusNuevo = MovimientoOmnibus.builder()
                .omnibus(nuevo)
                .tipo(TipoMovimientoOmnibus.VIAJE)
                .fechaInicio(movOmnibusAnterior.getFechaInicio())
                .fechaFin(movOmnibusAnterior.getFechaFin())
                .origen(movOmnibusAnterior.getOrigen())
                .destino(movOmnibusAnterior.getDestino())
                .viaje(viaje)
                .build();
        movOmnibusNuevo = movimientoOmnibusRepository.save(movOmnibusNuevo);

        // Asignar nuevo movimiento a viaje
        viaje.setMovimiento(movOmnibusNuevo);
        viajeRepository.save(viaje);

        // Obtener todos los pasajes ya vendidos o reservados, ordenados por asiento antiguo
        List<Pasaje> pasajes = pasajeRepository.findByViajeId(viajeId);

        List<Pasaje> pasajesCancelados = pasajes.stream()
                .filter(p -> p.getEstadoPasaje() == TipoEstadoPasaje.CANCELADO || p.getEstadoPasaje() == TipoEstadoPasaje.DEVUELTO)
                .toList();

        List<Pasaje> pasajesAReasignar = pasajes.stream()
                .filter(p -> {
                    TipoEstadoPasaje estadoPasaje = p.getEstadoPasaje();
                    return estadoPasaje == TipoEstadoPasaje.CONFIRMADO || estadoPasaje == TipoEstadoPasaje.PENDIENTE;
                })
                .sorted(Comparator.comparing(p -> p.getViajeAsiento().getAsiento().getNumero()))
                .toList();

        // Desvincular todos los pasajes de sus asientos anteriores
        pasajesCancelados.forEach(p -> p.setViajeAsiento(null));
        pasajesAReasignar.forEach(p -> p.setViajeAsiento(null));
        pasajeRepository.saveAll(Stream.concat(pasajesCancelados.stream(), pasajesAReasignar.stream()).toList());

        // Borro TODOS los ViajeAsiento anteriores
        List<ViajeAsiento> viejosAsientos = viajeAsientoRepository.findByViajeIdAndOmnibusId(viajeId, anterior.getId());
        viajeAsientoRepository.deleteAll(viejosAsientos);

        // Crear nuevos ViajeAsiento para el ómnibus nuevo
        List<Asiento> asientosBus = asientoRepository.findByOmnibusId(nuevo.getId());
        List<ViajeAsiento> nuevosViajeAsientos = asientosBus.stream()
                .map(a -> ViajeAsiento.builder()
                        .viaje(viaje)
                        .asiento(a)
                        .estado(TipoEstadoAsiento.DISPONIBLE)
                        .build())
                .toList();
        List<ViajeAsiento> savedNewAsientos = viajeAsientoRepository.saveAll(nuevosViajeAsientos);

        // Reasignar pasajes confirmados/pendientes a los nuevos asientos disponibles
        List<ViajeAsiento> disponibles = savedNewAsientos.stream()
                .filter(va -> va.getEstado() == TipoEstadoAsiento.DISPONIBLE)
                .sorted(Comparator.comparing(va -> va.getAsiento().getNumero()))
                .toList();

        for (int i = 0; i < pasajesAReasignar.size(); i++) {
            Pasaje p = pasajesAReasignar.get(i);
            ViajeAsiento nuevoViajeAsiento = disponibles.get(i);

            nuevoViajeAsiento.setEstado(p.getEstadoPasaje() == TipoEstadoPasaje.CONFIRMADO
                    ? TipoEstadoAsiento.CONFIRMADO
                    : TipoEstadoAsiento.RESERVADO);

            p.setViajeAsiento(nuevoViajeAsiento);
        }

        // Actualizo pasajes, la lista de asientos y la capacidad en el viaje
        viajeAsientoRepository.saveAll(disponibles);
        pasajeRepository.saveAll(pasajesAReasignar);

        List<ViajeAsiento> viajeAsientos = viaje.getAsientos();
        viajeAsientos.clear();
        viajeAsientos.addAll(disponibles);
        viaje.setCantidadPasajesVendibles(nuevo.getCantidadAsientos());
        viajeRepository.save(viaje);

        // Elimino el movimiento anterior
        movimientoOmnibusRepository.delete(movOmnibusAnterior);

        // Enviar Notificaciones
        pasajesAReasignar.stream()
                .map(Pasaje::getCompra)
                .distinct()
                .forEach(compra -> compraService.notificarReasignacionOmnibus(compra, viajeId));
    }
}
