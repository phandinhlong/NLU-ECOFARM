package jakarta.ecofarm_backend.modules.packaging.facade.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.ecofarm_backend.common.dto.ActorContext;
import jakarta.ecofarm_backend.common.dto.request.ActivateBatchRequest;
import jakarta.ecofarm_backend.common.dto.request.AuditLogParam;
import jakarta.ecofarm_backend.common.dto.request.ExportedBatchCriteria;
import jakarta.ecofarm_backend.common.dto.request.ExportQrLabelsRequest;
import jakarta.ecofarm_backend.common.dto.request.ExtraQrRequest;
import jakarta.ecofarm_backend.common.dto.response.ActivateResponse;
import jakarta.ecofarm_backend.common.dto.response.BaseResponse;
import jakarta.ecofarm_backend.common.dto.response.CursorPageResponse;
import jakarta.ecofarm_backend.common.dto.response.ExportedBatchResponse;
import jakarta.ecofarm_backend.common.dto.response.ExtraQrResponse;
import jakarta.ecofarm_backend.common.dto.response.PackageResponse;
import jakarta.ecofarm_backend.common.dto.response.PageResponse;
import jakarta.ecofarm_backend.common.dto.response.QrCodeListResponse;
import jakarta.ecofarm_backend.common.dto.response.QrExportHistoryResponse;
import jakarta.ecofarm_backend.common.enums.AnchorStatus;
import jakarta.ecofarm_backend.common.enums.BatchEvent;
import jakarta.ecofarm_backend.common.dto.response.QrLabelResponse;
import jakarta.ecofarm_backend.common.enums.BatchStatus;
import jakarta.ecofarm_backend.common.enums.ErrorCode;
import jakarta.ecofarm_backend.common.enums.EventChainStatus;
import jakarta.ecofarm_backend.common.enums.EventReviewStatus;
import jakarta.ecofarm_backend.common.enums.EventType;
import jakarta.ecofarm_backend.common.util.BlockchainChainUtil;
import jakarta.ecofarm_backend.common.exception.ConflictException;
import jakarta.ecofarm_backend.common.exception.EntityNotFoundException;
import jakarta.ecofarm_backend.config.BlockchainConfig;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Anchor;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.AuditLog;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Batch;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.CultivationEvent;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.MerkleSnapshot;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.OutboxEvent;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.PackageEntity;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.QrCode;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.AnchorRepository;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.AuditLogRepository;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.BatchRepository;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.CultivationEventRepository;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.MerkleSnapshotRepository;
import jakarta.ecofarm_backend.infrastructure.service.MerkleTreeService;
import jakarta.ecofarm_backend.infrastructure.service.OutboxEventService;
import jakarta.ecofarm_backend.infrastructure.service.QrLabelExportService;
import jakarta.ecofarm_backend.infrastructure.service.QrSigningService;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.PackageRepository;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.QrCodeRepository;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.UserRepository;
import jakarta.ecofarm_backend.modules.packaging.facade.PackagingFacade;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.web3j.crypto.Hash;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

@ApplicationScoped
public class PackagingFacadeImpl implements PackagingFacade {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Pattern APP_QR_CODE = Pattern.compile("^[0-9A-Za-z]{24}$");

    @Inject
    private BatchRepository batchRepository;

    @Inject
    private CultivationEventRepository cultivationEventRepository;

    @Inject
    private PackageRepository packageRepository;

    @Inject
    private QrCodeRepository qrCodeRepository;

    @Inject
    private MerkleSnapshotRepository snapshotRepository;

    @Inject
    private AnchorRepository anchorRepository;

    @Inject
    private OutboxEventService outboxEventService;

    @Inject
    private AuditLogRepository auditLogRepository;

    @Inject
    private UserRepository userRepository;

    @Inject
    private MerkleTreeService merkleTreeService;

    @Inject
    private QrLabelExportService qrLabelExportService;

    @Inject
    private QrSigningService qrSigningService;

    @Inject
    private BlockchainConfig blockchainConfig;

    @Inject
    @ConfigProperty(name = "nlu.eco.farm.frontend.base.url", defaultValue = "http://localhost:3000")
    private String frontendBaseUrl;

