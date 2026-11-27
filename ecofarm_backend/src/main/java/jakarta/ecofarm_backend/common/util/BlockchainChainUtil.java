package jakarta.ecofarm_backend.common.util;

import jakarta.ecofarm_backend.config.BlockchainConfig;

/**
 * Phân loại chainId thành public (Polygon) / private (Besu) dựa trên cấu hình.
 * Dùng chung cho anchoring, reconciliation, verify và các endpoint admin để
 * tránh mỗi nơi nhận diện chain khác nhau.
 */
public final class BlockchainChainUtil {

    private BlockchainChainUtil() {
    }

    /** chainId phải khớp publicChainId (Polygon) và không được null. */
    public static boolean isPublicChain(Integer chainId, BlockchainConfig config) {
        return chainId != null && config != null && chainId.equals(config.getPublicChainId());
    }

    /** chainId của Besu private, null nếu cấu hình không phải số. */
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

    /**
     * chainId null = anchor legacy (trước khi lưu cột chainId) → luôn là Besu
     * private. So sánh số để không phụ thuộc vào việc config viết "1337" hay "01337".
     */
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
