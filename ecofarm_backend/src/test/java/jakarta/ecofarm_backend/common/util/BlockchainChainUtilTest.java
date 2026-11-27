package jakarta.ecofarm_backend.common.util;

import jakarta.ecofarm_backend.config.BlockchainConfig;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Kiểm tra cách nhận diện chain public/private dùng chung ở anchoring,
 * reconciliation, verify và các endpoint admin.
 */
class BlockchainChainUtilTest {

    private BlockchainConfig config() {
        BlockchainConfig config = new BlockchainConfig();
        config.setPrivateNetworkId("1337");   // Besu
        config.setPublicChainId(80002);       // Polygon Amoy
        return config;
    }

    @Test
    void recognizesPublicChain() {
        BlockchainConfig config = config();
        assertTrue(BlockchainChainUtil.isPublicChain(80002, config));
        assertFalse(BlockchainChainUtil.isPublicChain(1337, config));
        assertFalse(BlockchainChainUtil.isPublicChain(null, config));
    }

    @Test
    void recognizesPrivateChain() {
        BlockchainConfig config = config();
        assertTrue(BlockchainChainUtil.isPrivateChain(1337, config));
        assertFalse(BlockchainChainUtil.isPrivateChain(80002, config));
    }

    @Test
    void legacyNullChainIdIsPrivate() {
        // Anchor cũ trước khi có cột chainId đều nằm trên Besu private.
        assertTrue(BlockchainChainUtil.isPrivateChain(null, config()));
    }

    @Test
    void comparesPrivateIdNumerically() {
        // "01337" và 1337 phải được coi là cùng một chain (không so sánh chuỗi).
        BlockchainConfig config = new BlockchainConfig();
        config.setPrivateNetworkId("01337");
        config.setPublicChainId(80002);
        assertTrue(BlockchainChainUtil.isPrivateChain(1337, config));
    }

    @Test
    void unknownChainMatchesNeither() {
        BlockchainConfig config = config();
        assertFalse(BlockchainChainUtil.isPublicChain(999999, config));
        assertFalse(BlockchainChainUtil.isPrivateChain(999999, config));
    }

    @Test
    void resolvesPrivateChainIdFromConfig() {
        assertEquals(1337, BlockchainChainUtil.privateChainId(config()));
        assertNull(BlockchainChainUtil.privateChainId(null));

        BlockchainConfig invalid = new BlockchainConfig();
        invalid.setPrivateNetworkId("not-a-number");
        assertNull(BlockchainChainUtil.privateChainId(invalid));
    }

    @Test
    void handlesBlankOrMissingConfig() {
        BlockchainConfig config = new BlockchainConfig();
        config.setPrivateNetworkId("not-a-number");
        assertFalse(BlockchainChainUtil.isPrivateChain(1337, config));
        assertFalse(BlockchainChainUtil.isPublicChain(1337, null));
        assertTrue(BlockchainChainUtil.isPrivateChain(null, null));
    }
}
