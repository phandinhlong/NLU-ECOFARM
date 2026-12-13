package jakarta.ecofarm_backend.common.util;

import jakarta.ecofarm_backend.config.BlockchainConfig;

public final class BlockchainChainUtil {

    private BlockchainChainUtil() {
    }

    public static boolean isPublicChain(Integer chainId, BlockchainConfig config) {
        return chainId != null && config != null && chainId.equals(config.getPublicChainId());
    }

    public static Integer privateChainId(BlockchainConfig config) {
        if (config == null || config.getPrivateNetworkId() == null) {
            return null;
        }
        try {
            return Integer.valueOf(config.getPrivateNetworkId().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static boolean isPrivateChain(Integer chainId, BlockchainConfig config) {
        if (chainId == null) {
            return true;
        }
        if (config == null || config.getPrivateNetworkId() == null) {
            return false;
        }
        try {
            return Long.parseLong(config.getPrivateNetworkId().trim()) == chainId.longValue();
        } catch (NumberFormatException e) {
            return false;
        }
    }
}
