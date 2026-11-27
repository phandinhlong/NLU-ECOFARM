package jakarta.ecofarm_backend.infrastructure.service.impl;

import jakarta.ecofarm_backend.common.enums.ShipmentStatus;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Shipment;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.ShipmentRepository;
import jakarta.ecofarm_backend.infrastructure.service.ShipmentService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.List;

@ApplicationScoped
public class ShipmentServiceImpl implements ShipmentService {

    @Inject
    private ShipmentRepository shipmentRepository;

    @Override
    public Shipment findById(Long id) {
        return shipmentRepository.findById(id);
    }

    @Override
    public List<Shipment> findPage(Long batchId, ShipmentStatus status, Long lastIndex, int limit) {
        return shipmentRepository.findPage(batchId, status, lastIndex, limit);
    }

    @Override
    public List<Shipment> findByBatchId(Long batchId) {
        return shipmentRepository.findByBatchId(batchId);
    }

    @Override
    public long countActiveByBatchId(Long batchId) {
        return shipmentRepository.countActiveByBatchId(batchId);
    }

    @Override
    public Shipment save(Shipment shipment) {
        if (shipment.getId() == null) {
            shipmentRepository.persist(shipment);
            return shipment;
        }
        return shipmentRepository.merge(shipment);
    }
}