    @Override
    @Transactional
    public BaseResponse<ActivateResponse> activateBatch(Long batchId, ActivateBatchRequest request, ActorContext actor) {

        Long actorId = actor != null ? actor.actorId() : null;
        String ipAddr = actor != null ? actor.ipAddr() : null;

        Batch batch = batchRepository.findById(batchId);
        if (batch == null) {
            throw new EntityNotFoundException(ErrorCode.BATCH_NOT_FOUND);
        }

        if (request.getVersion() != null && batch.getVersion() != null
                && !request.getVersion().equals(batch.getVersion())) {
            throw new ConflictException(ErrorCode.OPTIMISTIC_LOCK_CONFLICT,
                    List.of("Expected version " + batch.getVersion() + " but got " + request.getVersion()));
        }

        List<CultivationEvent> events = cultivationEventRepository.findByBatchIdOrderBySeqAsc(batchId);
        List<String> missing = validateActivationPreconditions(batch, events);
        if (!missing.isEmpty()) {
            throw new ConflictException(ErrorCode.ACTIVATION_PRECONDITION_FAILED, missing);
        }

        if (Boolean.TRUE.equals(request.getPublishPublic())) {
            batch.setPublishPublic(true);
        }

        long now = System.currentTimeMillis();

        PackageEntity pkg = new PackageEntity();
        pkg.setBatch(batch);
        pkg.setPackageCode("PKG-" + (batch.getBatchCode() != null ? batch.getBatchCode() : batchId) + "-" + now);
        pkg.setUnitCount(request.getUnitCount());
        pkg.setPackedBy(userRepository.findById(actorId).orElse(null));
        pkg.setPackedAt(now);
        packageRepository.persist(pkg);

        MerkleTreeService.MerkleResult merkle = merkleTreeService.buildTree(batch.getSaltEnc(), events);
        MerkleSnapshot snapshot = MerkleSnapshot.builder()
                .batch(batch)
                .merkleRoot(merkle.merkleRoot())
                .leafCount(merkle.leafHashes().size())
                .build();
        snapshotRepository.persist(snapshot);

        BatchStatus currentStatus = batch.getStatus() != null ? BatchStatus.valueOf(batch.getStatus()) : BatchStatus.QC_PASSED;
        batch.setStatus(currentStatus.canFire(BatchEvent.START_ANCHORING)
                ? currentStatus.fire(BatchEvent.START_ANCHORING).name()
                : BatchStatus.ANCHORING.name());
        batch.setActivatedAt(now);
        batchRepository.save(batch);

        Integer anchorChainId = batch.isPublishPublic()
                ? blockchainConfig.getPublicChainId()
                : BlockchainChainUtil.privateChainId(blockchainConfig);
        Anchor anchor = Anchor.builder()
                .snapshot(snapshot)
                .chainId(anchorChainId)
                .status(AnchorStatus.PENDING.name())
                .build();
        anchorRepository.persist(anchor);

        String batchKey = batch.getBatchCode() != null ? batch.getBatchCode() : String.valueOf(batchId);
        String batchIdHash = Hash.sha3String(batchKey);
        int nextSeq = outboxEventService.findNextSeqByBatchIdHash(batchIdHash);
        String eventPayload = buildFinalizePayload(batch, snapshot, pkg, merkle.merkleRoot());
        OutboxEvent outbox = OutboxEvent.builder().batchIdHash(batchIdHash).seq(nextSeq).eventData(eventPayload).status(OutboxEvent.OutboxStatus.PENDING).attempts(0).build();
        outboxEventService.persist(outbox);

        auditLogRepository.persist(buildAuditLog(AuditLogParam.builder()
                .actorId(actorId)
                .action("BATCH_ACTIVATE")
                .entity("batches")
                .entityId(batchId)
                .detail(toJson(Map.of(
                        "packageId", pkg.getId(),
                        "packageCode", pkg.getPackageCode(),
                        "unitCount", pkg.getUnitCount(),
                        "snapshotId", snapshot.getId(),
                        "merkleRoot", merkle.merkleRoot(),
                        "leafCount", merkle.leafHashes().size(),
                        "outboxId", outbox.getId()
                )))
                .ipAddr(ipAddr)
                .build()));

        PackageResponse pkgResp = PackageResponse.builder()
                .id(pkg.getId())
                .batchId(pkg.getBatch() != null ? pkg.getBatch().getId() : null)
                .packageCode(pkg.getPackageCode())
                .unitCount(pkg.getUnitCount())
                .packedBy(pkg.getPackedBy() != null ? pkg.getPackedBy().getId() : null)
                .packedAt(pkg.getPackedAt())
                .build();

        ActivateResponse response = ActivateResponse.builder()
                .batchId(batchId)
                .status(batch.getStatus())
                .packageInfo(pkgResp)
                .snapshotId(snapshot.getId())
                .merkleRoot(merkle.merkleRoot())
                .leafCount(merkle.leafHashes().size())
                .statusUrl("/api/v1/block-chain/batches/" + batchId + "/anchor-status")
                .build();

        return BaseResponse.build(response);
    }

