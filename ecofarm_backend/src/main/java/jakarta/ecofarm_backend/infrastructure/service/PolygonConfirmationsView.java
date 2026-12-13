package jakarta.ecofarm_backend.infrastructure.service;

public record PolygonConfirmationsView(
        String txHash,
        int confirmations,
        String explorerUrl
) {}
