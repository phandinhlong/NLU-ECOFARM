package jakarta.ecofarm_backend.modules.ver.facade.impl;

import jakarta.ecofarm_backend.common.dto.response.BatchInfo;
import jakarta.ecofarm_backend.common.dto.response.AuthenticityInfo;
import jakarta.ecofarm_backend.common.dto.response.BlockchainStatus;
import jakarta.ecofarm_backend.common.dto.response.EventData;
import jakarta.ecofarm_backend.common.dto.response.ExceptionResponse;
import jakarta.ecofarm_backend.common.dto.response.GreenhouseInfo;
import jakarta.ecofarm_backend.common.dto.response.ProofBundle;
import jakarta.ecofarm_backend.common.dto.response.ProofBundleResponse;
import jakarta.ecofarm_backend.common.dto.response.ProofEvent;
import jakarta.ecofarm_backend.common.dto.response.ProofLeaf;
import jakarta.ecofarm_backend.common.dto.response.PublicChainStatus;
import jakarta.ecofarm_backend.common.dto.response.PublicTrace;
import jakarta.ecofarm_backend.common.dto.response.ScanInfo;
import jakarta.ecofarm_backend.common.dto.response.VarietyInfo;
import jakarta.ecofarm_backend.common.dto.response.VerifyResult;
import jakarta.ecofarm_backend.common.enums.AnchorStatusEnum;
import jakarta.ecofarm_backend.common.enums.AuthenticityStatus;
import jakarta.ecofarm_backend.common.enums.BlockchainStatusEnum;
import jakarta.ecofarm_backend.common.enums.ErrorCode;
import jakarta.ecofarm_backend.common.enums.SignatureStatus;
import jakarta.ecofarm_backend.common.enums.VerifyResultStatus;
import jakarta.ecofarm_backend.common.util.BlockchainChainUtil;
import jakarta.ecofarm_backend.common.enums.AnchorStatus;
import jakarta.ecofarm_backend.common.enums.VerificationStatus;
import jakarta.ecofarm_backend.config.BlockchainConfig;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Anchor;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.CultivationEvent;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.QrCode;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.QrScanLog;
import jakarta.ecofarm_backend.infrastructure.service.QrCodeService;
import jakarta.ecofarm_backend.infrastructure.service.QrScanLogService;
import jakarta.ecofarm_backend.modules.blockchain.client.BesuClient;
import jakarta.ecofarm_backend.modules.blockchain.client.BlockchainClient;
import jakarta.ecofarm_backend.modules.blockchain.client.PolygonClient;
import jakarta.ecofarm_backend.infrastructure.service.MerkleTreeService;
import jakarta.ecofarm_backend.infrastructure.service.QrSigningService;
import jakarta.ecofarm_backend.infrastructure.service.QrTokenCodec;
import jakarta.ecofarm_backend.modules.ver.cache.AnchorRootCache;
import jakarta.ecofarm_backend.modules.ver.facade.TraceFacade;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.TraceData;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.VerTraceRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.web3j.abi.FunctionEncoder;
import org.web3j.abi.datatypes.Function;
import org.web3j.abi.datatypes.generated.Bytes32;
import org.web3j.crypto.Hash;
import org.web3j.utils.Numeric;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

@ApplicationScoped
public class TraceFacadeImpl implements TraceFacade {

    private static final Logger log = LogManager.getLogger(TraceFacadeImpl.class);

    private static final ObjectMapper MAPPER = new ObjectMapper();
    
    private static final String RESULT_MATCH = "MATCH";
    private static final String RESULT_MISMATCH = "MISMATCH";
    private static final String RESULT_UNAVAILABLE = "UNAVAILABLE";

    private static final String GET_MERKLE_ROOT = "getMerkleRoot";

    @Inject
    private VerTraceRepository traceRepository;

    @Inject
    private PolygonClient polygonClient;

    @Inject
    private BesuClient besuClient;

    @Inject
    private BlockchainConfig blockchainConfig;

    @Inject
    private MerkleTreeService merkleTreeService;

    @Inject
    private AnchorRootCache anchorRootCache;

    @Inject
    private QrTokenCodec qrTokenCodec;

    @Inject
    private QrSigningService qrSigningService;

