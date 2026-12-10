package jakarta.ecofarm_backend.modules.verification.facade.impl;

import jakarta.ecofarm_backend.common.dto.response.ExceptionResponse;
import jakarta.ecofarm_backend.common.dto.response.ProofBundle;
import jakarta.ecofarm_backend.common.dto.response.ProofEvent;
import jakarta.ecofarm_backend.common.dto.response.ProofLeaf;
import jakarta.ecofarm_backend.common.dto.response.RecallInfo;
import jakarta.ecofarm_backend.common.enums.AnchorStatus;
import jakarta.ecofarm_backend.common.enums.AuthenticityStatus;
import jakarta.ecofarm_backend.common.enums.ErrorCode;
import jakarta.ecofarm_backend.common.enums.VerificationStatus;
import jakarta.ecofarm_backend.infrastructure.service.ProofBundleView;
import jakarta.ecofarm_backend.infrastructure.service.QrTokenCodec;
import jakarta.ecofarm_backend.infrastructure.service.TraceService;
import jakarta.ecofarm_backend.infrastructure.service.TraceView;
import jakarta.ecofarm_backend.modules.verification.dto.AuthenticityInfo;
import jakarta.ecofarm_backend.modules.verification.dto.BatchInfo;
import jakarta.ecofarm_backend.modules.verification.dto.BlockchainStatus;
import jakarta.ecofarm_backend.modules.verification.dto.CertificateInfo;
import jakarta.ecofarm_backend.modules.verification.dto.EventData;
import jakarta.ecofarm_backend.modules.verification.dto.GreenhouseInfo;
import jakarta.ecofarm_backend.modules.verification.dto.ProofBundleResponse;
import jakarta.ecofarm_backend.modules.verification.dto.PublicTrace;
import jakarta.ecofarm_backend.modules.verification.dto.QcMetricInfo;
import jakarta.ecofarm_backend.modules.verification.dto.ScanInfo;
import jakarta.ecofarm_backend.modules.verification.dto.VarietyInfo;
import jakarta.ecofarm_backend.modules.verification.dto.VerifyResult;
import jakarta.ecofarm_backend.modules.verification.facade.TraceFacade;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.util.List;

@ApplicationScoped
public class TraceFacadeImpl implements TraceFacade {

    private static final Logger log = LogManager.getLogger(TraceFacadeImpl.class);

    @Inject
    private TraceService traceService;

    @Inject
    @ConfigProperty(name = "nlu.eco.farm.qr.anomaly.max-scan-count", defaultValue = "10")
    private Integer maxScanCount;

    @Inject
    @ConfigProperty(name = "nlu.eco.farm.qr.anomaly.distinct-ip-threshold", defaultValue = "3")
    private Integer distinctIpThreshold;

    @Inject
    @ConfigProperty(name = "nlu.eco.farm.qr.anomaly.window-minutes", defaultValue = "10")
    private Integer windowMinutes;

    @Override
    public PublicTrace getTrace(String code) {
        return getTrace(code, null, null);
    }

    @Override
    public PublicTrace getTrace(String code, String clientIp, String userAgent) {
        log.debug("getTrace code={}", code);
        TraceView view = requireTrace(code);
        PublicTrace trace = mapToResponse(view);
        trace.setScanInfo(recordScan(code, clientIp, userAgent));
        return trace;
    }

    @Override
    public VerifyResult verifyTrace(String code) {
        TraceView view = requireTrace(code);
        return mapVerifyResult(traceService.verify(code, view));
    }

    @Override
    public ProofBundleResponse getProofBundle(String code) {
        TraceView view = requireTrace(code);
        return ProofBundleResponse.builder()
                .code(view.code())
                .trace(mapToResponse(view))
                .proof(mapProof(traceService.buildProof(view)))
                .verification(mapVerifyResult(traceService.verify(code, view)))
                .build();
    }

    private TraceView requireTrace(String code) {
        TraceView view = traceService.load(code);
        if (view == null) {
            throw qrNotFound();
        }
        return view;
    }

