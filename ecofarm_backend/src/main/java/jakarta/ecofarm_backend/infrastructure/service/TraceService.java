package jakarta.ecofarm_backend.infrastructure.service;

import lombok.Builder;

import java.util.List;

public interface TraceService {

    TraceView load(String code);

    VerifyResultView verify(String code, TraceView view);

    ProofBundleView buildProof(TraceView view);

    TraceView.AnchorView selectAnchor(List<TraceView.AnchorView> anchors);

    String chainName(Integer chainId);

    String explorerUrl(TraceView.AnchorView anchor);

    ScanResultView recordScan(String code, String clientIp, String userAgent, int maxScanCount, int distinctIpThreshold, int windowMinutes);

    static boolean isQrExpired(long iatEpochSeconds, long nowEpochSeconds, int expiryDays) {
        return nowEpochSeconds > iatEpochSeconds + (long) expiryDays * 86400L;
    }

    @Builder
    record ScanResultView(
            int scanCount,
            long lastScannedAt,
            boolean suspicious,
            String warningMessage
    ) {}

    @Builder
    record VerifyResultView(
            String code,
            String result,
            String storedRoot,
            String computedRoot,
            String onChainRoot,
            String txHash,
            Long blockNumber,
            Long anchoredAt,
            String explorerUrl,
            String signature,
            String signatureAlg,
            String chain,
            Integer chainId,
            String contractAddress,
            Integer confirmations,
            Integer requiredConfirmations,
            Long snapshotId,
            boolean recalled,
            long checkedAt,
            String message
    ) {}
}
