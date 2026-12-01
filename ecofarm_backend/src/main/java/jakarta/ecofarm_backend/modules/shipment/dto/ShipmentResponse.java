package jakarta.ecofarm_backend.modules.shipment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ShipmentResponse {
    private Long id;
    private Long batchId;
    private String batchCode;
    private String greenhouseName;
    private String destination;
    private String vehiclePlate;
    private Long shippedAt;
    private Long receivedAt;
    private String status;
    private String note;
    private Long createdAt;
    private Long updatedAt;
    private Long version;
}