    private ScanInfo recordScan(String code, String clientIp, String userAgent) {
        TraceService.ScanResultView result = traceService.recordScan(code, clientIp, userAgent, maxScanCount, distinctIpThreshold, windowMinutes);
        if (result == null) {
            return null;
        }
        return ScanInfo.builder()
                .scanCount(result.scanCount())
                .lastScannedAt(result.lastScannedAt())
                .suspicious(result.suspicious())
                .warningMessage(result.warningMessage())
                .build();
    }

    private WebApplicationException qrNotFound() {
        return new WebApplicationException(Response.status(Response.Status.NOT_FOUND).type(MediaType.APPLICATION_JSON).entity(ExceptionResponse.builder().code(Response.Status.NOT_FOUND.getStatusCode()).errorCode(ErrorCode.QR_NOT_FOUND.name()).message("Không tìm thấy mã truy xuất").isSuccess(false).build()).build());
    }

    private PublicTrace mapToResponse(TraceView view) {
        PublicTrace.PublicTraceBuilder trace = PublicTrace.builder()
                .code(view.code())
                .authenticity(mapAuthenticity(view))
                .certificates(mapCertificates(view.certificates()))
                .metrics(mapMetrics(view.metrics()))
                .timeline(mapTimeline(view.timeline()));

        if (view.batchCode() != null) {
            BatchInfo batch = BatchInfo.builder().batchCode(view.batchCode()).status(view.batchStatus()).varietyName(view.varietyName()).greenhouseCode(view.greenhouseCode()).greenhouseName(view.greenhouseName()).sowDate(view.sowDate()).harvestDate(view.harvestDate()).activatedAt(view.activatedAt()).active(view.batchActive()).publishPublic(view.publishPublic()).recalled(view.recalled()).build();
            trace.batch(batch);
        }

        if (view.varietyCode() != null) {
            trace.variety(VarietyInfo.builder().code(view.varietyCode()).name(view.varietyName()).build());
        }
        if (view.greenhouseCode() != null) {
            trace.greenhouse(GreenhouseInfo.builder().code(view.greenhouseCode()).name(view.greenhouseName()).build());
        }

        if (view.merkleRoot() != null) {
            trace.blockchain(mapBlockchain(view));
        }
        if (view.recalls() != null && !view.recalls().isEmpty()) {
            trace.recall(mapRecall(view.recalls().get(0)));
        }
        return trace.build();
    }

    private AuthenticityInfo mapAuthenticity(TraceView view) {
        var builder = AuthenticityInfo.builder();
        if (view.signedPayload() != null && view.signature() != null) {
            builder.status(AuthenticityStatus.SIGNED.name());
            builder.alg(view.signatureAlg() != null ? view.signatureAlg() : QrTokenCodec.ALGORITHM);
            builder.kid(view.signingKid());
            builder.payload(view.signedPayload());
            builder.signature(view.signature());
            builder.signedAt(view.signedAt());
        } else {
            builder.status(AuthenticityStatus.LEGACY_UNSIGNED.name());
        }
        return builder.build();
    }

    private List<CertificateInfo> mapCertificates(List<TraceView.CertificateView> certificates) {
        if (certificates == null) {
            return null;
        }
        return certificates.stream().map(certificate -> CertificateInfo.builder()
                .certType(certificate.certType())
                .certNo(certificate.certNo())
                .validFrom(certificate.validFrom() != null ? certificate.validFrom().toString() : null)
                .validTo(certificate.validTo() != null ? certificate.validTo().toString() : null)
                .build()).toList();
    }

    private QcMetricInfo mapMetrics(TraceView.MetricView metrics) {
        if (metrics == null) {
            return null;
        }
        return QcMetricInfo.builder()
                .brix(metrics.brix())
                .avgWeightKg(metrics.avgWeightKg())
                .passed(metrics.passed())
                .inspectedAt(metrics.inspectedAt())
                .build();
    }

    private List<EventData> mapTimeline(List<TraceView.EventView> timeline) {
        if (timeline == null) {
            return null;
        }
        return timeline.stream().map(event -> EventData.builder()
                .seq(event.seq())
                .eventType(event.eventType())
                .status(event.status())
                .recordedAt(event.recordedAt())
                .eventHash(event.eventHash())
                .actorRef(event.actorRef())
                .build()).toList();
    }

