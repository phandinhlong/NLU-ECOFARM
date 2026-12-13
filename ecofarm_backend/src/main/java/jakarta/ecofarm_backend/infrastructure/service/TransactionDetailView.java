package jakarta.ecofarm_backend.infrastructure.service;

public record TransactionDetailView(
        String txHash,
        String explorerUrl,
        String from,
        String to,
        String rawInputHex,
        String decodedPayload,
        String status,
        Long blockNumber,
        Long gasUsed,
        Long confirmations
) {}
