package jakarta.ecofarm_backend.infrastructure.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.ecofarm_backend.common.enums.AnchorStatus;
import jakarta.ecofarm_backend.common.enums.BatchEvent;
import jakarta.ecofarm_backend.common.enums.BatchStatus;
import jakarta.ecofarm_backend.common.enums.ErrorCode;
import jakarta.ecofarm_backend.common.enums.EventChainStatus;
import jakarta.ecofarm_backend.common.enums.EventReviewStatus;
import jakarta.ecofarm_backend.common.enums.EventType;
import jakarta.ecofarm_backend.common.enums.QrCodeStatus;
import jakarta.ecofarm_backend.common.exception.ConflictException;
import jakarta.ecofarm_backend.common.exception.EntityNotFoundException;
import jakarta.ecofarm_backend.common.util.BlockchainChainUtil;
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
import jakarta.ecofarm_backend.infrastructure.persistence.repository.PackageRepository;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.QrCodeRepository;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.UserRepository;
import jakarta.ecofarm_backend.infrastructure.service.ActivationResult;
import jakarta.ecofarm_backend.infrastructure.service.ExportedBatchPageResult;
import jakarta.ecofarm_backend.infrastructure.service.ExportedBatchView;
import jakarta.ecofarm_backend.infrastructure.service.ExtraQrResult;
import jakarta.ecofarm_backend.infrastructure.service.MerkleTreeService;
import jakarta.ecofarm_backend.infrastructure.service.OutboxEventService;
import jakarta.ecofarm_backend.infrastructure.service.PackagingService;
import jakarta.ecofarm_backend.infrastructure.service.QrCodePageResult;
import jakarta.ecofarm_backend.infrastructure.service.QrExportResult;
import jakarta.ecofarm_backend.infrastructure.service.QrLabelExportService;
import jakarta.ecofarm_backend.infrastructure.service.QrLabelView;
import jakarta.ecofarm_backend.infrastructure.service.QrSigningService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.web3j.crypto.Hash;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

@ApplicationScoped
public class PackagingServiceImpl implements PackagingService {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Pattern APP_QR_CODE = Pattern.compile("^[0-9A-Za-z]{24}$");

    @Inject
    BatchRepository batchRepository;

    @Inject
    CultivationEventRepository cultivationEventRepository;

    @Inject
    PackageRepository packageRepository;

    @Inject
    QrCodeRepository qrCodeRepository;

    @Inject
    MerkleSnapshotRepository snapshotRepository;

    @Inject
    AnchorRepository anchorRepository;

    @Inject
    UserRepository userRepository;

    @Inject
    AuditLogRepository auditLogRepository;

    @Inject
    OutboxEventService outboxEventService;

    @Inject
    MerkleTreeService merkleTreeService;

    @Inject
    QrLabelExportService qrLabelExportService;

    @Inject
    QrSigningService qrSigningService;

    @Inject
    BlockchainConfig blockchainConfig;

    @Inject
    @ConfigProperty(name = "nlu.eco.farm.frontend.base.url", defaultValue = "http://localhost:3000")
    String frontendBaseUrl;