    private BlockchainStatus mapBlockchain(TraceView view) {
        TraceView.AnchorView anchor = traceService.selectAnchor(view.anchors());

        VerificationStatus status = VerificationStatus.UNVERIFIED;
        String chainName = null;
        String txHash = null;
        Long anchoredAt = null;
        String explorerUrl = null;

        if (anchor != null) {
            chainName = traceService.chainName(anchor.chainId());
            txHash = anchor.txHash();
            anchoredAt = anchor.anchoredAt();
            explorerUrl = traceService.explorerUrl(anchor);
            if (AnchorStatus.CONFIRMED.name().equalsIgnoreCase(anchor.status())) {
                status = VerificationStatus.VERIFIED;
            } else if (AnchorStatus.PENDING.name().equalsIgnoreCase(anchor.status())) {
                status = VerificationStatus.PENDING;
            }
        }

        return BlockchainStatus.builder().anchored(VerificationStatus.VERIFIED == status).chainName(chainName).merkleRoot(view.merkleRoot()).txHash(txHash).anchoredAt(anchoredAt).explorerUrl(explorerUrl).status(status.name()).leafCount(view.leafCount()).chainId(anchor != null ? anchor.chainId() : null).contractAddress(anchor != null ? anchor.contractAddress() : null).blockNumber(anchor != null ? anchor.blockNumber() : null).build();
    }

    private RecallInfo mapRecall(TraceView.RecallView recall) {
        return RecallInfo.builder()
                .reason(recall.reason())
                .createdAt(recall.createdAt())
                .revokeTxHash(recall.revokeTxHash())
                .build();
    }

    private VerifyResult mapVerifyResult(TraceService.VerifyResultView view) {
        return VerifyResult.builder()
                .code(view.code())
                .result(view.result())
                .storedRoot(view.storedRoot())
                .computedRoot(view.computedRoot())
                .onChainRoot(view.onChainRoot())
                .txHash(view.txHash())
                .blockNumber(view.blockNumber())
                .anchoredAt(view.anchoredAt())
                .explorerUrl(view.explorerUrl())
                .signature(view.signature())
                .signatureAlg(view.signatureAlg())
                .chain(view.chain())
                .chainId(view.chainId())
                .contractAddress(view.contractAddress())
                .confirmations(view.confirmations())
                .requiredConfirmations(view.requiredConfirmations())
                .snapshotId(view.snapshotId())
                .recalled(view.recalled())
                .checkedAt(view.checkedAt())
                .message(view.message())
                .build();
    }

    private ProofBundle mapProof(ProofBundleView view) {
        return ProofBundle.builder()
                .batchCode(view.batchCode())
                .batchIdHash(view.batchIdHash())
                .hashAlgorithm(view.hashAlgorithm())
                .canonicalization(view.canonicalization())
                .salt(view.salt())
                .merkleRoot(view.merkleRoot())
                .leaves(view.leaves().stream().map(this::mapProofLeaf).toList())
                .events(view.events().stream().map(this::mapProofEvent).toList())
                .anchor(view.anchor())
                .generatedAt(view.generatedAt())
                .build();
    }

    private ProofLeaf mapProofLeaf(ProofBundleView.LeafView view) {
        return ProofLeaf.builder()
                .seq(view.seq())
                .eventHash(view.eventHash())
                .leaf(view.leaf())
                .proof(view.proof())
                .build();
    }

    private ProofEvent mapProofEvent(ProofBundleView.EventView view) {
        ProofBundleView.EventPayload payload = view.payload();
        EventData data = EventData.builder()
                .seq(payload.seq())
                .eventType(payload.eventType())
                .status(payload.status())
                .recordedAt(payload.recordedAt())
                .eventHash(payload.eventHash())
                .actorRef(payload.actorRef())
                .build();
        return ProofEvent.builder()
                .seq(view.seq())
                .eventType(view.eventType())
                .payload(data)
                .build();
    }

    static boolean isQrExpired(long iatEpochSeconds, long nowEpochSeconds, int expiryDays) {
        return TraceService.isQrExpired(iatEpochSeconds, nowEpochSeconds, expiryDays);
    }
}
