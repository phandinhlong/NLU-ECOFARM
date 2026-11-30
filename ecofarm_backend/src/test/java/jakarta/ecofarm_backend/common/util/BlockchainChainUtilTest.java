package jakarta.ecofarm_backend.common.util;

import jakarta.ecofarm_backend.config.BlockchainConfig;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlockchainChainUtilTest {

    private BlockchainConfig config() {
        BlockchainConfig config = new BlockchainConfig();
        config.setPrivateNetworkId("1337");
        config.setPublicChainId(80002);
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

        assertTrue(BlockchainChainUtil.isPrivateChain(null, config()));
    }

    @Test
    void comparesPrivateIdNumerically() {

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
