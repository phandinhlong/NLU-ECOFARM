package jakarta.ecofarm_backend.infrastructure.service;

public record AnchorStatusView(
        Long batchId,
        String batchStatus,
        SnapshotInfo snapshot,
        PrivateChainInfo privateChain,
        PublicChainInfo publicChain,
        Integer attempts,
        String lastError,
        Long nextAttemptAt
) {
    public record SnapshotInfo(
            Long id,
            String merkleRoot,
            Integer leafCount
    ) {}

    public record PrivateChainInfo(
            boolean finalized,
            String txHash
    ) {}

    public record PublicChainInfo(
            Long id,
            Long snapshotId,
            Integer chainId,
            String contractAddress,
            String txHash,
            Long blockNumber,
            int confirmations,
            String status,
            String explorerUrl,
            Long anchoredAt,
            int requiredConfirmations
    ) {}
}