    @Override
    @Transactional
    public byte[] exportQrLabels(Long batchId, ExportQrLabelsRequest request, ActorContext actor) {

        Long actorId = actor != null ? actor.actorId() : null;
        String ipAddr = actor != null ? actor.ipAddr() : null;

        boolean reprint = request.isReprint();
        Integer fromSerial = request.getFromSerial();
        Integer toSerial = request.getToSerial();
        String format = request.getFormat();

        Batch batch = batchRepository.findById(batchId);
        if (batch == null) {
            throw new EntityNotFoundException(ErrorCode.BATCH_NOT_FOUND);
        }

        if (!BatchStatus.ACTIVE.name().equalsIgnoreCase(batch.getStatus())) {
            throw new ConflictException(ErrorCode.BATCH_NOT_ACTIVE, List.of("Batch status is '" + batch.getStatus() + "', required 'ACTIVE'"));
        }

        PackageEntity pkg = packageRepository.findLatestByBatchId(batchId);
        if (pkg == null) {
            throw new EntityNotFoundException(ErrorCode.PACKAGE_NOT_FOUND);
        }
        int unitCount = pkg.getUnitCount() != null ? pkg.getUnitCount() : 0;

        if (fromSerial != null && fromSerial < 1 || toSerial != null && toSerial < 1 || (fromSerial != null && toSerial != null && fromSerial > toSerial)) {
            throw new ConflictException(ErrorCode.INVALID_SERIAL_RANGE, List.of("Invalid serial range: fromSerial=" + fromSerial + ", toSerial=" + toSerial));
        }

        long now = System.currentTimeMillis();
        int existingCount = qrCodeRepository.countByPackageId(pkg.getId());

        requireNoExtraQrCodes(existingCount, unitCount);
        MerkleSnapshot snapshot = requireSignableSnapshot(batchId);
        List<QrCode> codesToPrint;

        if (existingCount == 0) {
            List<QrCode> generated = generateSerialBatch(batch, pkg, snapshot, 1, unitCount, "PRINTED", now);
            codesToPrint = filterByRange(generated, fromSerial, toSerial);

            auditLogRepository.persist(buildAuditLog(AuditLogParam.builder()
                    .actorId(actorId)
                    .action("QR_GENERATED")
                    .entity("packages")
                    .entityId(pkg.getId())
                    .detail(toJson(Map.of(
                            "batchId", batchId,
                            "unitCount", unitCount,
                            "printedCount", codesToPrint.size(),
                            "format", normalizeFormat(format)
                    )))
                    .ipAddr(ipAddr)
                    .build()));
        } else {

            if (existingCount < unitCount) {
                ensureAllQrCodes(batch, pkg, snapshot, unitCount, now);
            }

            List<QrCode> allExisting = qrCodeRepository.findByPackageIdOrderBySerialAsc(pkg.getId(), null, null);

            boolean hasNewCodes = allExisting.stream()
                    .filter(qr -> inRange(qr, fromSerial, toSerial))
                    .anyMatch(qr -> "GENERATED".equalsIgnoreCase(qr.getStatus()));

            if (!reprint && !hasNewCodes) {
                throw new ConflictException(ErrorCode.QR_ALREADY_GENERATED,
                        List.of("QR codes already generated (" + existingCount + " labels). Pass reprint=true to reprint."));
            }

            codesToPrint = filterByRange(allExisting, fromSerial, toSerial);
            if (codesToPrint.isEmpty()) {
                throw new ConflictException(ErrorCode.INVALID_SERIAL_RANGE, List.of("No QR codes found in serial range"));
            }

            for (QrCode qr : codesToPrint) {
                boolean codeRewritten = ensureScannableCode(qr);
                if (reprint) {
                    int currentReprints = qr.getReprintCount() != null ? qr.getReprintCount() : 0;
                    qr.setReprintCount(currentReprints + 1);
                }
                if (codeRewritten || qr.getSignedPayload() == null || qr.getSignature() == null) {
                    applySignature(qr, batch, snapshot, now);
                }
                qr.setStatus("PRINTED");
                qr.setPrintedAt(now);
                qrCodeRepository.merge(qr);
            }

            auditLogRepository.persist(buildAuditLog(AuditLogParam.builder()
                    .actorId(actorId)
                    .action(reprint ? "QR_REPRINT" : "QR_GENERATED")
                    .entity("packages")
                    .entityId(pkg.getId())
                    .detail(toJson(Map.of(
                            "batchId", batchId,
                            "printedCount", codesToPrint.size(),
                            "fromSerial", fromSerial != null ? fromSerial : 1,
                            "toSerial", toSerial != null ? toSerial : unitCount,
                            "format", normalizeFormat(format)
                    )))
                    .ipAddr(ipAddr)
                    .build()));
        }

        String normalizedFormat = normalizeFormat(format);
        return switch (normalizedFormat) {
            case "zpl" -> qrLabelExportService.exportZpl(batch, codesToPrint, reprint, frontendBaseUrl);
            case "csv" -> qrLabelExportService.exportCsv(batch, codesToPrint, reprint, frontendBaseUrl);
            default -> qrLabelExportService.exportPdf(batch, codesToPrint, reprint, frontendBaseUrl);
        };
    }

