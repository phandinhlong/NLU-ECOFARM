package jakarta.ecofarm_backend.common.util;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.web3j.utils.Numeric;

import java.nio.charset.StandardCharsets;

public final class BlockchainPayloadUtil {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private BlockchainPayloadUtil() {
    }

    public static String extractMerkleRootFromInput(String input) {
        if (input == null) {
            return null;
        }
        String hex = input.startsWith("0x") || input.startsWith("0X") ? input.substring(2) : input;
        if (hex.isEmpty() || hex.length() % 2 != 0) {
            return null;
        }
        try {
            String text = new String(Numeric.hexStringToByteArray(hex), StandardCharsets.UTF_8).trim();
            if (!text.startsWith("{")) {
                return null;
            }
            JsonNode node = MAPPER.readTree(text);
            String candidate = node.path("rootHash").asText(null);
            if (candidate == null || candidate.isBlank()) {
                candidate = node.path("merkleRoot").asText(null);
            }
            if (candidate == null || candidate.isBlank()) {
                candidate = node.path("root").asText(null);
            }
            return normalizeRoot(candidate);
        } catch (Exception e) {
            return null;
        }
    }

    public static String normalizeRoot(String value) {
        if (value == null) {
            return null;
        }
        String root = value.trim();
        if (root.startsWith("0x") || root.startsWith("0X")) {
            root = root.substring(2);
        }
        if (!root.matches("^[0-9a-fA-F]{64}$")) {
            return null;
        }
        return "0x" + root.toLowerCase();
    }
}