    @Override
    @Transactional
    public ActivationResult activateBatch(Long batchId, Integer unitCount, Boolean publishPublic, Integer version, Long actorId) {
        Batch batch = batchRepository.findById(batchId);
        if (batch == null) {
            throw new EntityNotFoundException(ErrorCode.BATCH_NOT_FOUND);
        }

        if (version != null && batch.getVersion() != null && !version.equals(batch.getVersion())) {
            throw new ConflictException(ErrorCode.OPTIMISTIC_LOCK_CONFLICT,
                    List.of("Expected version " + batch.getVersion() + " but got " + version));
        }

        List<CultivationEvent> events = cultivationEventRepository.findByBatchIdOrderBySeqAsc(batchId);
        List<String> missing = validateActivationPreconditions(batch, events);
        if (!missing.isEmpty()) {
            throw new ConflictException(ErrorCode.ACTIVATION_PRECONDITION_FAILED, missing);
        }

        if (Boolean.TRUE.equals(publishPublic)) {
            batch.setPublishPublic(true);
        }

        long now = System.currentTimeMillis();

        PackageEntity pkg = new PackageEntity();
        pkg.setBatch(batch);
        pkg.setPackageCode("PKG-" + (batch.getBatchCode() != null ? batch.getBatchCode() : batchId) + "-" + now);
        pkg.setUnitCount(unitCount);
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

        BatchStatus currentStatus = batch.getStatus() != null ? batch.getStatus() : BatchStatus.QC_PASSED;
        if (currentStatus.canFire(BatchEvent.START_ANCHORING)) {
            batch.fire(BatchEvent.START_ANCHORING);
        } else {
            batch.applyStatus(BatchStatus.ANCHORING);
        }
        batch.setActivatedAt(now);
        batchRepository.save(batch);

        Integer privateChainId = BlockchainChainUtil.privateChainId(blockchainConfig);
        Anchor privateAnchor = Anchor.builder()
                .snapshot(snapshot)
                .chainId(privateChainId)
                .status(AnchorStatus.PENDING)
                .build();
        anchorRepository.persist(privateAnchor);

        if (blockchainConfig.getPublicRpcEndpoint() != null
                && !blockchainConfig.getPublicRpcEndpoint().isBlank()) {
            Anchor publicAnchor = Anchor.builder()
                    .snapshot(snapshot)
                    .chainId(blockchainConfig.getPublicChainId())
                    .status(AnchorStatus.PENDING)
                    .build();
            anchorRepository.persist(publicAnchor);
        }

        String batchKey = batch.getBatchCode() != null ? batch.getBatchCode() : String.valueOf(batchId);
        String batchIdHash = Hash.sha3String(batchKey);
        int nextSeq = outboxEventService.findNextSeqByBatchIdHash(batchIdHash);
        String eventPayload = buildFinalizePayload(batch, snapshot, pkg, merkle.merkleRoot());
        OutboxEvent outbox = OutboxEvent.builder().batchIdHash(batchIdHash).seq(nextSeq).eventData(eventPayload).status(OutboxEvent.OutboxStatus.PENDING).attempts(0).build();
        outboxEventService.persist(outbox);

        Map<String, Object> auditDetail = new LinkedHashMap<>();
        auditDetail.put("packageId", pkg.getId());
        auditDetail.put("packageCode", pkg.getPackageCode());
        auditDetail.put("unitCount", pkg.getUnitCount());
        auditDetail.put("snapshotId", snapshot.getId());
        auditDetail.put("merkleRoot", merkle.merkleRoot());
        auditDetail.put("leafCount", merkle.leafHashes().size());
        auditDetail.put("outboxId", outbox.getId());

        return new ActivationResult(batch, pkg, snapshot, merkle.merkleRoot(), merkle.leafHashes().size(), outbox.getId(), auditDetail);
    }

    @Override
    @Transactional
    public QrExportResult prepareQrExport(Long batchId, boolean reprint, Integer fromSerial, Integer toSerial, String format) {
        Batch batch = batchRepository.findById(batchId);
        if (batch == null) {
            throw new EntityNotFoundException(ErrorCode.BATCH_NOT_FOUND);
        }

        if (batch.getStatus() != BatchStatus.ACTIVE) {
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

        String auditAction;
        Map<String, Object> auditDetail;

        if (existingCount == 0) {
            List<QrCode> generated = generateSerialBatch(batch, pkg, snapshot, 1, unitCount, QrCodeStatus.PRINTED, now);
            codesToPrint = filterByRange(generated, fromSerial, toSerial);

            auditAction = "QR_GENERATED";
            auditDetail = new LinkedHashMap<>();
            auditDetail.put("batchId", batchId);
            auditDetail.put("unitCount", unitCount);
            auditDetail.put("printedCount", codesToPrint.size());
            auditDetail.put("format", normalizeFormat(format));
        } else {

            if (existingCount < unitCount) {
                ensureAllQrCodes(batch, pkg, snapshot, unitCount, now);
            }

            List<QrCode> allExisting = qrCodeRepository.findByPackageIdOrderBySerialAsc(pkg.getId(), null, null);

            boolean hasNewCodes = allExisting.stream()
                    .filter(qr -> inRange(qr, fromSerial, toSerial))
                    .anyMatch(qr -> qr.getStatus() == QrCodeStatus.GENERATED);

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
                qr.applyStatus(QrCodeStatus.PRINTED);
                qr.setPrintedAt(now);
                qrCodeRepository.merge(qr);
            }

            auditAction = reprint ? "QR_REPRINT" : "QR_GENERATED";
            auditDetail = new LinkedHashMap<>();
            auditDetail.put("batchId", batchId);
            auditDetail.put("printedCount", codesToPrint.size());
            auditDetail.put("fromSerial", fromSerial != null ? fromSerial : 1);
            auditDetail.put("toSerial", toSerial != null ? toSerial : unitCount);
            auditDetail.put("format", normalizeFormat(format));
        }

        String normalizedFormat = normalizeFormat(format);
        return new QrExportResult(batch, pkg, codesToPrint, normalizedFormat, reprint, auditAction, auditDetail);
    }

