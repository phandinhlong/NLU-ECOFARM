package jakarta.ecofarm_backend.infrastructure.service;

import jakarta.ecofarm_backend.infrastructure.persistence.entity.Batch;

public record HarvestResult(
        Batch batch,
        Integer estimatedQuantity,
        String area,
        String eventHash,
        String besuTxHash,
        Long besuBlockNumber,
        String explorerUrl,
        String message
) {}
