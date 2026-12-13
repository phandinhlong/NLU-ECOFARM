package jakarta.ecofarm_backend.modules.shipment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Getter
@ToString
@AllArgsConstructor
@NoArgsConstructor
public class UpdateShipmentRequest {

    @NotBlank(message = "Điểm đến không được trống")
    @Size(max = 255, message = "Điểm đến tối đa 255 ký tự")
    private String destination;

    @NotBlank(message = "Biển số xe không được trống")
    @Size(max = 20, message = "Biển số xe tối đa 20 ký tự")
    private String vehiclePlate;

    @Size(max = 1000, message = "Ghi chú tối đa 1000 ký tự")
    private String note;

    @PositiveOrZero(message = "version không hợp lệ")
    private Long version;
}
