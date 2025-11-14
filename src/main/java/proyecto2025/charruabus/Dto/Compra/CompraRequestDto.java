package proyecto2025.charruabus.Dto.Compra;

import jakarta.validation.constraints.*;
import lombok.Data;

import java.util.List;
import java.util.Objects;

@Data
public class CompraRequestDto {
    @NotNull(message = "Debe especificar el ID del viaje de ida.")
    private Long viajeIdaId;

    private Long viajeVueltaId;

    @NotEmpty(message = "Debes seleccionar al menos un asiento para el viaje de ida.")
    @Size(min = 1, message = "La lista de asientos de ida no puede estar vacía.")
    private List<@Min(1) Integer> asientosIda;

    private List<@Min(1) Integer> asientosVuelta;

    @NotNull(message = "Debe indicar el ID del cliente que realiza la compra.")
    private Long clienteId;

    @NotNull(message = "Debe especificar la localidad de origen del viaje.")
    private Long localidadOrigenId;

    @NotNull(message = "Debe especificar la localidad de destino del viaje.")
    private Long localidadDestinoId;

    private Long paradaOrigenVueltaId;

    private Long paradaDestinoVueltaId;

    @AssertTrue(message = "Si incluyes un viaje de vuelta, debes indicar exactamente la misma cantidad de asientos para ida y vuelta.")
    public boolean isValidRoundTripSeats() {
        if (viajeVueltaId == null) return asientosVuelta == null || asientosVuelta.isEmpty();
        return asientosVuelta != null && asientosVuelta.size() == asientosIda.size();
    }

    @AssertTrue(message = "Las paradas de vuelta deben ser opuestas: la parada de origen de la vuelta coincide con la parada de destino de la ida, y viceversa.")
    public boolean isValidStopReversal() {
        if (viajeVueltaId == null) return true;
        return Objects.equals(paradaOrigenVueltaId, localidadDestinoId)
                && Objects.equals(paradaDestinoVueltaId, localidadOrigenId);
    }

    @AssertTrue(message = "No puedes reservar el mismo asiento más de una vez en el viaje de ida.")
    public boolean isUniqueAsientosIda() {
        return asientosIda.stream().distinct().count() == asientosIda.size();
    }

    @AssertTrue(message = "No puedes reservar el mismo asiento más de una vez en el viaje de ida.")
    public boolean isUniqueAsientosVuelta() {
        if (asientosVuelta == null) return true;
        return asientosVuelta.stream().distinct().count() == asientosVuelta.size();
    }

    @AssertTrue(message = "La localidad de origen y destino no pueden ser iguales; elige dos localidades diferentes.")
    public boolean isDifferentLocalities() {
        return !Objects.equals(localidadOrigenId, localidadDestinoId);
    }
}
