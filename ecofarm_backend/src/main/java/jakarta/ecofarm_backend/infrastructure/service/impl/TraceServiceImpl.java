package jakarta.ecofarm_backend.infrastructure.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.ecofarm_backend.common.dto.response.AnchorResponse;
import jakarta.ecofarm_backend.common.enums.AnchorStatus;
import jakarta.ecofarm_backend.common.enums.SignatureStatus;
import jakarta.ecofarm_backend.common.enums.VerifyResultStatus;
import jakarta.ecofarm_backend.common.util.BlockchainChainUtil;
import jakarta.ecofarm_backend.config.BlockchainConfig;
import jakarta.ecofarm_backend.infrastructure.blockchain.BesuClient;
import jakarta.ecofarm_backend.infrastructure.blockchain.BlockchainClient;
import jakarta.ecofarm_backend.infrastructure.blockchain.PolygonClient;
import jakarta.ecofarm_backend.infrastructure.cache.AnchorRootCache;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.CultivationEvent;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.QrCode;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.QrScanLog;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.AnchorData;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.TraceData;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.TraceEventData;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.VerTraceRepository;
import jakarta.ecofarm_backend.infrastructure.service.MerkleBatchingService;
import jakarta.ecofarm_backend.infrastructure.service.MerkleTreeService;
import jakarta.ecofarm_backend.infrastructure.service.ProofBundleView;
import jakarta.ecofarm_backend.infrastructure.service.QrCodeService;
import jakarta.ecofarm_backend.infrastructure.service.QrScanLogService;
import jakarta.ecofarm_backend.infrastructure.service.QrTokenCodec;
import jakarta.ecofarm_backend.infrastructure.service.QrSigningService;
import jakarta.ecofarm_backend.infrastructure.service.TraceService;
import jakarta.ecofarm_backend.infrastructure.service.TraceView;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.web3j.abi.FunctionEncoder;
import org.web3j.abi.datatypes.Function;
import org.web3j.abi.datatypes.generated.Bytes32;
import org.web3j.crypto.Hash;
import org.web3j.utils.Numeric;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

@ApplicationScoped
public class TraceServiceImpl implements TraceService {

