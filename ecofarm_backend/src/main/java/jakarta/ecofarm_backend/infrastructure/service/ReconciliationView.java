package jakarta.ecofarm_backend.infrastructure.service;

public record ReconciliationView(
        Long batchId,
        String batchCode,
        String dbRoot,
        String privateRoot,
        String publicRoot,
        String result
) {}
