package jakarta.ecofarm_backend.infrastructure.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.ecofarm_backend.common.util.CanonicalJsonUtil;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.CultivationEvent;
import jakarta.ecofarm_backend.infrastructure.service.MerkleBatchingService;
import jakarta.enterprise.context.ApplicationScoped;
import org.web3j.crypto.Hash;

import java.util.ArrayList;
import java.util.List;

@ApplicationScoped
public class MerkleBatchingServiceImpl implements MerkleBatchingService {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String ZERO_HASH = "0x" + "0".repeat(64);

    @Override
    public BatchResult buildBatch(List<CultivationEvent> pendingEvents, String saltValue) {
        if (pendingEvents == null || pendingEvents.isEmpty()) {
            throw new IllegalArgumentException("Cannot build batch with empty events");
        }

        String salt = (saltValue != null && !saltValue.isBlank()) ? saltValue : "0";
        List<String> leafHashes = new ArrayList<>(pendingEvents.size());
        for (CultivationEvent event : pendingEvents) {
            String computed = CanonicalJsonUtil.hashJson(event.getEventData());
            String eventHash = computed != null ? computed : "";
            String prevHash = (event.getPrevHash() != null && !event.getPrevHash().isBlank())
                    ? event.getPrevHash()
                    : extractPrevHash(event.getEventData());
            String leafInput = salt + ":" + event.getSeq() + ":" + eventHash + ":" + prevHash;
            leafHashes.add(Hash.sha3String(leafInput));
        }

        List<List<String>> proofs = new ArrayList<>(leafHashes.size());
        for (int i = 0; i < leafHashes.size(); i++) {
            proofs.add(buildProof(i, leafHashes));
        }

        int fromSeq = pendingEvents.get(0).getSeq();
        int toSeq = pendingEvents.get(pendingEvents.size() - 1).getSeq();

        return new BatchResult(
                buildRoot(leafHashes),
                fromSeq,
                toSeq,
                leafHashes.size(),
                leafHashes,
                proofs
        );
    }

    @Override
    public List<String> buildProof(int leafIndex, List<String> leafHashes) {
        if (leafHashes == null || leafHashes.isEmpty() || leafIndex < 0 || leafIndex >= leafHashes.size()) {
            throw new IndexOutOfBoundsException("Invalid leaf index: " + leafIndex);
        }

        List<String> proof = new ArrayList<>();
        List<String> currentLevel = new ArrayList<>(leafHashes);
        int index = leafIndex;

        while (currentLevel.size() > 1) {
            int siblingIndex = index ^ 1;
            if (siblingIndex < currentLevel.size()) {
                proof.add(currentLevel.get(siblingIndex));
            } else {
                proof.add(currentLevel.get(index));
            }

            List<String> nextLevel = new ArrayList<>((currentLevel.size() + 1) / 2);
            for (int i = 0; i < currentLevel.size(); i += 2) {
                String left = currentLevel.get(i);
                String right = i + 1 < currentLevel.size() ? currentLevel.get(i + 1) : left;
                nextLevel.add(hashPair(left, right));
            }
            currentLevel = nextLevel;
            index >>>= 1;
        }

        return proof;
    }

    public String buildRoot(List<String> leafHashes) {
        if (leafHashes.isEmpty()) {
            throw new IllegalArgumentException("Cannot build root from empty leaf hashes");
        }
        List<String> currentLevel = new ArrayList<>(leafHashes);
        while (currentLevel.size() > 1) {
            List<String> nextLevel = new ArrayList<>((currentLevel.size() + 1) / 2);
            for (int i = 0; i < currentLevel.size(); i += 2) {
                String left = currentLevel.get(i);
                String right = i + 1 < currentLevel.size() ? currentLevel.get(i + 1) : left;
                nextLevel.add(hashPair(left, right));
            }
            currentLevel = nextLevel;
        }
        return currentLevel.get(0);
    }

    private static String extractPrevHash(String eventData) {
        if (eventData == null || eventData.isBlank()) {
            return ZERO_HASH;
        }
        try {
            JsonNode node = MAPPER.readTree(eventData);
            String prev = node.path("prevHash").asText(null);
            return (prev != null && !prev.isBlank()) ? prev : ZERO_HASH;
        } catch (Exception e) {
            return ZERO_HASH;
        }
    }

    private static String hashPair(String left, String right) {
        String min = left.compareTo(right) <= 0 ? left : right;
        String max = left.compareTo(right) <= 0 ? right : left;
        return Hash.sha3String(min + max);
    }
}