    private static final Logger log = LogManager.getLogger(TraceServiceImpl.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String GET_MERKLE_ROOT = "getMerkleRoot";

    @Inject
    private PolygonClient polygonClient;

    @Inject
    private BesuClient besuClient;

    @Inject
    private BlockchainConfig blockchainConfig;

    @Inject
    private MerkleBatchingService merkleBatchingService;

    @Inject
    private MerkleTreeService merkleTreeService;

    @Inject
    private AnchorRootCache anchorRootCache;

    @Inject
    private QrTokenCodec qrTokenCodec;

    @Inject
    private QrSigningService qrSigningService;

    @Inject
    private VerTraceRepository verTraceRepository;

    @Inject
    private QrCodeService qrCodeService;

    @Inject
    private QrScanLogService qrScanLogService;

    @Inject
    @ConfigProperty(name = "nlu.eco.farm.qr.expiry-days", defaultValue = "7")
    private Integer qrExpiryDays;

    @Override
    public TraceView load(String code) {
        TraceData data = verTraceRepository.load(code);
        if (data == null) {
            return null;
        }
        return toTraceView(data);
    }

    private TraceView toTraceView(TraceData data) {
        List<TraceView.CertificateView> certs = null;
        if (data.getCertificates() != null) {
            certs = data.getCertificates().stream()
                    .map(c -> new TraceView.CertificateView(c.getCertType(), c.getCertNo(), c.getValidFrom(), c.getValidTo()))
                    .toList();
        }
        List<TraceView.EventView> timeline = null;
        if (data.getTimeline() != null) {
            timeline = data.getTimeline().stream()
                    .map(e -> new TraceView.EventView(e.getSeq(), e.getEventType(), e.getStatus(), e.getRecordedAt(), e.getEventHash(), e.getActorRef()))
                    .toList();
        }
        TraceView.MetricView metric = null;
        if (data.getMetrics() != null) {
            metric = new TraceView.MetricView(data.getMetrics().getBrix(), data.getMetrics().getAvgWeightKg(), data.getMetrics().getPassed(), data.getMetrics().getInspectedAt());
        }
        List<TraceView.AnchorView> anchors = null;
        if (data.getAnchors() != null) {
            anchors = data.getAnchors().stream()
                    .map(a -> new TraceView.AnchorView(a.getId(), a.getSnapshotId(), a.getChainId(), a.getContractAddress(), a.getTxHash(), a.getBlockNumber(), a.getConfirmations(), a.getStatus(), a.getAnchoredAt(), a.getExplorerUrl(), a.getRequiredConfirmations()))
                    .toList();
        }
        List<TraceView.RecallView> recalls = null;
        if (data.getRecalls() != null) {
            recalls = data.getRecalls().stream()
                    .map(r -> new TraceView.RecallView(r.getReason(), r.getCreatedAt(), r.getRevokeTxHash()))
                    .toList();
        }
        return new TraceView(
                data.getCode(), data.getSerial(), data.getQrStatus(), data.getPackageCode(),
                data.getBatchId(), data.getBatchCode(), data.getBatchStatus(),
                data.getSowDate(), data.getHarvestDate(), data.getActivatedAt(), data.getSaltEnc(),
                data.getGreenhouseId(), data.getGreenhouseCode(), data.getGreenhouseName(),
                data.getVarietyCode(), data.getVarietyName(),
                certs, timeline, metric,
                data.getMerkleRoot(), data.getLeafCount(), data.getSnapshotId(),
                data.getSigningKid(), data.getSignedPayload(), data.getSignature(), data.getSignedAt(), data.getSignatureAlg(),
                anchors, recalls,
                data.getBatchActive(), data.getPublishPublic(), data.getRecalled()
        );
    }

    @Override
    public ScanResultView recordScan(String code, String clientIp, String userAgent, int maxScanCount, int distinctIpThreshold, int windowMinutes) {
        try {
            QrCode qr = qrCodeService.findByCode(code);
            if (qr == null) {
                return null;
            }
            long now = System.currentTimeMillis();
            int newScanCount = (qr.getScanCount() != null ? qr.getScanCount() : 0) + 1;
            qr.setScanCount(newScanCount);
            qr.setLastScannedAt(now);
            qrCodeService.merge(qr);

            QrScanLog scanLog = QrScanLog.builder()
                    .qrCode(qr)
                    .ipAddr(clientIp)
                    .userAgent(userAgent)
                    .scannedAt(now)
                    .build();
            qrScanLogService.persist(scanLog);

            long windowStart = now - (long) windowMinutes * 60_000L;
            long distinctIps = qrScanLogService.countDistinctIpSince(qr.getId(), windowStart);
            boolean overScanLimit = newScanCount > maxScanCount;
            boolean multiIpBurst = distinctIps >= distinctIpThreshold;
            boolean suspicious = overScanLimit || multiIpBurst;

            String warningMessage = null;
            if (multiIpBurst) {
                warningMessage = "Cảnh báo bất thường: mã QR được quét từ " + distinctIps + " IP khác nhau trong " + windowMinutes + " phút (nghi ngờ sao chép tem)";
            } else if (overScanLimit) {
                warningMessage = "Cảnh báo bất thường: mã QR đã được quét " + newScanCount + " lần (vượt ngưỡng " + maxScanCount + " lần)";
            }

            return ScanResultView.builder().scanCount(newScanCount).lastScannedAt(now).suspicious(suspicious).warningMessage(warningMessage).build();
        } catch (Exception e) {
            log.warn("Không ghi được scan log cho code={}: {}", code, e.getMessage());
            return null;
        }
    }

    private String batchKey(String batchCode, Long batchId) {
        return batchCode != null ? batchCode : String.valueOf(batchId);
    }

    private BlockchainClient selectClient(Integer chainId) {
        if (chainId == null) {
            return null;
        }
        if (BlockchainChainUtil.isPublicChain(chainId, blockchainConfig)) {
            return polygonClient;
        }
        if (BlockchainChainUtil.isPrivateChain(chainId, blockchainConfig)) {
            return besuClient;
        }
        return null;
    }

    @Override
    public String chainName(Integer chainId) {
        if (BlockchainChainUtil.isPublicChain(chainId, blockchainConfig)) {
            return "Polygon Amoy";
        }
        if (BlockchainChainUtil.isPrivateChain(chainId, blockchainConfig)) {
            return "Besu Private";
        }
        return chainId != null ? "Chain " + chainId : null;
    }

    private String buildGetRootCalldata(String batchCode, Long batchId) {
        String batchIdHash = Hash.sha3String(batchKey(batchCode, batchId));
        Function function = new Function(GET_MERKLE_ROOT,
                Collections.singletonList(new Bytes32(Numeric.hexStringToByteArray(batchIdHash))),
                Collections.emptyList());
        return FunctionEncoder.encode(function);
    }

    @Override
    public VerifyResultView verify(String code, TraceView view) {
        long checkedAt = System.currentTimeMillis();
        TraceView.AnchorView anchor = selectAnchor(view.anchors());

        String storedRoot = view.merkleRoot();
        Integer requiredConfirmations = blockchainConfig.getRequiredConfirmations();

        VerifyResultView.VerifyResultViewBuilder builder = VerifyResultView.builder()
                .code(code)
                .checkedAt(checkedAt)
                .recalled(Boolean.TRUE.equals(view.recalled()))
                .storedRoot(storedRoot)
                .snapshotId(view.snapshotId())
                .signatureAlg(view.signatureAlg())
                .requiredConfirmations(requiredConfirmations);

        if (anchor != null) {
            Integer chainId = anchor.chainId();
            builder.txHash(anchor.txHash())
                    .blockNumber(anchor.blockNumber())
                    .anchoredAt(anchor.anchoredAt())
                    .explorerUrl(explorerUrl(anchor))
                    .chain(chainName(chainId))
                    .chainId(chainId)
                    .contractAddress(anchor.contractAddress())
                    .confirmations(anchor.confirmations());
        }

        QrTokenCodec.ParsedQr token = null;
        if (view.signedPayload() != null && !view.signedPayload().isBlank()) {
            if (view.signature() == null || view.signature().isBlank()) {
                return builder.signature(SignatureStatus.INVALID.name())
                        .result(VerifyResultStatus.SIGNATURE_INVALID.name())
                        .message("Tem có payload nhưng thiếu chữ ký").build();
            }
            try {
                token = qrTokenCodec.parse(view.signedPayload());
            } catch (IllegalArgumentException e) {
                return builder.signature(SignatureStatus.INVALID.name())
                        .result(VerifyResultStatus.SIGNATURE_INVALID.name())
                        .message("Payload QR không hợp lệ").build();
            }
            if (!qrSigningService.knowsKey(token.kid())) {
                return builder.signature(SignatureStatus.UNKNOWN_KEY.name())
                        .result(VerifyResultStatus.UNKNOWN_KEY.name())
                        .message("Tem dùng khoá ký chưa được hỗ trợ (kid=" + token.kid() + ")").build();
            }
            if (!qrSigningService.verify(token.kid(), view.signedPayload(), view.signature())) {
                return builder.signature(SignatureStatus.INVALID.name())
                        .result(VerifyResultStatus.SIGNATURE_INVALID.name())
                        .message("Chữ ký tem không hợp lệ — tem không do EcoFarm phát hành hoặc đã bị sửa").build();
            }
            if (!token.code().equals(view.code())
                    || (view.batchCode() != null && !token.batchCode().equals(view.batchCode()))
                    || (view.serial() != null && token.serial() != view.serial())) {
                return builder.signature(SignatureStatus.INVALID.name())
                        .result(VerifyResultStatus.MISMATCH.name())
                        .message("Payload trong tem không khớp dữ liệu tem trong hệ thống").build();
            }
            builder.signature(SignatureStatus.VALID.name());

            if (TraceService.isQrExpired(token.iat(), checkedAt / 1000L, qrExpiryDays)) {
                return builder.result(VerifyResultStatus.EXPIRED.name())
                        .message("Tem đã hết hạn: QR chỉ có giá trị trong " + qrExpiryDays + " ngày kể từ khi ký").build();
            }
        } else {
            builder.signature(SignatureStatus.LEGACY_UNSIGNED.name());
        }

        if (storedRoot == null || view.timeline() == null || view.timeline().isEmpty()) {
            return builder.result(VerifyResultStatus.UNAVAILABLE.name())
                    .message("Chưa có snapshot Merkle cho mã này").build();
        }

        if (token != null && !token.rootHex().equalsIgnoreCase(storedRoot)) {
            return builder.result(VerifyResultStatus.STALE.name())
                    .message("Root trong tem không khớp snapshot hiện tại — tem đã cũ hoặc lô đã được neo lại").build();
        }

        // Load raw data for merkle computation (CultivationEvent entities needed by MerkleTreeService)
        TraceData rawData = verTraceRepository.load(code);
        String computedRoot;
        try {
            computedRoot = merkleTreeService.buildTree(rawData.getSaltEnc(), rawData.getEvents()).merkleRoot();
        } catch (IllegalArgumentException e) {
            return builder.result(VerifyResultStatus.UNAVAILABLE.name())
                    .message("Snapshot không có sự kiện để dựng lại Merkle root").build();
        }
        builder.computedRoot(computedRoot);

        if (!storedRoot.equalsIgnoreCase(computedRoot)) {
            return builder.result(VerifyResultStatus.MISMATCH.name())
                    .message("Root trong DB khác root tính lại từ dữ liệu sự kiện — dữ liệu có thể đã bị chỉnh sửa").build();
        }

        if (anchor == null) {
            return builder.result(VerifyResultStatus.UNAVAILABLE.name())
                    .message("Chưa có anchor trên blockchain cho snapshot này").build();
        }

        Integer chainId = anchor.chainId();
        BlockchainClient client = selectClient(chainId);
        if (client == null) {
            return builder.result(VerifyResultStatus.UNAVAILABLE.name())
                    .message("Chain " + chainId + " chưa được hỗ trợ xác thực (Polygon Amoy và private chain Besu)").build();
        }

        String cacheKey = chainId + ":" + anchor.txHash();
        String onChainRoot = anchorRootCache.get(cacheKey);
        if (onChainRoot == null) {
            try {
                onChainRoot = extractMerkleRootFromInput(client.getTransactionInput(anchor.txHash()));
            } catch (Exception e) {
                log.warn("Không đọc được input giao dịch {} trên chain {}: {}", anchor.txHash(), chainId, e.getMessage());
            }
            if (onChainRoot == null && anchor.contractAddress() != null && !anchor.contractAddress().isBlank()) {
                try {
                    onChainRoot = normalizeRoot(client.callContract(anchor.contractAddress(), buildGetRootCalldata(view.batchCode(), view.batchId())));
                } catch (Exception e) {
                    log.warn("Không đọc được Merkle root từ contract {} trên chain {}: {}", anchor.contractAddress(), chainId, e.getMessage());
                }
            }
            if (onChainRoot != null) {
                anchorRootCache.put(cacheKey, onChainRoot);
            }
        }
        builder.onChainRoot(onChainRoot);
        if (onChainRoot == null) {
            return builder.result(VerifyResultStatus.UNAVAILABLE.name())
                    .message("Không đọc được root trên " + chainName(chainId) + ", vui lòng thử lại sau").build();
        }

        int confirmations;
        try {
            confirmations = client.getConfirmations(anchor.txHash());
        } catch (Exception e) {
            log.warn("Không đọc được confirmations cho {}: {}", anchor.txHash(), e.getMessage());
            return builder.result(VerifyResultStatus.UNAVAILABLE.name())
                    .message("Không kiểm tra được số block xác nhận trên " + chainName(chainId)).build();
        }
        builder.confirmations(confirmations);
        if (requiredConfirmations != null && confirmations < requiredConfirmations) {
            return builder.result(VerifyResultStatus.PENDING.name())
                    .message("Đã ghi nhận giao dịch neo, đang chờ xác nhận blockchain ("
                            + confirmations + "/" + requiredConfirmations + ")").build();
        }

        if (!onChainRoot.equalsIgnoreCase(computedRoot)) {
            return builder.result(VerifyResultStatus.MISMATCH.name())
                    .message("Root trên chain khác root tính lại — dữ liệu đã bị chỉnh sửa sau khi neo").build();
        }

        if (Boolean.TRUE.equals(view.recalled())) {
            return builder.result(VerifyResultStatus.RECALLED.name())
                    .message("Lô hàng đã bị thu hồi — không sử dụng sản phẩm từ lô này").build();
        }

        return builder.result(VerifyResultStatus.MATCH.name())
                .message("Dữ liệu khớp với root trên " + chainName(chainId) + " — xác thực thành công").build();
    }

    @Override
    public TraceView.AnchorView selectAnchor(List<TraceView.AnchorView> anchors) {
        if (anchors == null || anchors.isEmpty()) {
            return null;
        }
        return anchors.stream()
                .filter(a -> a.txHash() != null && !a.txHash().isBlank())
                .max(Comparator.comparingInt(this::anchorScore)
                        .thenComparingLong(a -> a.id() != null ? a.id() : Long.MIN_VALUE))
                .orElse(null);
    }

    private int anchorScore(TraceView.AnchorView anchor) {
        int score = 0;
        if (BlockchainChainUtil.isPublicChain(anchor.chainId(), blockchainConfig)) {
            score += 100;
        }
        if (AnchorStatus.CONFIRMED.name().equalsIgnoreCase(anchor.status())) {
            score += 50;
        }
        return score;
    }

    private String extractMerkleRootFromInput(String input) {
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

    private String normalizeRoot(String value) {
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

    @Override
    public String explorerUrl(TraceView.AnchorView anchor) {
        if (anchor.explorerUrl() != null) {
            return anchor.explorerUrl();
        }
        if (anchor.txHash() != null && BlockchainChainUtil.isPublicChain(anchor.chainId(), blockchainConfig)) {
            return blockchainConfig.publicTxUrl(anchor.txHash());
        }
        return null;
    }

    @Override
    public ProofBundleView buildProof(TraceView view) {
        TraceData rawData = verTraceRepository.load(view.code());
        List<String> leafHashes = List.of();
        List<ProofBundleView.LeafView> leaves = new ArrayList<>();
        List<TraceView.EventView> events = view.timeline() != null ? view.timeline() : List.of();

        if (rawData != null && rawData.getEvents() != null && !rawData.getEvents().isEmpty()) {
            try {
                MerkleBatchingService.BatchResult batchResult = merkleBatchingService.buildBatch(rawData.getEvents(), rawData.getSaltEnc());
                leafHashes = batchResult.leafHashes();
                for (int i = 0; i < leafHashes.size(); i++) {
                    TraceView.EventView ev = i < events.size() ? events.get(i) : null;
                    List<String> proof = batchResult.proofs().get(i);
                    leaves.add(new ProofBundleView.LeafView(
                            i + 1,
                            ev != null ? ev.eventHash() : null,
                            leafHashes.get(i),
                            proof
                    ));
                }
            } catch (IllegalArgumentException ignored) {
            }
        }

        List<ProofBundleView.EventView> proofEvents = new ArrayList<>();
        if (view.timeline() != null) {
            for (TraceView.EventView event : view.timeline()) {
                ProofBundleView.EventPayload payload = new ProofBundleView.EventPayload(
                        event.seq(), event.eventType(), event.status(),
                        event.recordedAt(), event.eventHash(), event.actorRef());
                proofEvents.add(new ProofBundleView.EventView(event.seq(), event.eventType(), payload));
            }
        }

        TraceView.AnchorView selected = selectAnchor(view.anchors());
        AnchorResponse anchor = null;
        if (selected != null) {
            anchor = AnchorResponse.builder()
                    .id(selected.id())
                    .chainId(selected.chainId())
                    .contractAddress(selected.contractAddress())
                    .txHash(selected.txHash())
                    .blockNumber(selected.blockNumber())
                    .confirmations(selected.confirmations())
                    .status(selected.status())
                    .anchoredAt(selected.anchoredAt())
                    .explorerUrl(selected.explorerUrl())
                    .build();
        }

        return new ProofBundleView(
                view.batchCode(),
                Hash.sha3String(batchKey(view.batchCode(), view.batchId())),
                "keccak256",
                "RFC8785",
                view.saltEnc() != null ? String.valueOf(view.saltEnc()) : null,
                view.merkleRoot(),
                leaves,
                proofEvents,
                anchor,
                System.currentTimeMillis()
        );
    }

    private List<String> buildLeafHashes(TraceData data) {
        if (data == null || data.getEvents() == null || data.getEvents().isEmpty()) {
            return List.of();
        }
        try {
            return merkleTreeService.buildTree(data.getSaltEnc(), data.getEvents()).leafHashes();
        } catch (IllegalArgumentException e) {
            return List.of();
        }
    }
}