    @Inject
    private QrCodeService qrCodeService;

    @Inject
    private QrScanLogService qrScanLogService;

    @Inject
    @ConfigProperty(name = "nlu.eco.farm.qr.anomaly.max-scan-count", defaultValue = "10")
    private Integer maxScanCount;

    @Inject
    @ConfigProperty(name = "nlu.eco.farm.qr.anomaly.distinct-ip-threshold", defaultValue = "3")
    private Integer distinctIpThreshold;

    @Inject
    @ConfigProperty(name = "nlu.eco.farm.qr.anomaly.window-minutes", defaultValue = "10")
    private Integer windowMinutes;

    @Inject
    @ConfigProperty(name = "nlu.eco.farm.qr.expiry-days", defaultValue = "7")
    private Integer qrExpiryDays;

    @Override
    public PublicTrace getTrace(String code) {
        return getTrace(code, null, null);
    }

    @Override
    public PublicTrace getTrace(String code, String clientIp, String userAgent) {
        log.info("getTrace code={}", code);
        TraceData data = requireTrace(code);
        PublicTrace trace = mapToResponse(data);
        trace.setScanInfo(recordScan(code, clientIp, userAgent));
        return trace;
    }

    @Override
    public VerifyResult verifyTrace(String code) {
        return doVerify(code, requireTrace(code));
    }

    @Override
    public ProofBundleResponse getProofBundle(String code) {
        TraceData data = requireTrace(code);
        return ProofBundleResponse.builder()
                .code(data.getCode())
                .trace(mapToResponse(data))
                .proof(mapProof(data))
                .verification(doVerify(code, data))
                .build();
    }

    private TraceData requireTrace(String code) {
        TraceData data = traceRepository.load(code);
        if (data == null) {
            throw qrNotFound();
        }
        return data;
    }

