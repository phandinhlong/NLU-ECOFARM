package jakarta.ecofarm_backend.infrastructure.service;

public record PolygonStatusView(
        boolean connected,
        long chainId,
        Long currentBlockNumber,
        String error
) {}
