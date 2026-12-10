package jakarta.ecofarm_backend.infrastructure.service;

import jakarta.ecofarm_backend.common.dto.response.AnchorResponse;

import java.util.List;

public record ProofBundleView(
        String batchCode,
        String batchIdHash,
        String hashAlgorithm,
        String canonicalization,
        String salt,
        String merkleRoot,
        List<LeafView> leaves,
        List<EventView> events,
        AnchorResponse anchor,
        long generatedAt
) {
    public record LeafView(
            Integer seq,
            String eventHash,
            String leaf,
            List<String> proof
    ) {}

    public record EventView(
            Integer seq,
            String eventType,
            EventPayload payload
    ) {}

    public record EventPayload(
            Integer seq,
            String eventType,
            String status,
            Long recordedAt,
            String eventHash,
            String actorRef
    ) {}
}
