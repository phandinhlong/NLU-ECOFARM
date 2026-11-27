package jakarta.ecofarm_backend.common.util;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class BlockchainPayloadUtilTest {
    private static final String ROOT = "0x" + "ab".repeat(32);

    @Test
    void extractRootFromJsonCalldata() {
        String json = "{\"merkleRoot\":\"" + ROOT + "\",\"batchId\":1}";
        String hex = "0x" + org.web3j.utils.Numeric.toHexString(json.getBytes(StandardCharsets.UTF_8)).substring(2);
        assertEquals(ROOT, BlockchainPayloadUtil.extractMerkleRootFromInput(hex));
    }

    @Test
    void normalizeRootAcceptsMixedCaseAndOptionalPrefix() {
        String upper = "0X" + "AB".repeat(32);
        assertEquals(ROOT, BlockchainPayloadUtil.normalizeRoot(upper));
        assertEquals(ROOT, BlockchainPayloadUtil.normalizeRoot("  " + "AB".repeat(32) + " "));
    }

    @Test
    void normalizeRootRejectsMalformedValues() {
        assertNull(BlockchainPayloadUtil.normalizeRoot(null));
        assertNull(BlockchainPayloadUtil.normalizeRoot(""));
        assertNull(BlockchainPayloadUtil.normalizeRoot("0x1234"));
        assertNull(BlockchainPayloadUtil.normalizeRoot("0x" + "zz".repeat(32)));
        assertNull(BlockchainPayloadUtil.normalizeRoot("0x" + "ab".repeat(31) + "zz"));
    }

    @Test
    void extractRootReturnsNullForNonPayloadInput() {
        assertNull(BlockchainPayloadUtil.extractMerkleRootFromInput(null));
        assertNull(BlockchainPayloadUtil.extractMerkleRootFromInput(""));
        assertNull(BlockchainPayloadUtil.extractMerkleRootFromInput("0x123")); // odd hex length
        assertNull(BlockchainPayloadUtil.extractMerkleRootFromInput("0xaabb")); // hex but not JSON
        assertNull(BlockchainPayloadUtil.extractMerkleRootFromInput("not-hex-at-all"));
    }

    @Test
    void jsonWithoutValidRootYieldsNull() {
        String json = "{\"merkleRoot\":\"short\"}";
        String hex = org.web3j.utils.Numeric.toHexString(json.getBytes(StandardCharsets.UTF_8));
        assertNull(BlockchainPayloadUtil.extractMerkleRootFromInput(hex));
    }
}