    /**
     * Ghi nhận lượt quét tem (FR-PCK-006). Lỗi ghi log không được làm hỏng
     * luồng tra cứu công khai.
     */
    private ScanInfo recordScan(String code, String clientIp, String userAgent) {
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

            return ScanInfo.builder().scanCount(newScanCount).lastScannedAt(now).suspicious(suspicious).warningMessage(warningMessage).build();
        } catch (Exception e) {
            log.warn("Không ghi được scan log cho code={}: {}", code, e.getMessage());
            return null;
        }
    }

    // Cùng quy ước batchKey -> batchIdHash với module packaging để contract đọc đúng root
    private String batchKey(TraceData data) {
        return data.getBatchCode() != null ? data.getBatchCode() : String.valueOf(data.getBatchId());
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

    private String chainName(Integer chainId) {
        if (BlockchainChainUtil.isPublicChain(chainId, blockchainConfig)) {
            return "Polygon Amoy";
        }
        if (BlockchainChainUtil.isPrivateChain(chainId, blockchainConfig)) {
            return "Besu Private";
        }
        return chainId != null ? "Chain " + chainId : null;
    }

    // contract BlockchainAnchoring: getMerkleRoot(bytes32 batchId) -> bytes32
    private String buildGetRootCalldata(TraceData data) {
        String batchIdHash = Hash.sha3String(batchKey(data));
        Function function = new Function(GET_MERKLE_ROOT, Collections.singletonList(new Bytes32(Numeric.hexStringToByteArray(batchIdHash))), Collections.emptyList());
        return FunctionEncoder.encode(function);
    }

    private VerifyResult doVerify(String code, TraceData data) {
        long checkedAt = System.currentTimeMillis();
        PublicChainStatus anchor = selectAnchor(data.getAnchors());

        String storedRoot = data.getMerkleRoot();
        Integer requiredConfirmations = blockchainConfig.getRequiredConfirmations();

        VerifyResult.VerifyResultBuilder builder = VerifyResult.builder().code(code).checkedAt(checkedAt).recalled(Boolean.TRUE.equals(data.getRecalled())).storedRoot(storedRoot).snapshotId(data.getSnapshotId()).signatureAlg(data.getSignatureAlg()).requiredConfirmations(requiredConfirmations);

        if (anchor != null) {
            Integer chainId = anchor.getChainId();
            builder.txHash(anchor.getTxHash()).blockNumber(anchor.getBlockNumber()).anchoredAt(anchor.getAnchoredAt()).explorerUrl(explorerUrl(anchor)).chain(chainName(chainId)).chainId(chainId).contractAddress(anchor.getContractAddress()).confirmations(anchor.getConfirmations());
        }

        // 1. Xác thực chữ ký (defense in depth; app đã xác thực offline trước khi gọi API).
        QrTokenCodec.ParsedQr token = null;
        if (data.getSignedPayload() != null && !data.getSignedPayload().isBlank()) {
            if (data.getSignature() == null || data.getSignature().isBlank()) {
                return builder.signature(SignatureStatus.INVALID.name()).result(VerifyResultStatus.SIGNATURE_INVALID.name()).message("Tem có payload nhưng thiếu chữ ký").build();
            }
            try {
                token = qrTokenCodec.parse(data.getSignedPayload());
            } catch (IllegalArgumentException e) {
                return builder.signature(SignatureStatus.INVALID.name()).result(VerifyResultStatus.SIGNATURE_INVALID.name()).message("Payload QR không hợp lệ").build();
            }
            if (!qrSigningService.knowsKey(token.kid())) {
                return builder.signature(SignatureStatus.UNKNOWN_KEY.name()).result(VerifyResultStatus.UNKNOWN_KEY.name()).message("Tem dùng khoá ký chưa được hỗ trợ (kid=" + token.kid() + ")").build();
            }
            if (!qrSigningService.verify(token.kid(), data.getSignedPayload(), data.getSignature())) {
                return builder.signature(SignatureStatus.INVALID.name()).result(VerifyResultStatus.SIGNATURE_INVALID.name()).message("Chữ ký tem không hợp lệ — tem không do EcoFarm phát hành hoặc đã bị sửa").build();
            }
            if (!token.code().equals(data.getCode()) || (data.getBatchCode() != null && !token.batchCode().equals(data.getBatchCode())) || (data.getSerial() != null && token.serial() != data.getSerial())) {
                return builder.signature(SignatureStatus.INVALID.name()).result(VerifyResultStatus.MISMATCH.name()).message("Payload trong tem không khớp dữ liệu tem trong hệ thống").build();
            }
            builder.signature(SignatureStatus.VALID.name());

            // Tem chỉ có giá trị trong N ngày kể từ lúc ký (iat nằm trong payload đã ký).
            if (isQrExpired(token.iat(), checkedAt / 1000L, qrExpiryDays)) {
                return builder.result(VerifyResultStatus.EXPIRED.name()).message("Tem đã hết hạn: QR chỉ có giá trị trong " + qrExpiryDays + " ngày kể từ khi ký").build();
            }
        } else {
            builder.signature(SignatureStatus.LEGACY_UNSIGNED.name());
        }

        if (storedRoot == null || data.getEvents() == null || data.getEvents().isEmpty()) {
            return builder.result(VerifyResultStatus.UNAVAILABLE.name()).message("Chưa có snapshot Merkle cho mã này").build();
        }

        // 2. Root trong token phải trùng snapshot đang dùng để xác thực.
        if (token != null && !token.rootHex().equalsIgnoreCase(storedRoot)) {
            return builder.result(VerifyResultStatus.STALE.name()).message("Root trong tem không khớp snapshot hiện tại — tem đã cũ hoặc lô đã được neo lại").build();
        }

        // 3. Dựng lại Merkle root từ dữ liệu sự kiện và so với root đã lưu.
        String computedRoot;
        try {
            computedRoot = merkleTreeService.buildTree(data.getSaltEnc(), data.getEvents()).merkleRoot();
        } catch (IllegalArgumentException e) {
            return builder.result(VerifyResultStatus.UNAVAILABLE.name()).message("Snapshot không có sự kiện để dựng lại Merkle root").build();
        }
        builder.computedRoot(computedRoot);

        if (!storedRoot.equalsIgnoreCase(computedRoot)) {
            return builder.result(VerifyResultStatus.MISMATCH.name()).message("Root trong DB khác root tính lại từ dữ liệu sự kiện — dữ liệu có thể đã bị chỉnh sửa").build();
        }

        if (anchor == null) {
            return builder.result(VerifyResultStatus.UNAVAILABLE.name()).message("Chưa có anchor trên blockchain cho snapshot này").build();
        }

        Integer chainId = anchor.getChainId();
        BlockchainClient client = selectClient(chainId);
        if (client == null) {
            return builder.result(VerifyResultStatus.UNAVAILABLE.name()).message("Chain " + chainId + " chưa được hỗ trợ xác thực (Polygon Amoy và private chain Besu)").build();
        }

        // 4. Đọc root thật trên chain. Anchor hiện tại là self-transfer chứa JSON
        //    payload trong calldata, nên đọc eth_getTransactionByHash.input trước.
        //    Chỉ fallback sang contract call khi anchor có contractAddress.
        String cacheKey = chainId + ":" + anchor.getTxHash();
        String onChainRoot = anchorRootCache.get(cacheKey);
        if (onChainRoot == null) {
            try {
                onChainRoot = extractMerkleRootFromInput(client.getTransactionInput(anchor.getTxHash()));
            } catch (Exception e) {
                log.warn("Không đọc được input giao dịch {} trên chain {}: {}", anchor.getTxHash(), chainId, e.getMessage());
            }
            if (onChainRoot == null && anchor.getContractAddress() != null && !anchor.getContractAddress().isBlank()) {
                try {
                    onChainRoot = normalizeRoot(client.callContract(anchor.getContractAddress(), buildGetRootCalldata(data)));
                } catch (Exception e) {
                    log.warn("Không đọc được Merkle root từ contract {} trên chain {}: {}", anchor.getContractAddress(), chainId, e.getMessage());
                }
            }
            if (onChainRoot != null) {
                anchorRootCache.put(cacheKey, onChainRoot);
            }
        }
        builder.onChainRoot(onChainRoot);
        if (onChainRoot == null) {
            return builder.result(VerifyResultStatus.UNAVAILABLE.name()).message("Không đọc được root trên " + chainName(chainId) + ", vui lòng thử lại sau").build();
        }

        // 5. Đủ confirmations mới được coi là đã neo.
        int confirmations;
        try {
            confirmations = client.getConfirmations(anchor.getTxHash());
        } catch (Exception e) {
            log.warn("Không đọc được confirmations cho {}: {}", anchor.getTxHash(), e.getMessage());
            return builder.result(VerifyResultStatus.UNAVAILABLE.name()).message("Không kiểm tra được số block xác nhận trên " + chainName(chainId)).build();
        }
        builder.confirmations(confirmations);
        if (requiredConfirmations != null && confirmations < requiredConfirmations) {
            return builder.result(VerifyResultStatus.PENDING.name()).message("Đã ghi nhận giao dịch neo, đang chờ xác nhận blockchain (" + confirmations + "/" + requiredConfirmations + ")").build();
        }

        if (!onChainRoot.equalsIgnoreCase(computedRoot)) {
            return builder.result(VerifyResultStatus.MISMATCH.name()).message("Root trên chain khác root tính lại — dữ liệu đã bị chỉnh sửa sau khi neo").build();
        }

        if (Boolean.TRUE.equals(data.getRecalled())) {
            return builder.result(VerifyResultStatus.RECALLED.name()).message("Lô hàng đã bị thu hồi — không sử dụng sản phẩm từ lô này").build();
        }

        return builder.result(VerifyResultStatus.MATCH.name()).message("Dữ liệu khớp với root trên " + chainName(chainId) + " — xác thực thành công").build();
    }

    /**
     * Anchor được ưu tiên: chain public đã CONFIRMED (bằng chứng công khai),
     * sau đó chain private, cuối cùng là anchor mới nhất có txHash.
     */
    private PublicChainStatus selectAnchor(List<PublicChainStatus> anchors) {
        if (anchors == null || anchors.isEmpty()) {
            return null;
        }
        return anchors.stream().filter(a -> a.getTxHash() != null && !a.getTxHash().isBlank()).max(Comparator.comparingInt(this::anchorScore).thenComparingLong(a -> a.getId() != null ? a.getId() : Long.MIN_VALUE)).orElse(null);
    }

    private int anchorScore(PublicChainStatus anchor) {
        int score = 0;
        if (BlockchainChainUtil.isPublicChain(anchor.getChainId(), blockchainConfig)) {
            score += 100;
        }
        if (AnchorStatusEnum.CONFIRMED.name().equalsIgnoreCase(anchor.getStatus())) {
            score += 50;
        }
        return score;
    }

    /**
     * Anchoring ghi JSON UTF-8 vào input của self-transfer. Trả về merkleRoot
     * nếu input đúng định dạng; null nếu là calldata contract hoặc dữ liệu lạ.
     */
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

    /**
     * Chuẩn hoá root về {@code 0x} + 64 hex thường. Trả null nếu không hợp lệ
     * để không bao giờ so sánh/“đoán” một root sai.
     */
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

    private String explorerUrl(PublicChainStatus anchor) {
        if (anchor.getExplorerUrl() != null) {
            return anchor.getExplorerUrl();
        }
        if (anchor.getTxHash() != null && BlockchainChainUtil.isPublicChain(anchor.getChainId(), blockchainConfig)) {
            return blockchainConfig.publicTxUrl(anchor.getTxHash());
        }
        return null;
    }

    private WebApplicationException qrNotFound() {
        return new WebApplicationException(Response.status(Response.Status.NOT_FOUND).type(MediaType.APPLICATION_JSON).entity(ExceptionResponse.builder().code(Response.Status.NOT_FOUND.getStatusCode()).errorCode(ErrorCode.QR_NOT_FOUND.name()).message("Không tìm thấy mã truy xuất").isSuccess(false).build()).build());
    }

    private PublicTrace mapToResponse(TraceData data) {
        PublicTrace.PublicTraceBuilder trace = PublicTrace.builder()
                .code(data.getCode())
                .authenticity(mapAuthenticity(data))
                .certificates(data.getCertificates())
                .metrics(data.getMetrics())
                .timeline(data.getTimeline());

        if (data.getBatchCode() != null) {
            // `batchStatus` đã được VerTraceRepositoryImpl nạp sẵn; thiếu dòng .status(...)
            // thì BatchInfo.status luôn null và trang tra cứu phải tự bịa trạng thái.
            BatchInfo batch = BatchInfo.builder().batchCode(data.getBatchCode()).status(data.getBatchStatus()).varietyName(data.getVarietyName()).greenhouseCode(data.getGreenhouseCode()).greenhouseName(data.getGreenhouseName()).sowDate(data.getSowDate()).harvestDate(data.getHarvestDate()).activatedAt(data.getActivatedAt()).active(data.getBatchActive()).publishPublic(data.getPublishPublic()).recalled(data.getRecalled()).build();
            trace.batch(batch);
        }

        if (data.getVarietyCode() != null) {
            trace.variety(VarietyInfo.builder().code(data.getVarietyCode()).name(data.getVarietyName()).build());
        }
        if (data.getGreenhouseCode() != null) {
            trace.greenhouse(GreenhouseInfo.builder().code(data.getGreenhouseCode()).name(data.getGreenhouseName()).build());
        }

        if (data.getMerkleRoot() != null) {
            trace.blockchain(mapBlockchain(data));
        }
        if (data.getRecalls() != null && !data.getRecalls().isEmpty()) {
            trace.recall(data.getRecalls().get(0));
        }
        return trace.build();
    }

    private AuthenticityInfo mapAuthenticity(TraceData data) {
        var authenticityInfoBuilder = AuthenticityInfo.builder();
        if (data.getSignedPayload() != null && data.getSignature() != null) {
            authenticityInfoBuilder.status(AuthenticityStatus.SIGNED.name());
            authenticityInfoBuilder.alg(data.getSignatureAlg() != null ? data.getSignatureAlg() : QrTokenCodec.ALGORITHM);
            authenticityInfoBuilder.kid(data.getSigningKid());
            authenticityInfoBuilder.payload(data.getSignedPayload());
            authenticityInfoBuilder.signature(data.getSignature());
            authenticityInfoBuilder.signedAt(data.getSignedAt());
        } else {
            authenticityInfoBuilder.status(AuthenticityStatus.LEGACY_UNSIGNED.name());
        }
        return authenticityInfoBuilder.build();
    }

    private BlockchainStatus mapBlockchain(TraceData data) {
        PublicChainStatus anchor = selectAnchor(data.getAnchors());

        BlockchainStatusEnum status = BlockchainStatusEnum.UNVERIFIED;
        String chainName = null;
        String txHash = null;
        Long anchoredAt = null;
        String explorerUrl = null;

        if (anchor != null) {
            chainName = chainName(anchor.getChainId());
            txHash = anchor.getTxHash();
            anchoredAt = anchor.getAnchoredAt();
            explorerUrl = explorerUrl(anchor);
            if (AnchorStatusEnum.CONFIRMED.name().equalsIgnoreCase(anchor.getStatus())) {
                status = BlockchainStatusEnum.VERIFIED;
            } else if (AnchorStatusEnum.PENDING.name().equalsIgnoreCase(anchor.getStatus())) {
                status = BlockchainStatusEnum.PENDING;
            }
        }

        return BlockchainStatus.builder().anchored(BlockchainStatusEnum.VERIFIED == status).chainName(chainName).merkleRoot(data.getMerkleRoot()).txHash(txHash).anchoredAt(anchoredAt).explorerUrl(explorerUrl).status(status.name()).leafCount(data.getLeafCount()).chainId(anchor != null ? anchor.getChainId() : null).contractAddress(anchor != null ? anchor.getContractAddress() : null).blockNumber(anchor != null ? anchor.getBlockNumber() : null).build();
    }

    private ProofBundle mapProof(TraceData data) {
        ProofBundle.ProofBundleBuilder proof = ProofBundle.builder()
                .batchCode(data.getBatchCode())
                .batchIdHash(Hash.sha3String(batchKey(data)))
                .hashAlgorithm("keccak256")
                .canonicalization("RFC8785")
                .salt(data.getSaltEnc() != null ? String.valueOf(data.getSaltEnc()) : null)
                .merkleRoot(data.getMerkleRoot())
                .generatedAt(System.currentTimeMillis());

        List<String> leafHashes = buildLeafHashes(data);
        List<CultivationEvent> events = data.getEvents() != null ? data.getEvents() : List.of();
        List<ProofLeaf> leaves = new ArrayList<>();
        for (int i = 0; i < leafHashes.size(); i++) {
            leaves.add(ProofLeaf.builder()
                    .seq(i + 1)
                    .eventHash(i < events.size() ? events.get(i).getEventHash() : null)
                    .leaf(leafHashes.get(i))
                    .build());
        }
        proof.leaves(leaves);

        if (data.getTimeline() != null) {
            List<ProofEvent> proofEvents = new ArrayList<>();
            for (EventData e : data.getTimeline()) {
                proofEvents.add(ProofEvent.builder()
                        .seq(e.getSeq())
                        .eventType(e.getEventType())
                        .payload(e)
                        .build());
            }
            proof.events(proofEvents);
        }

        PublicChainStatus anchor = selectAnchor(data.getAnchors());
        if (anchor != null) {
            proof.anchor(Anchor.builder()
                    .chainId(anchor.getChainId())
                    .contractAddress(anchor.getContractAddress())
                    .txHash(anchor.getTxHash())
                    .blockNumber(anchor.getBlockNumber())
                    .status(anchor.getStatus())
                    .anchoredAt(anchor.getAnchoredAt())
                    .explorerUrl(anchor.getExplorerUrl())
                    .build());
        }
        return proof.build();
    }

    private List<String> buildLeafHashes(TraceData data) {
        if (data.getEvents() == null || data.getEvents().isEmpty()) {
            return List.of();
        }
        try {
            return merkleTreeService.buildTree(data.getSaltEnc(), data.getEvents()).leafHashes();
        } catch (IllegalArgumentException e) {
            return List.of();
        }
    }

    /**
     * Tem hết hạn khi thời điểm kiểm tra vượt quá {@code expiryDays} kể từ lúc ký.
     * Tách static (package-private) để unit-test không cần CDI. Dùng {@code long}
     * cho phép nhân số ngày để tránh tràn int.
     */
    static boolean isQrExpired(long iatEpochSeconds, long nowEpochSeconds, int expiryDays) {
        return nowEpochSeconds > iatEpochSeconds + (long) expiryDays * 86400L;
    }
}
