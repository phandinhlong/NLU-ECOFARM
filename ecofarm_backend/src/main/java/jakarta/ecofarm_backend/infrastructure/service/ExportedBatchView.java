package jakarta.ecofarm_backend.infrastructure.service;

public record ExportedBatchView(
        Long batchId,
        String batchCode,
        String status,
        String greenhouseName,
        String varietyName,
        String harvestDate,
        Long activatedAt,
        Long packageId,
        String packageCode,
        Integer unitCount,
        int qrTotal,
        int qrPrinted,
        int qrGenerated,
        long reprintTotal,
        String anchorStatus,
        String privateTxHash,
        String publicTxHash
) {}