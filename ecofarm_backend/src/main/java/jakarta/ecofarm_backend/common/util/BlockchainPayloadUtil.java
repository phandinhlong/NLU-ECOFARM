package jakarta.ecofarm_backend.common.util;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.web3j.utils.Numeric;

import java.nio.charset.StandardCharsets;

/**
 * Giải mã Merkle root từ payload neo trên chain. Anchoring ghi JSON UTF-8 vào
 * input của một giao dịch self-transfer, nên root nằm ở trường "merkleRoot".
 */
public final class BlockchainPayloadUtil {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private BlockchainPayloadUtil() {
    }

    /**
     * Trích merkleRoot từ calldata dạng JSON do anchoring ghi vào tx input.
     * Trả null nếu input không phải payload JSON của EcoFarm (vd: calldata contract).
     */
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
            return normalizeRoot(node.path("merkleRoot").asText(null));
        } catch (Exception e) {
            return null;
        }
    }

    /** Chuẩn hoá root về 0x + 64 hex thường; trả null nếu không hợp lệ. */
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
