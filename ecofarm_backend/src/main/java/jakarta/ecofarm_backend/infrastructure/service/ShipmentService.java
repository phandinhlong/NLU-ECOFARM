package jakarta.ecofarm_backend.infrastructure.service;

import jakarta.ecofarm_backend.common.enums.ShipmentStatus;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Shipment;

import java.util.List;

public interface ShipmentService {

    Shipment findById(Long id);

    List<Shipment> findPage(Long batchId, ShipmentStatus status, Long lastIndex, int limit);

    List<Shipment> findByBatchId(Long batchId);

    long countActiveByBatchId(Long batchId);

    Shipment save(Shipment shipment);
}
