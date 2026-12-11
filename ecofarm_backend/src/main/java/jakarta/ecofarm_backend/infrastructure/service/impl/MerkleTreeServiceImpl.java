package jakarta.ecofarm_backend.infrastructure.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.ecofarm_backend.common.util.CanonicalJsonUtil;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.CultivationEvent;
import jakarta.ecofarm_backend.infrastructure.service.MerkleTreeService;
import jakarta.enterprise.context.ApplicationScoped;
import org.web3j.crypto.Hash;

import java.util.ArrayList;
import java.util.List;

@ApplicationScoped
public class MerkleTreeServiceImpl implements MerkleTreeService {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String ZERO_HASH = "0x" + "0".repeat(64);

    @Override
    public MerkleResult buildTree(String saltValue, List<CultivationEvent> events) {
        if (events == null || events.isEmpty()) {
            throw new IllegalArgumentException("Cannot build Merkle tree with empty events");
        }

        List<String> leafHashes = new ArrayList<>();
        String salt = (saltValue != null && !saltValue.isBlank()) ? saltValue : "0";

        for (CultivationEvent event : events) {
            String computed = CanonicalJsonUtil.hashJson(event.getEventData());
            String eventHash = computed != null ? computed : "";
            String prevHash = (event.getPrevHash() != null && !event.getPrevHash().isBlank())
                    ? event.getPrevHash()
                    : extractPrevHash(event.getEventData());
            String leafInput = salt + ":" + event.getSeq() + ":" + eventHash + ":" + prevHash;
            leafHashes.add(Hash.sha3String(leafInput));
        }

        List<String> currentLevel = new ArrayList<>(leafHashes);
        while (currentLevel.size() > 1) {
            List<String> nextLevel = new ArrayList<>();
            for (int i = 0; i < currentLevel.size(); i += 2) {
                String left = currentLevel.get(i);
                String right = (i + 1 < currentLevel.size()) ? currentLevel.get(i + 1) : left;
                nextLevel.add(Hash.sha3String(left + right));
            }
            currentLevel = nextLevel;
        }

        String leavesJson;
        try {
            leavesJson = MAPPER.writeValueAsString(leafHashes);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize Merkle leaves", e);
        }

        return new MerkleResult(currentLevel.get(0), leafHashes, leavesJson);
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
}