    @Override
    public QrLabelView previewQrLabel(Long batchId, Integer serial) {
        Batch batch = batchRepository.findById(batchId);
        if (batch == null) {
            throw new EntityNotFoundException(ErrorCode.BATCH_NOT_FOUND);
        }

        if (batch.getStatus() != BatchStatus.ACTIVE && batch.getStatus() != BatchStatus.ANCHORING) {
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

        return qrLabelExportService.buildLabelPreview(batch, pkg.getId(), qr, frontendBaseUrl);
    }

    @Override
    public List<QrLabelView> listQrLabels(Long batchId) {
        Batch batch = batchRepository.findById(batchId);
        if (batch == null) {
            throw new EntityNotFoundException(ErrorCode.BATCH_NOT_FOUND);
        }

        if (batch.getStatus() != BatchStatus.ACTIVE && batch.getStatus() != BatchStatus.ANCHORING) {
            throw new ConflictException(ErrorCode.BATCH_NOT_ACTIVE,
                    List.of("Batch status is '" + batch.getStatus() + "', required 'ACTIVE' or 'ANCHORING'"));
        }

        PackageEntity pkg = packageRepository.findLatestByBatchId(batchId);
        if (pkg == null) {
            throw new EntityNotFoundException(ErrorCode.PACKAGE_NOT_FOUND);
        }

        int unitCount = pkg.getUnitCount() != null ? pkg.getUnitCount() : 0;
        if (unitCount <= 0) {
            return List.of();
        }

        MerkleSnapshot snapshot = requireSignableSnapshot(batchId);
        long now = System.currentTimeMillis();
        List<QrCode> all = ensureAllQrCodes(batch, pkg, snapshot, unitCount, now);

        return all.stream()
                .filter(qr -> qr.getSerial() != null && qr.getSerial() >= 1 && qr.getSerial() <= unitCount)
                .sorted(java.util.Comparator.comparing(QrCode::getSerial))
                .map(qr -> qrLabelExportService.buildLabelPreview(batch, pkg.getId(), qr, frontendBaseUrl))
                .toList();
    }

    @Override
    public QrCodePageResult findQrCodesPage(Long batchId, int page, int size, String keyword) {
        Batch batch = batchRepository.findById(batchId);
        if (batch == null) {
            throw new EntityNotFoundException(ErrorCode.BATCH_NOT_FOUND);
        }
        if (batch.getStatus() != BatchStatus.ACTIVE && batch.getStatus() != BatchStatus.ANCHORING) {
            throw new ConflictException(ErrorCode.BATCH_NOT_ACTIVE,
                    List.of("Batch status is '" + batch.getStatus() + "', required 'ACTIVE' or 'ANCHORING'"));
        }

        PackageEntity pkg = packageRepository.findLatestByBatchId(batchId);
        if (pkg == null) {
            return new QrCodePageResult(batch, null, List.of(), 0, 0, 0, 0, 0, 0);
        }

        int safeSize = Math.min(Math.max(size, 1), 100);
        int safePage = Math.max(page, 0);
        String normalizedKeyword = (keyword == null || keyword.isBlank()) ? null : keyword.trim();

        List<QrCode> codes = qrCodeRepository.findPageByPackageId(
                pkg.getId(), normalizedKeyword, safePage * safeSize, safeSize);
        long total = qrCodeRepository.countPageByPackageId(pkg.getId(), normalizedKeyword);

        int totalCodes = qrCodeRepository.countByPackageId(pkg.getId());
        int signedCodes = qrCodeRepository.countSignedByPackageId(pkg.getId());
        int fromSerial = qrCodeRepository.findMinSerialByPackageId(pkg.getId());
        int toSerial = qrCodeRepository.findMaxSerialByPackageId(pkg.getId());
        long totalScans = qrCodeRepository.sumScanCountByPackageId(pkg.getId());

        return new QrCodePageResult(batch, pkg, codes, total, totalCodes, signedCodes, fromSerial, toSerial, totalScans);
    }

    @Override
    public ExportedBatchPageResult findExportedBatches(String batchCodeFilter, Long lastIndex, int limit) {
        List<Batch> rows = batchRepository.findExportedPage(batchCodeFilter, lastIndex, limit);
        boolean hasMore = rows.size() > limit;
        List<Batch> page = hasMore ? rows.subList(0, limit) : rows;

        List<ExportedBatchView> content = new ArrayList<>();
        for (Batch b : page) {
            PackageEntity pkg = packageRepository.findLatestByBatchId(b.getId());

            int qrTotal = 0;
            int qrPrinted = 0;
            int qrGenerated = 0;
            long reprintTotal = 0;
            if (pkg != null) {
                qrTotal = qrCodeRepository.countByPackageId(pkg.getId());
                qrPrinted = qrCodeRepository.countByPackageIdAndStatus(pkg.getId(), QrCodeStatus.PRINTED);
                qrGenerated = qrCodeRepository.countByPackageIdAndStatus(pkg.getId(), QrCodeStatus.GENERATED);
                reprintTotal = qrCodeRepository.sumReprintCountByPackageId(pkg.getId());
            }

            Anchor privateAnchor = null;
            Anchor publicAnchor = null;
            MerkleSnapshot snapshot = snapshotRepository.findByBatchId(b.getId());
            if (snapshot != null) {
                for (Anchor anchor : anchorRepository.findBySnapshotId(snapshot.getId())) {
                    if (BlockchainChainUtil.isPublicChain(anchor.getChainId(), blockchainConfig)) {
                        if (publicAnchor == null || (anchor.getId() != null && publicAnchor.getId() != null && anchor.getId() > publicAnchor.getId())) {
                            publicAnchor = anchor;
                        }
                    } else if (privateAnchor == null || (anchor.getId() != null && privateAnchor.getId() != null && anchor.getId() > privateAnchor.getId())) {
                        privateAnchor = anchor;
                    }
                }
            }

            Anchor displayAnchor = (publicAnchor != null && publicAnchor.getTxHash() != null) ? publicAnchor : privateAnchor;

            content.add(new ExportedBatchView(
                    b.getId(),
                    b.getBatchCode(),
                    b.getStatus() != null ? b.getStatus().name() : null,
                    b.getGreenhouse() != null ? b.getGreenhouse().getName() : null,
                    b.getVariety() != null ? b.getVariety().getName() : null,
                    b.getHarvestDate() != null ? b.getHarvestDate().toString() : null,
                    b.getActivatedAt(),
                    pkg != null ? pkg.getId() : null,
                    pkg != null ? pkg.getPackageCode() : null,
                    pkg != null ? pkg.getUnitCount() : null,
                    qrTotal,
                    qrPrinted,
                    qrGenerated,
                    reprintTotal,
                    displayAnchor != null && displayAnchor.getStatus() != null ? displayAnchor.getStatus().name() : null,
                    privateAnchor != null ? privateAnchor.getTxHash() : null,
                    publicAnchor != null ? publicAnchor.getTxHash() : null
            ));
        }

        Long lastIdx = content.isEmpty() ? null : content.get(content.size() - 1).batchId();
        return new ExportedBatchPageResult(content, lastIdx, hasMore);
    }

    @Override
    public List<AuditLog> findQrExportHistory(Long batchId) {
        Batch batch = batchRepository.findById(batchId);
        if (batch == null) {
            throw new EntityNotFoundException(ErrorCode.BATCH_NOT_FOUND);
        }

        List<Long> packageIds = packageRepository.findByBatchIdOrderByIdAsc(batchId).stream()
                .map(PackageEntity::getId)
                .toList();
        if (packageIds.isEmpty()) {
            return List.of();
        }

        return auditLogRepository.findByEntityAndEntityIdInOrderByIdDesc("packages", packageIds, 100)
                .stream()
                .filter(log -> log.getAction() != null && log.getAction().startsWith("QR_"))
                .toList();
    }

    @Override
    @Transactional
    public ExtraQrResult generateExtraQrCodes(Long batchId, int extraCount, String reason, Long actorId) {
        if (reason == null || reason.isBlank()) {
            throw new ConflictException(ErrorCode.EXTRA_QR_REASON_REQUIRED,
                    List.of("reason is required when generating extra QR codes"));
        }

        Batch batch = batchRepository.findById(batchId);
        if (batch == null) {
            throw new EntityNotFoundException(ErrorCode.BATCH_NOT_FOUND);
        }

        if (batch.getStatus() != BatchStatus.ACTIVE) {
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
            generateSerialBatch(batch, pkg, snapshot, 1, previousUnitCount, QrCodeStatus.GENERATED, now);
        }

        int maxSerial = qrCodeRepository.findMaxSerialByPackageId(pkg.getId());
        int fromSerial = maxSerial + 1;
        int toSerial = maxSerial + extraCount;

        List<QrCode> extraCodes = generateSerialBatch(batch, pkg, snapshot, fromSerial, toSerial, QrCodeStatus.GENERATED, now);

        int newTotalUnitCount = Math.max(previousUnitCount, maxSerial) + extraCount;
        pkg.setUnitCount(newTotalUnitCount);
        packageRepository.merge(pkg);

        Map<String, Object> auditDetail = new LinkedHashMap<>();
        auditDetail.put("batchId", batchId);
        auditDetail.put("previousUnitCount", previousUnitCount);
        auditDetail.put("addedCount", extraCount);
        auditDetail.put("totalUnitCount", newTotalUnitCount);
        auditDetail.put("fromSerial", fromSerial);
        auditDetail.put("toSerial", toSerial);
        auditDetail.put("reason", reason.trim());

        return new ExtraQrResult(batch, pkg, previousUnitCount, extraCount, newTotalUnitCount, fromSerial, toSerial, reason.trim(), extraCodes, auditDetail);
    }

    // Private helper methods

    private List<String> validateActivationPreconditions(Batch batch, List<CultivationEvent> events) {
        List<String> missing = new ArrayList<>();

        BatchStatus batchStatus = batch.getStatus();
        boolean statusOk = batchStatus == BatchStatus.QC_PASSED || batchStatus == BatchStatus.HARVESTED;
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

    private List<QrCode> generateSerialBatch(Batch batch, PackageEntity pkg, MerkleSnapshot snapshot, int fromSerial, int toSerial, QrCodeStatus status, long now) {
        List<QrCode> created = new ArrayList<>();
        for (int serial = fromSerial; serial <= toSerial; serial++) {
            String code;
            do {
                code = qrLabelExportService.generateRandomCode();
            } while (qrCodeRepository.existsByCode(code));

            QrCode qr = QrCode.builder().pkg(pkg).code(code).serial(serial).status(status).printedAt(status == QrCodeStatus.PRINTED ? now : null).scanCount(0).reprintCount(0).build();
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

    public static void requireNoExtraQrCodes(int existingCount, int unitCount) {
        if (existingCount > unitCount) {
            throw new ConflictException(ErrorCode.QR_COUNT_MISMATCH, List.of(
                    "Package có " + existingCount + " tem nhưng unitCount là " + unitCount));
        }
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
            generateSerialBatch(batch, pkg, snapshot, serial, serial, QrCodeStatus.GENERATED, now);
            createdAny = true;
        }

        return createdAny
                ? qrCodeRepository.findByPackageIdOrderBySerialAsc(pkg.getId(), null, null)
                : existing;
    }
}