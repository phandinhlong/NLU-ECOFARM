package jakarta.ecofarm_backend.infrastructure.service;

import java.time.LocalDate;
import java.util.List;

public record TraceView(
        String code,
        Integer serial,
        String qrStatus,
        String packageCode,
        Long batchId,
        String batchCode,
        String batchStatus,
        String sowDate,
        String harvestDate,
        Long activatedAt,
        Long saltEnc,
        Long greenhouseId,
        String greenhouseCode,
        String greenhouseName,
        String varietyCode,
        String varietyName,
        List<CertificateView> certificates,
        List<EventView> timeline,
        MetricView metrics,
        String merkleRoot,
        Integer leafCount,
        Long snapshotId,
        String signingKid,
        String signedPayload,
        String signature,
        Long signedAt,
        String signatureAlg,
        List<AnchorView> anchors,
        List<RecallView> recalls,
        Boolean batchActive,
        Boolean publishPublic,
        Boolean recalled
) {
    public record CertificateView(
            String certType,
            String certNo,
            LocalDate validFrom,
            LocalDate validTo
    ) {}

    public record EventView(
            Integer seq,
            String eventType,
            String status,
            Long recordedAt,
            String eventHash,
            String actorRef
    ) {}

    public record MetricView(
            Double brix,
            Double avgWeightKg,
            Boolean passed,
            Long inspectedAt
    ) {}

    public record AnchorView(
            Long id,
            Long snapshotId,
            Integer chainId,
            String contractAddress,
            String txHash,
            Long blockNumber,
            Integer confirmations,
            String status,
            Long anchoredAt,
            String explorerUrl,
            Integer requiredConfirmations
    ) {}

    public record RecallView(
            String reason,
            Long createdAt,
            String revokeTxHash
    ) {}
}