    @Override
    @Transactional
    public BaseResponse<QrLabelResponse> previewQrLabel(Long batchId, Integer serial) {

        Batch batch = batchRepository.findById(batchId);
        if (batch == null) {
            throw new EntityNotFoundException(ErrorCode.BATCH_NOT_FOUND);
        }

        if (!BatchStatus.ACTIVE.name().equalsIgnoreCase(batch.getStatus()) && !BatchStatus.ANCHORING.name().equalsIgnoreCase(batch.getStatus())) {
            throw new ConflictException(ErrorCode.BATCH_NOT_ACTIVE, List.of("Batch status is '" + batch.getStatus() + "', required 'ACTIVE' or 'ANCHORING'"));
        }

        PackageEntity pkg = packageRepository.findLatestByBatchId(batchId);
        if (pkg == null) {
            throw new EntityNotFoundException(ErrorCode.PACKAGE_NOT_FOUND);
        }

        int requestedSerial = serial != null ? serial : 1;
        int unitCount = pkg.getUnitCount() != null ? pkg.getUnitCount() : 0;
        if (requestedSerial < 1 || requestedSerial > unitCount) {
            throw new ConflictException(ErrorCode.INVALID_SERIAL_RANGE, List.of("Serial " + requestedSerial + " is outside package range 1.." + unitCount));
        }

        long now = System.currentTimeMillis();
        List<QrCode> existing = qrCodeRepository.findByPackageIdOrderBySerialAsc(pkg.getId(), null, null);
        QrCode qr = existing.stream().filter(item -> item.getSerial() != null && item.getSerial() == requestedSerial).findFirst().orElse(null);

        if (qr == null) {
            MerkleSnapshot snapshot = requireSignableSnapshot(batchId);
            List<QrCode> all = ensureAllQrCodes(batch, pkg, snapshot, unitCount, now);
            qr = all.stream()
                    .filter(item -> item.getSerial() != null && item.getSerial() == requestedSerial)
                    .findFirst()
                    .orElse(null);
        } else {
            boolean codeRewritten = ensureScannableCode(qr);
            if (codeRewritten || qr.getSignedPayload() == null || qr.getSignature() == null) {
                MerkleSnapshot snapshot = requireSignableSnapshot(batchId);
                applySignature(qr, batch, snapshot, now);
                qr = qrCodeRepository.merge(qr);
            }
        }

        if (qr == null) {
            throw new ConflictException(ErrorCode.INVALID_SERIAL_RANGE, List.of("Cannot build QR label for serial " + requestedSerial));
        }

        QrLabelResponse label = qrLabelExportService.buildLabelPreview(batch, pkg.getId(), qr, frontendBaseUrl);
        return BaseResponse.build(label);
    }

    @Override
    @Transactional
    public BaseResponse<List<QrLabelResponse>> listQrLabels(Long batchId) {

        Batch batch = batchRepository.findById(batchId);
        if (batch == null) {
            throw new EntityNotFoundException(ErrorCode.BATCH_NOT_FOUND);
        }

        if (!BatchStatus.ACTIVE.name().equalsIgnoreCase(batch.getStatus())
                && !BatchStatus.ANCHORING.name().equalsIgnoreCase(batch.getStatus())) {
            throw new ConflictException(ErrorCode.BATCH_NOT_ACTIVE,
                    List.of("Batch status is '" + batch.getStatus() + "', required 'ACTIVE' or 'ANCHORING'"));
        }

        PackageEntity pkg = packageRepository.findLatestByBatchId(batchId);
        if (pkg == null) {
            throw new EntityNotFoundException(ErrorCode.PACKAGE_NOT_FOUND);
        }

        int unitCount = pkg.getUnitCount() != null ? pkg.getUnitCount() : 0;
        if (unitCount <= 0) {
            return BaseResponse.build(List.of());
        }

        MerkleSnapshot snapshot = requireSignableSnapshot(batchId);
        long now = System.currentTimeMillis();
        List<QrCode> all = ensureAllQrCodes(batch, pkg, snapshot, unitCount, now);

        List<QrLabelResponse> labels = all.stream()
                .filter(qr -> qr.getSerial() != null && qr.getSerial() >= 1 && qr.getSerial() <= unitCount)
                .sorted(java.util.Comparator.comparing(QrCode::getSerial))
                .map(qr -> qrLabelExportService.buildLabelPreview(batch, pkg.getId(), qr, frontendBaseUrl))
                .toList();

        return BaseResponse.build(labels);
    }

