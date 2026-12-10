package jakarta.ecofarm_backend.infrastructure.service;

public record OutboxProcessView(
        boolean triggered,
        long elapsedMs,
        String message
) {}
