package jakarta.ecofarm_backend.infrastructure.service;

public record QrLabelView(
        Long batchId,
        String batchCode,
        Long packageId,
        Integer serial,
        String code,
        String traceUrl,
        Boolean signed,
        Long signedAt
) {}