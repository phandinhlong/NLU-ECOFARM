package jakarta.ecofarm_backend.infrastructure.service;

public record HarvestCommand(
        Long batchId,
        Long harvestedAt,
        Integer estimatedQuantity,
        String area,
        String note,
        String clientEventId,
        Long actorId,
        String clientIp
) {}