    @Override
    public BaseResponse<QrCodeListResponse> findQrCodesPage(Long batchId, int page, int size, String keyword) {
        Batch batch = batchRepository.findById(batchId);
        if (batch == null) {
            throw new EntityNotFoundException(ErrorCode.BATCH_NOT_FOUND);
        }
        if (!BatchStatus.ACTIVE.name().equalsIgnoreCase(batch.getStatus())
                && !BatchStatus.ANCHORING.name().equalsIgnoreCase(batch.getStatus())) {
            throw new ConflictException(ErrorCode.BATCH_NOT_ACTIVE,
                    List.of("Batch status is '" + batch.getStatus() + "', required 'ACTIVE' or 'ANCHORING'"));
        }

        PackageEntity pkg = packageRepository.findLatestByBatchId(batchId);
        if (pkg == null) {

            return BaseResponse.build(QrCodeListResponse.empty(batchId, batch.getBatchCode()));
        }

        int safeSize = Math.min(Math.max(size, 1), 100);
        int safePage = Math.max(page, 0);
        String normalizedKeyword = (keyword == null || keyword.isBlank()) ? null : keyword.trim();

        List<QrCode> codes = qrCodeRepository.findPageByPackageId(
                pkg.getId(), normalizedKeyword, safePage * safeSize, safeSize);
        long total = qrCodeRepository.countPageByPackageId(pkg.getId(), normalizedKeyword);

        List<QrCodeListResponse.QrCodeItem> items = codes.stream()
                .map(qr -> QrCodeListResponse.QrCodeItem.builder()
                        .packageId(pkg.getId())
                        .serial(qr.getSerial())
                        .code(qr.getCode())
                        .status(qr.getStatus())
                        .signed(qr.getSignedPayload() != null && qr.getSignature() != null)
                        .signedAt(qr.getSignedAt())
                        .printedAt(qr.getPrintedAt())
                        .scanCount(qr.getScanCount())
                        .lastScannedAt(qr.getLastScannedAt())
                        .reprintCount(qr.getReprintCount())
                        .traceUrl(qrLabelExportService.buildLabelPreview(batch, pkg.getId(), qr, frontendBaseUrl).getTraceUrl())
                        .build())
                .toList();

        QrCodeListResponse body = QrCodeListResponse.builder()
                .batchId(batchId)
                .batchCode(batch.getBatchCode())
                .declaredUnitCount(pkg.getUnitCount())
                .totalCodes((long) qrCodeRepository.countByPackageId(pkg.getId()))
                .signedCodes(qrCodeRepository.countSignedByPackageId(pkg.getId()))
                .fromSerial(qrCodeRepository.findMinSerialByPackageId(pkg.getId()))
                .toSerial(qrCodeRepository.findMaxSerialByPackageId(pkg.getId()))
                .totalScans(qrCodeRepository.sumScanCountByPackageId(pkg.getId()))
                .page(new PageResponse<>(items, safePage, safeSize, total))
                .build();

        return BaseResponse.build(body);
    }

    @Override
    public BaseResponse<CursorPageResponse<ExportedBatchResponse>> findExportedBatches(ExportedBatchCriteria criteria) {        List<Batch> rows = batchRepository.findExportedPage(
                criteria.getBatchCodeFilter().orElse(null),
                criteria.getLastIndexFilter().orElse(null),
                ExportedBatchCriteria.LENGTH);

        boolean hasMore = rows.size() > ExportedBatchCriteria.LENGTH;
        List<Batch> page = hasMore ? rows.subList(0, ExportedBatchCriteria.LENGTH) : rows;
        List<ExportedBatchResponse> content = page.stream().map(this::toExportedBatchResponse).toList();
        Long lastIndex = page.isEmpty() ? null : page.get(page.size() - 1).getId();
        return BaseResponse.build(new CursorPageResponse<>(content, lastIndex, hasMore));
    }

    @Override
    public BaseResponse<List<QrExportHistoryResponse>> findQrExportHistory(Long batchId) {
        Batch batch = batchRepository.findById(batchId);
        if (batch == null) {
            throw new EntityNotFoundException(ErrorCode.BATCH_NOT_FOUND);
        }

        List<Long> packageIds = packageRepository.findByBatchIdOrderByIdAsc(batchId).stream()
                .map(PackageEntity::getId)
                .toList();
        if (packageIds.isEmpty()) {
            return BaseResponse.build(List.of());
        }

        List<QrExportHistoryResponse> history = auditLogRepository
                .findByEntityAndEntityIdInOrderByIdDesc("packages", packageIds, 100)
                .stream()
                .filter(log -> log.getAction() != null && log.getAction().startsWith("QR_"))
                .map(log -> QrExportHistoryResponse.builder()
                        .id(log.getId())
                        .action(log.getAction())
                        .actorId(log.getActor() != null ? log.getActor().getId() : null)
                        .actorName(log.getActor() != null ? log.getActor().getFullName() : null)
                        .packageId(log.getEntityId())
                        .detail(log.getDetail())
                        .ipAddr(log.getIpAddr())
                        .createdAt(log.getCreatedAt())
                        .build())
                .toList();

        return BaseResponse.build(history);
    }

