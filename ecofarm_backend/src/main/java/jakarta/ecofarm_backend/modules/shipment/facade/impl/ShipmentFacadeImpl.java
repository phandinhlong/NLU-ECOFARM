package jakarta.ecofarm_backend.modules.shipment.facade.impl;

import jakarta.ecofarm_backend.common.dto.ActorContext;
import jakarta.ecofarm_backend.common.dto.request.ShipmentCriteria;
import jakarta.ecofarm_backend.common.dto.response.BaseResponse;
import jakarta.ecofarm_backend.common.dto.response.CursorPageResponse;
import jakarta.ecofarm_backend.common.enums.BatchStatus;
import jakarta.ecofarm_backend.common.enums.ErrorCode;
import jakarta.ecofarm_backend.common.enums.ShipmentEvent;
import jakarta.ecofarm_backend.common.enums.ShipmentStatus;
import jakarta.ecofarm_backend.common.exception.ConflictException;
import jakarta.ecofarm_backend.common.exception.EntityNotFoundException;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.AuditLog;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Batch;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Shipment;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.AuditLogRepository;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.BatchRepository;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.UserRepository;
import jakarta.ecofarm_backend.infrastructure.service.ShipmentService;
import jakarta.ecofarm_backend.modules.shipment.dto.CreateShipmentRequest;
import jakarta.ecofarm_backend.modules.shipment.dto.ShipmentResponse;
import jakarta.ecofarm_backend.modules.shipment.dto.UpdateShipmentRequest;
import jakarta.ecofarm_backend.modules.shipment.facade.ShipmentFacade;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.util.List;

@ApplicationScoped
public class ShipmentFacadeImpl implements ShipmentFacade {

    @Inject
    private ShipmentService shipmentService;

    @Inject
    private BatchRepository batchRepository;

    @Inject
    private AuditLogRepository auditLogRepository;

    @Inject
    private UserRepository userRepository;

    @Override
    public BaseResponse<CursorPageResponse<ShipmentResponse>> findShipments(ShipmentCriteria criteria) {
        List<Shipment> rows = shipmentService.findPage(
                criteria.getBatchFilter().orElse(null),
                criteria.getStatus(),
                criteria.getLastIndexFilter().orElse(null),
                ShipmentCriteria.LENGTH);

        boolean hasMore = rows.size() > ShipmentCriteria.LENGTH;
        List<Shipment> page = hasMore ? rows.subList(0, ShipmentCriteria.LENGTH) : rows;
        List<ShipmentResponse> content = page.stream().map(this::toResponse).toList();
        Long lastIndex = page.isEmpty() ? null : page.get(page.size() - 1).getId();
        return BaseResponse.build(new CursorPageResponse<>(content, lastIndex, hasMore));
    }

    @Override
    public BaseResponse<ShipmentResponse> findShipment(Long id) {
        return BaseResponse.build(toResponse(requireShipment(id)));
    }

    @Override
    public BaseResponse<List<ShipmentResponse>> findShipmentsByBatch(Long batchId) {
        List<ShipmentResponse> content = shipmentService.findByBatchId(batchId).stream()
                .map(this::toResponse)
                .toList();
        return BaseResponse.build(content);
    }

    @Override
    @Transactional
    public BaseResponse<ShipmentResponse> createShipment(CreateShipmentRequest request, ActorContext actor) {
        Batch batch = batchRepository.findById(request.getBatchId());
        if (batch == null) {
            throw new EntityNotFoundException(ErrorCode.BATCH_NOT_FOUND);
        }
        BatchStatus batchStatus = statusOf(batch);
        if (batchStatus != BatchStatus.ACTIVE && batchStatus != BatchStatus.SHIPPED) {
            throw new ConflictException(ErrorCode.BATCH_NOT_SHIPPABLE,
                    List.of("Lô đang ở trạng thái " + batchStatus + "; chỉ xuất kho khi lô đã ACTIVE"));
        }

        Shipment shipment = new Shipment();
        shipment.setBatch(batch);
        shipment.setDestination(request.getDestination().trim());
        shipment.setVehiclePlate(request.getVehiclePlate().trim());
        shipment.setNote(request.getNote());
        shipment.setStatus(ShipmentStatus.PENDING.name());
        shipment.setActive(true);

        Shipment saved = shipmentService.save(shipment);
        audit(actor, "SHIPMENT_CREATED", saved.getId(),
                "{\"batchId\":" + batch.getId() + ",\"destination\":\"" + escape(saved.getDestination()) + "\"}");
        return BaseResponse.build(toResponse(saved));
    }

    @Override
    @Transactional
    public BaseResponse<ShipmentResponse> updateShipment(Long id, UpdateShipmentRequest request, ActorContext actor) {
        Shipment shipment = requireShipment(id);
        ShipmentStatus status = ShipmentStatus.fromString(shipment.getStatus());
        if (status != ShipmentStatus.PENDING) {
            throw new ConflictException(ErrorCode.SHIPMENT_STATUS_INVALID,
                    List.of("Chỉ sửa được phiếu đang PENDING (hiện tại: " + status + ")"));
        }
        if (request.getVersion() != null && shipment.getVersion() != null
                && !request.getVersion().equals(shipment.getVersion())) {
            throw new ConflictException(ErrorCode.VERSION_CONFLICT);
        }

        shipment.setDestination(request.getDestination().trim());
        shipment.setVehiclePlate(request.getVehiclePlate().trim());
        shipment.setNote(request.getNote());

        Shipment saved = shipmentService.save(shipment);
        audit(actor, "SHIPMENT_UPDATED", saved.getId(), null);
        return BaseResponse.build(toResponse(saved));
    }

