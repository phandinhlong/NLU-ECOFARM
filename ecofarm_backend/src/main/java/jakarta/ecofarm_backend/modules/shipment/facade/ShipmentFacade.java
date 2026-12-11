package jakarta.ecofarm_backend.modules.shipment.facade;

import jakarta.ecofarm_backend.common.dto.ActorContext;
import jakarta.ecofarm_backend.modules.shipment.dto.ShipmentCriteria;
import jakarta.ecofarm_backend.common.dto.response.BaseResponse;
import jakarta.ecofarm_backend.common.dto.response.CursorPageResponse;
import jakarta.ecofarm_backend.modules.shipment.dto.CreateShipmentRequest;
import jakarta.ecofarm_backend.modules.shipment.dto.ShipmentResponse;
import jakarta.ecofarm_backend.modules.shipment.dto.UpdateShipmentRequest;

import java.util.List;

public interface ShipmentFacade {

    BaseResponse<CursorPageResponse<ShipmentResponse>> findShipments(ShipmentCriteria criteria);

    BaseResponse<ShipmentResponse> findShipment(Long id);

    BaseResponse<List<ShipmentResponse>> findShipmentsByBatch(Long batchId);

    BaseResponse<ShipmentResponse> createShipment(CreateShipmentRequest request, ActorContext actor);

    BaseResponse<ShipmentResponse> updateShipment(Long id, UpdateShipmentRequest request, ActorContext actor);

    BaseResponse<ShipmentResponse> dispatchShipment(Long id, ActorContext actor);

    BaseResponse<ShipmentResponse> receiveShipment(Long id, ActorContext actor);

    BaseResponse<ShipmentResponse> cancelShipment(Long id, ActorContext actor);
}