    private ExportedBatchResponse toExportedBatchResponse(Batch batch) {
        PackageEntity pkg = packageRepository.findLatestByBatchId(batch.getId());

        int qrTotal = 0;
        int qrPrinted = 0;
        int qrGenerated = 0;
        long reprintTotal = 0;
        if (pkg != null) {
            qrTotal = qrCodeRepository.countByPackageId(pkg.getId());
            qrPrinted = qrCodeRepository.countByPackageIdAndStatus(pkg.getId(), "PRINTED");
            qrGenerated = qrCodeRepository.countByPackageIdAndStatus(pkg.getId(), "GENERATED");
            reprintTotal = qrCodeRepository.sumReprintCountByPackageId(pkg.getId());
        }

        Anchor privateAnchor = null;
        Anchor publicAnchor = null;
        MerkleSnapshot snapshot = snapshotRepository.findByBatchId(batch.getId());
        if (snapshot != null) {
            for (Anchor anchor : anchorRepository.findBySnapshotId(snapshot.getId())) {
                if (jakarta.ecofarm_backend.common.util.BlockchainChainUtil.isPublicChain(anchor.getChainId(), blockchainConfig)) {
                    if (publicAnchor == null || (anchor.getId() != null && publicAnchor.getId() != null
                            && anchor.getId() > publicAnchor.getId())) {
                        publicAnchor = anchor;
                    }
                } else if (privateAnchor == null || (anchor.getId() != null && privateAnchor.getId() != null
                        && anchor.getId() > privateAnchor.getId())) {
                    privateAnchor = anchor;
                }
            }
        }

        Anchor displayAnchor = (publicAnchor != null && publicAnchor.getTxHash() != null)
                ? publicAnchor
                : privateAnchor;
        return ExportedBatchResponse.builder()
                .batchId(batch.getId())
                .batchCode(batch.getBatchCode())
                .status(batch.getStatus())
                .greenhouseName(batch.getGreenhouse() != null ? batch.getGreenhouse().getName() : null)
                .varietyName(batch.getVariety() != null ? batch.getVariety().getName() : null)
                .harvestDate(batch.getHarvestDate() != null ? batch.getHarvestDate().toString() : null)
                .activatedAt(batch.getActivatedAt())
                .packageId(pkg != null ? pkg.getId() : null)
                .packageCode(pkg != null ? pkg.getPackageCode() : null)
                .unitCount(pkg != null ? pkg.getUnitCount() : null)
                .qrTotal(qrTotal)
                .qrPrinted(qrPrinted)
                .qrGenerated(qrGenerated)
                .reprintTotal(reprintTotal)
                .anchorStatus(displayAnchor != null ? displayAnchor.getStatus() : null)
                .privateTxHash(privateAnchor != null ? privateAnchor.getTxHash() : null)
                .publicTxHash(publicAnchor != null ? publicAnchor.getTxHash() : null)
                .build();
    }

    private List<QrCode> ensureAllQrCodes(Batch batch, PackageEntity pkg, MerkleSnapshot snapshot,
                                          int unitCount, long now) {
        List<QrCode> existing = qrCodeRepository.findByPackageIdOrderBySerialAsc(pkg.getId(), null, null);
        Set<Integer> existingSerials = new HashSet<>();
        for (QrCode item : existing) {
            if (item.getSerial() != null) {
                existingSerials.add(item.getSerial());
            }
        }

        boolean createdAny = false;
        for (int serial = 1; serial <= unitCount; serial++) {
            if (existingSerials.contains(serial)) {
                continue;
            }
            generateSerialBatch(batch, pkg, snapshot, serial, serial, "GENERATED", now);
            createdAny = true;
        }

        return createdAny
                ? qrCodeRepository.findByPackageIdOrderBySerialAsc(pkg.getId(), null, null)
                : existing;
    }

