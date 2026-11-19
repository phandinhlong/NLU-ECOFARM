package jakarta.ecofarm_backend.modules.packaging.facade.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.ecofarm_backend.common.dto.ActorContext;
import jakarta.ecofarm_backend.common.dto.request.ActivateBatchRequest;
import jakarta.ecofarm_backend.common.dto.request.AuditLogParam;
import jakarta.ecofarm_backend.common.dto.request.ExportQrLabelsRequest;
import jakarta.ecofarm_backend.common.dto.request.ExtraQrRequest;
import jakarta.ecofarm_backend.common.dto.response.ActivateResponse;
import jakarta.ecofarm_backend.common.dto.response.BaseResponse;
import jakarta.ecofarm_backend.common.dto.response.ExtraQrResponse;
import jakarta.ecofarm_backend.common.dto.response.PackageResponse;
import jakarta.ecofarm_backend.common.enums.AnchorStatus;
import jakarta.ecofarm_backend.common.enums.BatchEvent;
import jakarta.ecofarm_backend.common.dto.response.QrLabelResponse;
import jakarta.ecofarm_backend.common.enums.BatchStatus;
import jakarta.ecofarm_backend.common.enums.ErrorCode;
import jakarta.ecofarm_backend.common.enums.EventChainStatus;
import jakarta.ecofarm_backend.common.enums.EventReviewStatus;
import jakarta.ecofarm_backend.common.enums.EventType;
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
import jakarta.ecofarm_backend.modules.packaging.service.MerkleTreeService;
import jakarta.ecofarm_backend.modules.packaging.service.QrLabelExportService;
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

        long now = System.currentTimeMillis();

        // 1. Tạo Package
        PackageEntity pkg = new PackageEntity();
        pkg.setBatch(batch);
        pkg.setPackageCode("PKG-" + (batch.getBatchCode() != null ? batch.getBatchCode() : batchId) + "-" + now);
        pkg.setUnitCount(request.getUnitCount());
        pkg.setPackedBy(userRepository.findById(actorId).orElse(null));
        pkg.setPackedAt(now);
        packageRepository.persist(pkg);

        // 2. Dựng Merkle tree & lưu MerkleSnapshot
        MerkleTreeService.MerkleResult merkle = merkleTreeService.buildTree(batch.getSaltEnc(), events);
        MerkleSnapshot snapshot = MerkleSnapshot.builder()
                .batch(batch)
                .merkleRoot(merkle.merkleRoot())
                .leafCount(merkle.leafHashes().size())
                .build();
        snapshotRepository.persist(snapshot);
        snapshotRepository.updateLeavesJson(snapshot.getId(), merkle.leavesJson());

        // 3. Chuyển lô sang ANCHORING qua State Machine
        BatchStatus currentStatus = batch.getStatus() != null ? BatchStatus.valueOf(batch.getStatus()) : BatchStatus.QC_PASSED;
        batch.setStatus(currentStatus.canFire(BatchEvent.START_ANCHORING)
                ? currentStatus.fire(BatchEvent.START_ANCHORING).name()
                : BatchStatus.ANCHORING.name());
        batch.setActivatedAt(now);
        batchRepository.save(batch);

        // 4. Tạo Anchor PENDING
        Anchor anchor = Anchor.builder()
                .snapshot(snapshot)
                .chainId(blockchainConfig.getPublicChainId())
                .status(AnchorStatus.PENDING.name())
                .build();
        anchorRepository.persist(anchor);

        // 5. Tạo OutboxEvent finalizeBatch trong cùng transaction
        String batchKey = batch.getBatchCode() != null ? batch.getBatchCode() : String.valueOf(batchId);
        String batchIdHash = Hash.sha3String(batchKey);
        int nextSeq = outboxEventService.findNextSeqByBatchIdHash(batchIdHash);
        String eventPayload = buildFinalizePayload(batch, snapshot, pkg, merkle.merkleRoot());
        OutboxEvent outbox = OutboxEvent.builder().batchIdHash(batchIdHash).seq(nextSeq).eventData(eventPayload).status(OutboxEvent.OutboxStatus.PENDING).attempts(0).build();
        outboxEventService.persist(outbox);

        // 6. Ghi AuditLog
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
        // Số tem trong package phải khớp số trái; nếu lệch thì chặn xuất để
        // không phát hành sai số lượng tem (ví dụ extra QR / tem bị xoá).
        requireQrCountMatches(existingCount, unitCount);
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
            if (!reprint) {
                throw new ConflictException(ErrorCode.QR_ALREADY_GENERATED,
                        List.of("QR codes already generated (" + existingCount + " labels). Pass reprint=true to reprint."));
            }

            codesToPrint = qrCodeRepository.findByPackageIdOrderBySerialAsc(pkg.getId(), fromSerial, toSerial);
            if (codesToPrint.isEmpty()) {
                throw new ConflictException(ErrorCode.INVALID_SERIAL_RANGE, List.of("No QR codes found in serial range"));
            }

            // Tem do màn hình xem trước sinh ra có status GENERATED: lần in đầu
            // tiên không tính là reprint và không bị chặn bởi QR_ALREADY_GENERATED.
            boolean firstPrint = !reprint && codesToPrint.stream().allMatch(qr -> "GENERATED".equalsIgnoreCase(qr.getStatus()));

            if (!reprint && !firstPrint) {
                throw new ConflictException(ErrorCode.QR_ALREADY_GENERATED, List.of("QR codes already generated (" + existingCount + " labels). Pass reprint=true to reprint."));
            }

            for (QrCode qr : codesToPrint) {
                boolean codeRewritten = ensureScannableCode(qr);
                if (!firstPrint) {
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
                    .action("QR_REPRINT")
                    .entity("packages")
                    .entityId(pkg.getId())
                    .detail(toJson(Map.of(
                            "batchId", batchId,
                            "reprintedCount", codesToPrint.size(),
                            "fromSerial", fromSerial != null ? fromSerial : 1,
                            "toSerial", toSerial != null ? toSerial : existingCount,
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

        // Xem trước tem chỉ cần dữ liệu lô đã chốt (có Merkle snapshot), không bắt buộc
        // anchor đã CONFIRMED. In/xuất tem thật (exportQrLabels) vẫn yêu cầu ACTIVE.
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
            Set<Integer> existingSerials = new HashSet<>();
            for (QrCode item : existing) {
                if (item.getSerial() != null) {
                    existingSerials.add(item.getSerial());
                }
            }
            for (int candidate = 1; candidate <= unitCount; candidate++) {
                if (existingSerials.contains(candidate)) {
                    continue;
                }
                List<QrCode> created = generateSerialBatch(batch, pkg, snapshot, candidate, candidate, "GENERATED", now);
                if (candidate == requestedSerial) {
                    qr = created.get(0);
                }
            }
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
    public BaseResponse<ExtraQrResponse> generateExtraQrCodes(Long batchId, ExtraQrRequest request, ActorContext actor) {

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

        ExtraQrResponse resp = ExtraQrResponse.builder().batchId(batchId).packageId(pkg.getId()).previousUnitCount(previousUnitCount).addedCount(request.getExtraCount()).totalUnitCount(newTotalUnitCount).fromSerial(fromSerial).toSerial(toSerial).reason(request.getReason().trim()).codes(extraCodes.stream().map(QrCode::getCode).toList()).build();

        return BaseResponse.build(resp);
    }

    private List<String> validateActivationPreconditions(Batch batch, List<CultivationEvent> events) {
        List<String> missing = new ArrayList<>();

        if (!BatchStatus.QC_PASSED.name().equalsIgnoreCase(batch.getStatus())) {
            missing.add("Batch status must be QC_PASSED (current: " + batch.getStatus() + ")");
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

    /**
     * Mã tem phải đúng {@code ^[0-9A-Za-z]{24}$} để app Flutter chấp nhận.
     * Tem legacy (ví dụ {@code EF-0001}) được cấp lại mã mới trước khi ký.
     *
     * @return true nếu mã đã được thay đổi
     */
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

    /**
     * Ký tem QR theo Merkle snapshot của lô. Tem cũ (in trước khi bật ký số)
     * không có payload/chữ ký sẽ được coi là LEGACY_UNSIGNED khi tra cứu.
     */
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

    /**
     * Số tem hiện có trong package phải khớp số trái (unitCount). Cho phép
     * existingCount == 0 để lần xuất đầu tự generate; chỉ chặn khi đã có tem
     * nhưng số lượng lệch. Tách static để unit-test không cần CDI/DB.
     */
    static void requireQrCountMatches(int existingCount, int unitCount) {
        if (existingCount > 0 && existingCount != unitCount) {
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
                .filter(q -> (fromSerial == null || q.getSerial() >= fromSerial)
                        && (toSerial == null || q.getSerial() <= toSerial))
                .toList();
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
