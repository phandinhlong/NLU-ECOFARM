package jakarta.ecofarm_backend.infrastructure.service;

import java.util.List;

public record QcRecordCommand(
        Long batchId,
        List<Double> brixSamples,
        List<Double> weightSamples,
        Boolean passed,
        List<String> photoHashes,
        String harvestDate,
        String note,
        Long occurredAt,
        String clientEventId,
        Long actorId,
        String clientIp
) {}