    @Override
    @Transactional
    public BaseResponse<ExtraQrResponse> generateExtraQrCodes(Long batchId, ExtraQrRequest request, ActorContext actor) {

        Long actorId = actor != null ? actor.actorId() : null;
        String ipAddr = actor != null ? actor.ipAddr() : null;

        if (request.getReason() == null || request.getReason().isBlank()) {
            throw new ConflictException(ErrorCode.EXTRA_QR_REASON_REQUIRED,
                    List.of("reason is required when generating extra QR codes"));
        }

        Batch batch = batchRepository.findById(batchId);
        if (batch == null) {
            throw new EntityNotFoundException(ErrorCode.BATCH_NOT_FOUND);
        }

        if (!BatchStatus.ACTIVE.name().equalsIgnoreCase(batch.getStatus())) {
            throw new ConflictException(ErrorCode.BATCH_NOT_ACTIVE, List.of("Batch status is '" + batch.getStatus() + "', required 'ACTIVE'"));
        }

        PackageEntity pkg = packageRepository.findLatestByBatchId(batchId);
        if (pkg == null) {
            throw new EntityNotFoundException(ErrorCode.PACKAGE_NOT_FOUND);
        }

        long now = System.currentTimeMillis();
        int previousUnitCount = pkg.getUnitCount() != null ? pkg.getUnitCount() : 0;
        int existingCount = qrCodeRepository.countByPackageId(pkg.getId());
        MerkleSnapshot snapshot = requireSignableSnapshot(batchId);
        if (existingCount == 0 && previousUnitCount > 0) {
            generateSerialBatch(batch, pkg, snapshot, 1, previousUnitCount, "GENERATED", now);
        }

        int maxSerial = qrCodeRepository.findMaxSerialByPackageId(pkg.getId());
        int fromSerial = maxSerial + 1;
        int toSerial = maxSerial + request.getExtraCount();

        List<QrCode> extraCodes = generateSerialBatch(batch, pkg, snapshot, fromSerial, toSerial, "GENERATED", now);

        int newTotalUnitCount = Math.max(previousUnitCount, maxSerial) + request.getExtraCount();
        pkg.setUnitCount(newTotalUnitCount);
        packageRepository.merge(pkg);

        auditLogRepository.persist(buildAuditLog(AuditLogParam.builder()
                .actorId(actorId)
                .action("QR_EXTRA_GENERATED")
                .entity("packages")
                .entityId(pkg.getId())
                .detail(toJson(Map.of(
                        "batchId", batchId,
                        "previousUnitCount", previousUnitCount,
                        "addedCount", request.getExtraCount(),
                        "totalUnitCount", newTotalUnitCount,
                        "fromSerial", fromSerial,
                        "toSerial", toSerial,
                        "reason", request.getReason().trim()
                )))
                .ipAddr(ipAddr)
                .build()));

        ExtraQrResponse resp = ExtraQrResponse.builder()
                .batchId(batchId)
                .packageId(pkg.getId())
                .previousUnitCount(previousUnitCount)
                .addedCount(request.getExtraCount())
                .totalUnitCount(newTotalUnitCount)
                .fromSerial(fromSerial)
                .toSerial(toSerial)
                .reason(request.getReason().trim())
                .codes(extraCodes.stream().map(QrCode::getCode).toList())
                .build();

        return BaseResponse.build(resp);
    }

    private List<String> validateActivationPreconditions(Batch batch, List<CultivationEvent> events) {
        List<String> missing = new ArrayList<>();

        String batchStatus = batch.getStatus();
        boolean statusOk = BatchStatus.QC_PASSED.name().equalsIgnoreCase(batchStatus)
                || BatchStatus.HARVESTED.name().equalsIgnoreCase(batchStatus);
        if (!statusOk) {
            missing.add("Batch status must be QC_PASSED or HARVESTED (current: " + batchStatus + ")");
        }

        boolean hasHarvestEvent = events.stream().anyMatch(e ->
                e.getEventType() == EventType.HARVEST
                        && e.getReviewStatus() != EventReviewStatus.REJECTED);
        if (batch.getHarvestDate() == null && !hasHarvestEvent) {
            missing.add("Batch has no harvest record (missing harvest_date or harvest event)");
        }

        if (events.isEmpty()) {
            missing.add("Batch has no cultivation events");
        } else {
            for (CultivationEvent event : events) {
                boolean reviewOk = event.getReviewStatus() == EventReviewStatus.APPROVED;
                boolean chainOk = event.getStatus() == EventChainStatus.CONFIRMED
                        || event.getStatus() == EventChainStatus.SUPERSEDED;
                if (!reviewOk || !chainOk) {
                    missing.add("Event seq=" + event.getSeq() + " (" + event.getEventType()
                            + ") has review_status '" + event.getReviewStatus()
                            + "' and status '" + event.getStatus()
                            + "', must be APPROVED & CONFIRMED or SUPERSEDED");
                }
            }
        }

        return missing;
    }

    private boolean ensureScannableCode(QrCode qr) {
        if (qr.getCode() != null && APP_QR_CODE.matcher(qr.getCode()).matches()) {
            return false;
        }
        String code;
        do {
            code = qrLabelExportService.generateRandomCode();
        } while (qrCodeRepository.existsByCode(code));
        qr.setCode(code);
        return true;
    }