    @Override
    @Transactional
    public BaseResponse<ShipmentResponse> dispatchShipment(Long id, ActorContext actor) {
        Shipment shipment = requireShipment(id);
        ShipmentStatus current = ShipmentStatus.fromString(shipment.getStatus());
        if (!current.canFire(ShipmentEvent.DISPATCH)) {
            throw new ConflictException(ErrorCode.SHIPMENT_STATUS_INVALID,
                    List.of("Không thể xuất kho từ trạng thái " + current));
        }

        shipment.setStatus(current.fire(ShipmentEvent.DISPATCH).name());
        shipment.setShippedAt(System.currentTimeMillis());
        Shipment saved = shipmentService.save(shipment);

        Batch batch = shipment.getBatch();
        if (batch != null && statusOf(batch) == BatchStatus.ACTIVE) {
            batch.setStatus(BatchStatus.SHIPPED.name());
            batchRepository.save(batch);
        }

        audit(actor, "SHIPMENT_DISPATCHED", saved.getId(),
                "{\"batchId\":" + (batch != null ? batch.getId() : null) + "}");
        return BaseResponse.build(toResponse(saved));
    }

    @Override
    @Transactional
    public BaseResponse<ShipmentResponse> receiveShipment(Long id, ActorContext actor) {
        Shipment shipment = requireShipment(id);
        ShipmentStatus current = ShipmentStatus.fromString(shipment.getStatus());
        if (!current.canFire(ShipmentEvent.RECEIVE)) {
            throw new ConflictException(ErrorCode.SHIPMENT_STATUS_INVALID,
                    List.of("Không thể xác nhận nhận hàng từ trạng thái " + current));
        }

        shipment.setStatus(current.fire(ShipmentEvent.RECEIVE).name());
        shipment.setReceivedAt(System.currentTimeMillis());
        Shipment saved = shipmentService.save(shipment);

        audit(actor, "SHIPMENT_DELIVERED", saved.getId(), null);
        return BaseResponse.build(toResponse(saved));
    }

    @Override
    @Transactional
    public BaseResponse<ShipmentResponse> cancelShipment(Long id, ActorContext actor) {
        Shipment shipment = requireShipment(id);
        ShipmentStatus current = ShipmentStatus.fromString(shipment.getStatus());
        if (!current.canFire(ShipmentEvent.CANCEL)) {
            throw new ConflictException(ErrorCode.SHIPMENT_STATUS_INVALID,
                    List.of("Không thể huỷ phiếu ở trạng thái " + current));
        }

        shipment.setStatus(current.fire(ShipmentEvent.CANCEL).name());
        Shipment saved = shipmentService.save(shipment);

        // Huỷ phiếu cuối cùng của lô đã xuất kho thì trả lô về ACTIVE để bán tiếp.
        Batch batch = saved.getBatch();
        if (batch != null && statusOf(batch) == BatchStatus.SHIPPED
                && shipmentService.countActiveByBatchId(batch.getId()) == 0) {
            batch.setStatus(BatchStatus.ACTIVE.name());
            batchRepository.save(batch);
        }

        audit(actor, "SHIPMENT_CANCELLED", saved.getId(), null);
        return BaseResponse.build(toResponse(saved));
    }

    private Shipment requireShipment(Long id) {
        Shipment shipment = shipmentService.findById(id);
        if (shipment == null) {
            throw new EntityNotFoundException(ErrorCode.SHIPMENT_NOT_FOUND);
        }
        return shipment;
    }

    private BatchStatus statusOf(Batch batch) {
        if (batch == null || batch.getStatus() == null || batch.getStatus().isBlank()) {
            return BatchStatus.DRAFT;
        }
        try {
            return BatchStatus.valueOf(batch.getStatus().trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return BatchStatus.DRAFT;
        }
    }

    private void audit(ActorContext actor, String action, Long shipmentId, String detail) {
        AuditLog log = AuditLog.builder()
                .actor(actor != null && actor.actorId() != null
                        ? userRepository.findById(actor.actorId()).orElse(null) : null)
                .action(action)
                .entity("shipments")
                .entityId(shipmentId)
                .detail(detail)
                .ipAddr(actor != null ? actor.ipAddr() : null)
                .build();
        auditLogRepository.persist(log);
    }

    private String escape(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private ShipmentResponse toResponse(Shipment shipment) {
        Batch batch = shipment.getBatch();
        return ShipmentResponse.builder()
                .id(shipment.getId())
                .batchId(batch != null ? batch.getId() : null)
                .batchCode(batch != null ? batch.getBatchCode() : null)
                .greenhouseName(batch != null && batch.getGreenhouse() != null
                        ? batch.getGreenhouse().getName() : null)
                .destination(shipment.getDestination())
                .vehiclePlate(shipment.getVehiclePlate())
                .shippedAt(shipment.getShippedAt())
                .receivedAt(shipment.getReceivedAt())
                .status(shipment.getStatus())
                .note(shipment.getNote())
                .createdAt(shipment.getCreatedAt())
                .updatedAt(shipment.getUpdatedAt())
                .version(shipment.getVersion())
                .build();
    }
}