    private List<QrCode> generateSerialBatch(Batch batch, PackageEntity pkg, MerkleSnapshot snapshot, int fromSerial, int toSerial, String status, long now) {
        List<QrCode> created = new ArrayList<>();
        for (int serial = fromSerial; serial <= toSerial; serial++) {
            String code;
            do {
                code = qrLabelExportService.generateRandomCode();
            } while (qrCodeRepository.existsByCode(code));

            QrCode qr = QrCode.builder().pkg(pkg).code(code).serial(serial).status(status).printedAt("PRINTED".equals(status) ? now : null).scanCount(0).reprintCount(0).build();
            applySignature(qr, batch, snapshot, now);
            qrCodeRepository.persist(qr);
            created.add(qr);
        }
        return created;
    }

    private void applySignature(QrCode qr, Batch batch, MerkleSnapshot snapshot, long now) {
        if (snapshot == null || snapshot.getMerkleRoot() == null || snapshot.getMerkleRoot().isBlank()) {
            throw new ConflictException(ErrorCode.QR_SIGNING_NOT_READY, List.of("Batch " + batch.getId() + " has no Merkle snapshot/root to sign QR labels"));
        }
        try {
            QrSigningService.SignedQr signed = qrSigningService.sign(qr.getCode(), batch.getBatchCode(), qr.getSerial(), snapshot.getMerkleRoot(), now / 1000L);
            qr.setSigningKid(signed.kid());
            qr.setSignedPayload(signed.payload());
            qr.setSignature(signed.signature());
            qr.setSignedAt(now);
            qr.setSignatureAlg(signed.alg());
        } catch (IllegalStateException e) {
            throw new ConflictException(ErrorCode.QR_SIGNING_NOT_READY, List.of(e.getMessage()));
        }
    }

    private MerkleSnapshot requireSignableSnapshot(Long batchId) {
        MerkleSnapshot snapshot = snapshotRepository.findByBatchId(batchId);
        if (snapshot == null || snapshot.getMerkleRoot() == null || snapshot.getMerkleRoot().isBlank()) {
            throw new ConflictException(ErrorCode.QR_SIGNING_NOT_READY, List.of("Batch " + batchId + " has no Merkle snapshot/root. Activate the batch before printing QR labels."));
        }
        return snapshot;
    }

    private AuditLog buildAuditLog(Long actorId, String action, String entity, Long entityId, String detail, String ipAddr) {
        return AuditLog.builder().actor(userRepository.findById(actorId).orElse(null)).action(action).entity(entity).entityId(entityId).detail(detail).ipAddr(ipAddr).build();
    }

    static void requireNoExtraQrCodes(int existingCount, int unitCount) {
        if (existingCount > unitCount) {
            throw new ConflictException(ErrorCode.QR_COUNT_MISMATCH, List.of(
                    "Package có " + existingCount + " tem nhưng unitCount là " + unitCount));
        }
    }
    private AuditLog buildAuditLog(AuditLogParam param) {
        if (param == null) return null;
        return AuditLog.builder()
                .actor(param.getActorId() != null ? userRepository.findById(param.getActorId()).orElse(null) : null)
                .action(param.getAction())
                .entity(param.getEntity())
                .entityId(param.getEntityId())
                .detail(param.getDetail())
                .ipAddr(param.getIpAddr())
                .build();
    }

    private List<QrCode> filterByRange(List<QrCode> list, Integer fromSerial, Integer toSerial) {
        if (fromSerial == null && toSerial == null) return list;
        return list.stream()
                .filter(q -> inRange(q, fromSerial, toSerial))
                .toList();
    }

    private boolean inRange(QrCode qr, Integer fromSerial, Integer toSerial) {
        if (qr.getSerial() == null) return false;
        return (fromSerial == null || qr.getSerial() >= fromSerial)
                && (toSerial == null || qr.getSerial() <= toSerial);
    }

    private String normalizeFormat(String format) {
        if (format == null || format.isBlank()) return "pdf";
        String f = format.trim().toLowerCase();
        return switch (f) {
            case "zpl", "csv" -> f;
            default -> "pdf";
        };
    }

    private String buildFinalizePayload(Batch batch, MerkleSnapshot snapshot, PackageEntity pkg, String merkleRoot) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("action", "FINALIZE_BATCH");
        payload.put("batchId", batch.getId());
        payload.put("batchCode", batch.getBatchCode());
        payload.put("snapshotId", snapshot.getId());
        payload.put("merkleRoot", merkleRoot);
        payload.put("leafCount", snapshot.getLeafCount());
        payload.put("packageId", pkg.getId());
        payload.put("unitCount", pkg.getUnitCount());
        return toJson(payload);
    }

    private String toJson(Object obj) {
        try {
            return MAPPER.writeValueAsString(obj);
        } catch (Exception e) {
            return String.valueOf(obj);
        }
    }
}
