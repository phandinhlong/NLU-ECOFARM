package jakarta.ecofarm_backend.infrastructure.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.ecofarm_backend.common.enums.*;
import jakarta.ecofarm_backend.common.exception.ConflictException;
import jakarta.ecofarm_backend.common.exception.EntityNotFoundException;
import jakarta.ecofarm_backend.common.exception.PermissionDeniedException;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.*;
import jakarta.ecofarm_backend.infrastructure.service.*;
import jakarta.ecofarm_backend.infrastructure.blockchain.BesuClient;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.web3j.crypto.Hash;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;

@ApplicationScoped
public class QcServiceImpl implements QcService {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Inject
    private BatchService batchService;

    @Inject
    private QcRecordService qcRecordService;

    @Inject
    private CultivationEventService cultivationEventService;

    @Inject
    private OutboxEventService outboxEventService;

    @Inject
    private AuditLogService auditLogService;

    @Inject
    private UserService userService;

    @Inject
    private BesuClient besuClient;

    @Inject
    private AnchorService anchorService;

    public QcServiceImpl() {
    }

    @lombok.Builder
    public static record EvaluateQcParam(
            Batch batch,
            List<CultivationEvent> events,
            QcRecordCommand command,
            int currentAttempt,
            double avgBrix,
            double avgWeight
    ) {}

    public static record QcAssessment(
            boolean passed,
            QcRecordStatus status,
            String failureReason,
            Integer deficitDays,
            Long actualIsolationDays,
            Integer requiredIsolationDays,
            String message,
            Boolean systemSuggestedPassed,
            LocalDate expectedHarvestDate,
            Long daysSinceSowing,
            Map<String, Object> criteriaEvaluation
    ) {}

    @Override
    public QcResult recordQc(QcRecordCommand command) {
        Batch batch = Optional.ofNullable(batchService.findById(command.batchId()))
                .orElseThrow(() -> new EntityNotFoundException(ErrorCode.BATCH_NOT_FOUND));

        User actor = userService.findById(command.actorId())
                .orElseThrow(() -> new EntityNotFoundException(ErrorCode.USER_NOT_FOUND));

        validateEngineerPermission(batch, actor);
        BatchStatus currentStatus = Optional.ofNullable(batch.getStatus())
                .orElse(BatchStatus.DRAFT);

        if (currentStatus == BatchStatus.REJECTED || currentStatus.isLocked()) {
            throw new ConflictException(ErrorCode.QC_BATCH_STATUS_INVALID,
                    List.of("Lô đang ở trạng thái " + currentStatus + ", không thể thực hiện kiểm định chất lượng"));
        }
        Optional<QcRecord> existingRecord = Optional.ofNullable(
                qcRecordService.findByClientEventId(command.clientEventId()));
        if (existingRecord.isPresent()) {
            return new QcResult(existingRecord.get(), "Bản ghi kiểm định QC đã được xử lý trước đó");
        }

        if (command.brixSamples() == null || command.brixSamples().size() != 5 ||
                command.weightSamples() == null || command.weightSamples().size() != 5) {
            throw new ConflictException(ErrorCode.QC_SAMPLE_COUNT_INVALID);
        }

        double sumBrix = command.brixSamples().stream().mapToDouble(Double::doubleValue).sum();
        double avgBrix = Math.round((sumBrix / 5.0) * 10.0) / 10.0;

        double sumWeight = command.weightSamples().stream().mapToDouble(Double::doubleValue).sum();
        double avgWeight = Math.round((sumWeight / 5.0) * 100.0) / 100.0;

        int previousAttempts = qcRecordService.countByBatchId(command.batchId());
        int currentAttempt = previousAttempts + 1;
        if (currentAttempt > 3) {
            throw new ConflictException(ErrorCode.QC_MAX_ATTEMPTS_EXCEEDED);
        }

        List<CultivationEvent> events = cultivationEventService.findByBatchIdOrderBySeqAsc(command.batchId());
        EvaluateQcParam evalParam = EvaluateQcParam.builder()
                .batch(batch)
                .events(events)
                .command(command)
                .currentAttempt(currentAttempt)
                .avgBrix(avgBrix)
                .avgWeight(avgWeight)
                .build();
        QcAssessment assessment = evaluateQc(evalParam);

        if (QcRecordStatus.REJECTED == assessment.status()) {
            batch.applyStatus(BatchStatus.REJECTED);
        } else if (QcRecordStatus.QC_PASSED == assessment.status()) {
            batch.applyStatus(BatchStatus.QC_PASSED);
        }

        supersedePreviousQcRecordsAndEvents(events, command.batchId());

        long now = System.currentTimeMillis();
        QcRecord newQcRecord = QcRecord.builder()
                .batch(batch)
                .brix(avgBrix)
                .avgWeightKg(avgWeight)
                .passed(assessment.passed())
                .inspectedByUser(actor)
                .inspectedAt(now)
                .attemptNumber(currentAttempt)
                .failureReason(assessment.failureReason())
                .deficitDays(assessment.deficitDays())
                .sampleBrix(toJson(command.brixSamples()))
                .sampleWeights(toJson(command.weightSamples()))
                .status(assessment.status())
                .clientEventId(command.clientEventId())
                .photoHashes(Optional.ofNullable(command.photoHashes()).map(QcServiceImpl::toJson).orElse(null))
                .systemSuggestedPassed(assessment.systemSuggestedPassed())
                .criteriaEvaluation(toJson(assessment.criteriaEvaluation()))
                .build();
        qcRecordService.persist(newQcRecord);

        String actorRef = "usr_" + command.actorId();
        String batchKey = Optional.ofNullable(batch.getBatchCode()).orElse(String.valueOf(command.batchId()));
        String batchIdHash = Hash.sha3String(batchKey);
        int nextSeq = outboxEventService.findNextSeqByBatchIdHash(batchIdHash);

        Map<String, Object> payloadMap = buildQcPayload(evalParam, assessment, actorRef, now);
        String eventPayloadJson = toJson(payloadMap);
        String eventHash = Hash.sha3String(eventPayloadJson);

        EventChainStatus chainStatus = QcRecordStatus.PENDING_REVIEW == assessment.status() ? EventChainStatus.PENDING : EventChainStatus.CONFIRMED;
        EventReviewStatus reviewStatus = QcRecordStatus.PENDING_REVIEW == assessment.status() ? EventReviewStatus.UNREVIEWED : EventReviewStatus.APPROVED;

        CultivationEvent cultivationEvent = CultivationEvent.builder()
                .batch(batch)
                .seq(nextSeq)
                .eventType(EventType.QC)
                .payload(eventPayloadJson)
                .eventHash(eventHash)
                .status(chainStatus)
                .reviewStatus(reviewStatus)
                .occurredAt(Optional.ofNullable(command.occurredAt()).orElse(now))
                .recordedBy(actor)
                .recordedAt(now)
                .clientEventId(command.clientEventId())
                .build();
        cultivationEventService.save(cultivationEvent);

        int outboxSeq = nextSeq;

        OutboxEvent outbox = OutboxEvent.builder()
                .batchIdHash(batchIdHash)
                .seq(outboxSeq)
                .eventData(eventPayloadJson)
                .status(OutboxEvent.OutboxStatus.PENDING)
                .attempts(0)
                .build();
        outboxEventService.persist(outbox);

        batchService.save(batch);

        AuditLog auditLog = AuditLog.builder()
                .actor(actor)
                .action("QC_RECORD")
                .entity("batches")
                .entityId(batch.getId())
                .detail(toJson(Map.of(
                        "qcRecordId", newQcRecord.getId(),
                        "status", assessment.status(),
                        "passed", assessment.passed(),
                        "failureReason", Optional.ofNullable(assessment.failureReason()).orElse("NONE"),
                        "attemptNumber", currentAttempt,
                        "avgBrix", avgBrix,
                        "avgWeightKg", avgWeight
                )))
                .ipAddr(command.clientIp())
                .build();
        auditLogService.persist(auditLog);

        return new QcResult(newQcRecord, assessment.message());
    }

    @Override
    public QcResult reviewQc(QcReviewCommand command) {
        User reviewer = userService.findById(command.adminId())
                .orElseThrow(() -> new EntityNotFoundException(ErrorCode.USER_NOT_FOUND));

        boolean canReview = reviewer.getRoles().stream()
                .anyMatch(r -> r.getRoleName() == RoleEnum.ADMIN || r.getRoleName() == RoleEnum.ENGINEER || r.getRoleName() == RoleEnum.QUALITY_CONTROL);
        if (!canReview) {
            throw new PermissionDeniedException(ErrorCode.PERMISSION_DENIED);
        }
        String adminNote = Optional.ofNullable(command.note())
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .orElseThrow(() -> new ConflictException(ErrorCode.QC_ADMIN_NOTE_REQUIRED));

        Batch batch = Optional.ofNullable(batchService.findById(command.batchId()))
                .orElseThrow(() -> new EntityNotFoundException(ErrorCode.BATCH_NOT_FOUND));

        QcRecord pendingQc = Optional.ofNullable(qcRecordService.findLatestByBatchId(command.batchId()))
                .filter(q -> q.getStatus() == QcRecordStatus.PENDING_REVIEW)
                .orElseThrow(() -> new ConflictException(ErrorCode.QC_RECORD_NOT_FOUND,
                        List.of("Không có lần kiểm định QC nào của lô đang ở trạng thái chờ kiểm duyệt")));

        long now = System.currentTimeMillis();
        boolean approved = command.action() == ReviewAction.APPROVE;

        if (approved) {
            pendingQc.applyStatus(QcRecordStatus.QC_PASSED);
            pendingQc.setPassed(true);
            pendingQc.setFailureReason(null);
            batch.applyStatus(BatchStatus.QC_PASSED);
        } else {
            pendingQc.applyStatus(QcRecordStatus.REJECTED);
            pendingQc.setPassed(false);
            pendingQc.setFailureReason("REVIEW_REJECTED: " + adminNote);
            batch.applyStatus(BatchStatus.REJECTED);
        }

        pendingQc.setAdminDecision(command.action().code());
        pendingQc.setAdminNote(adminNote);
        pendingQc.setReviewedByUser(reviewer);
        pendingQc.setReviewedAt(now);

        qcRecordService.merge(pendingQc);
        batchService.save(batch);

        Optional.ofNullable(pendingQc.getClientEventId())
                .flatMap(cultivationEventService::findByClientEventId)
                .ifPresent(event -> {
                    event.setReviewStatus(approved ? EventReviewStatus.APPROVED : EventReviewStatus.REJECTED);
                    event.setStatus(approved ? EventChainStatus.CONFIRMED : EventChainStatus.SUPERSEDED);
                    event.setReviewedBy(reviewer);
                    event.setReviewedAt(now);
                    if (!approved) {
                        event.setRejectReason(adminNote);
                    }
                    cultivationEventService.save(event);
                });

        AuditLog auditLog = AuditLog.builder()
                .actor(reviewer)
                .action("QC_REVIEW")
                .entity("batches")
                .entityId(batch.getId())
                .detail(toJson(Map.of(
                        "qcRecordId", pendingQc.getId(),
                        "decision", command.action().code(),
                        "note", adminNote,
                        "finalStatus", pendingQc.getStatus()
                )))
                .ipAddr(command.clientIp())
                .build();
        auditLogService.persist(auditLog);

        String msg = approved ? "Đã duyệt kết quả kiểm định QC; Lô chuyển sang trạng thái QC_PASSED" : "Đã từ chối kiểm định QC; lô đã bị hủy";
        return new QcResult(pendingQc, msg);
    }

    @Override
    public QcRecord getLatestQc(Long batchId) {
        Optional.ofNullable(batchService.findById(batchId))
                .orElseThrow(() -> new EntityNotFoundException(ErrorCode.BATCH_NOT_FOUND));

        return qcRecordService.findLatestByBatchId(batchId);
    }

    @Override
    public HarvestResult harvestBatch(HarvestCommand command) {
        Batch batch = Optional.ofNullable(batchService.findById(command.batchId()))
                .orElseThrow(() -> new EntityNotFoundException(ErrorCode.BATCH_NOT_FOUND));

        User actor = userService.findById(command.actorId())
                .orElseThrow(() -> new EntityNotFoundException(ErrorCode.USER_NOT_FOUND));

        validateHarvestPermission(batch, actor);

        if (batch.getStatus() != BatchStatus.QC_PASSED) {
            throw new ConflictException(ErrorCode.PRE_HARVEST_QC_REQUIRED,
                    List.of("Lô " + batch.getBatchCode() + " chưa đạt kiểm định chất lượng trước thu hoạch (trạng thái: "
                            + batch.getStatus() + "). Chỉ cho phép thu hoạch khi lô ở trạng thái QC_PASSED."));
        }

        Optional<CultivationEvent> existingHarvest =
                cultivationEventService.findByClientEventId(command.clientEventId());
        if (existingHarvest.isPresent()) {
            return new HarvestResult(
                    batch,
                    command.estimatedQuantity(),
                    command.area(),
                    existingHarvest.get().getEventHash(),
                    null,
                    null,
                    null,
                    "Sự kiện thu hoạch đã được ghi nhận trước đó"
            );
        }

        LocalDate harvestDate = LocalDate.now();
        batch.setHarvestDate(harvestDate);
        batch.applyStatus(BatchStatus.HARVESTED);
        batchService.save(batch);

        long now = System.currentTimeMillis();
        long occurredAt = Optional.ofNullable(command.harvestedAt()).orElse(now);
        String actorRef = "usr_" + command.actorId();
        String batchKey = Optional.ofNullable(batch.getBatchCode()).orElse(String.valueOf(command.batchId()));
        String batchIdHash = Hash.sha3String(batchKey);
        int nextSeq = outboxEventService.findNextSeqByBatchIdHash(batchIdHash);

        Map<String, Object> payloadMap = Map.of(
                "schemaVersion", "1.0",
                "eventType", "HARVEST",
                "batchCode", Optional.ofNullable(batch.getBatchCode()).orElse(""),
                "occurredAt", occurredAt,
                "actorRef", actorRef,
                "data", Map.of(
                        "estimatedQuantity", Optional.ofNullable(command.estimatedQuantity()).orElse(0),
                        "area", Optional.ofNullable(command.area()).orElse(""),
                        "harvestDate", harvestDate.toString(),
                        "note", Optional.ofNullable(command.note()).orElse("")
                )
        );

        String payloadJson = toJson(payloadMap);
        String eventHash = Hash.sha3String(payloadJson);

        CultivationEvent harvestEvent = CultivationEvent.builder()
                .batch(batch)
                .seq(nextSeq)
                .eventType(EventType.HARVEST)
                .payload(payloadJson)
                .eventHash(eventHash)
                .status(EventChainStatus.CONFIRMED)
                .reviewStatus(EventReviewStatus.APPROVED)
                .occurredAt(occurredAt)
                .recordedBy(actor)
                .recordedAt(now)
                .clientEventId(command.clientEventId())
                .build();
        cultivationEventService.save(harvestEvent);

        String besuTxHash = null;
        Long besuBlockNumber = null;
        String explorerUrl = null;

        try {
            besuTxHash = besuClient.sendTransaction(payloadJson);
            besuBlockNumber = besuClient.getCurrentBlockNumber();
            explorerUrl = "http://localhost:8545/tx/" + besuTxHash;

            Anchor anchor = Anchor.builder()
                    .txHash(besuTxHash)
                    .status(AnchorStatus.SUBMITTED)
                    .blockNumber(besuBlockNumber)
                    .confirmations(0)
                    .explorerUrl(explorerUrl)
                    .anchoredAt(now)
                    .build();
            anchorService.persist(anchor);
        } catch (Exception besuEx) {
            System.err.println("Besu anchoring error during harvest: " + besuEx.getMessage());
        }

        OutboxEvent outbox = OutboxEvent.builder()
                .batchIdHash(batchIdHash)
                .seq(nextSeq)
                .eventData(payloadJson)
                .status(besuTxHash != null ? OutboxEvent.OutboxStatus.SUCCESS : OutboxEvent.OutboxStatus.PENDING)
                .attempts(besuTxHash != null ? 1 : 0)
                .build();
        outboxEventService.persist(outbox);

        AuditLog auditLog = AuditLog.builder()
                .actor(actor)
                .action("BATCH_HARVEST")
                .entity("batches")
                .entityId(batch.getId())
                .detail(toJson(Map.of(
                        "harvestDate", harvestDate.toString(),
                        "estimatedQuantity", Optional.ofNullable(command.estimatedQuantity()).orElse(0),
                        "besuTxHash", Optional.ofNullable(besuTxHash).orElse("PENDING_OUTBOX"),
                        "status", BatchStatus.HARVESTED.name()
                )))
                .ipAddr(command.clientIp())
                .build();
        auditLogService.persist(auditLog);

        return new HarvestResult(
                batch,
                command.estimatedQuantity(),
                command.area(),
                eventHash,
                besuTxHash,
                besuBlockNumber,
                explorerUrl,
                "Thu hoạch lô thành công và đã kích hoạt neo dữ liệu lên Besu Private Blockchain"
        );
    }

    private QcAssessment evaluateQc(EvaluateQcParam evalParam) {
        Batch batch = evalParam.batch();
        List<CultivationEvent> events = evalParam.events();
        QcRecordCommand command = evalParam.command();
        int currentAttempt = evalParam.currentAttempt();
        double avgBrix = evalParam.avgBrix();
        double avgWeight = evalParam.avgWeight();

        int minIsolationDays = Math.max(15, Optional.ofNullable(batch.getVariety())
                .map(Variety::getMinIsolationDays)
                .orElse(15));

        LocalDate sowDate = Optional.ofNullable(batch.getSowDate())
                .orElseGet(() -> events.stream()
                        .filter(e -> e.getEventType() == EventType.SOWING)
                        .findFirst()
                        .map(e -> Optional.ofNullable(e.getOccurredAt()).orElse(e.getCreatedAt()))
                        .map(epoch -> LocalDate.ofInstant(Instant.ofEpochMilli(epoch), ZoneId.systemDefault()))
                        .orElse(null));

        LocalDate expectedHarvestDate = sowDate != null ? sowDate.plusDays(80) : null;
        Long daysSinceSowing = sowDate != null ? ChronoUnit.DAYS.between(sowDate, LocalDate.now()) : null;

        boolean brixPass = avgBrix >= 13.0 && avgBrix <= 15.0;
        boolean weightPass = avgWeight >= 1.2 && avgWeight <= 1.8;

        Optional<CultivationEvent> isolationEventOpt = events.stream()
                .filter(e -> e.getEventType() == EventType.POLLINATION_ISOLATION)
                .reduce((first, second) -> second);

        if (isolationEventOpt.isEmpty()) {
            Map<String, Object> criteriaEval = buildCriteriaEvaluation(avgBrix, brixPass, avgWeight, weightPass,
                    minIsolationDays, null, null, false,
                    sowDate, expectedHarvestDate, daysSinceSowing, false, "ENGINEER");

            if (Boolean.TRUE.equals(command.passed())) {
                return new QcAssessment(
                        true,
                        QcRecordStatus.QC_PASSED,
                        null,
                        0,
                        null,
                        minIsolationDays,
                        "Kỹ sư xác nhận QC Đạt (Lô chưa ghi nhận sự kiện cách ly, kỹ sư xác nhận đạt yêu cầu chất lượng). Lô chuyển sang trạng thái QC_PASSED và ĐƯỢC PHÉP THU HOẠCH.",
                        false,
                        expectedHarvestDate,
                        daysSinceSowing,
                        criteriaEval
                );
            }

            return new QcAssessment(
                    false,
                    QcRecordStatus.PENDING_REVIEW,
                    "WAITING_ADMIN_ISOLATION_APPROVAL",
                    null,
                    null,
                    minIsolationDays,
                    "Chưa có sự kiện ngừng phân cách ly; kết quả QC đang chờ kiểm duyệt",
                    false,
                    expectedHarvestDate,
                    daysSinceSowing,
                    criteriaEval
            );
        }

        CultivationEvent isolationEvent = isolationEventOpt.get();
        Long isolationEpoch = Optional.ofNullable(isolationEvent.getOccurredAt()).orElse(isolationEvent.getCreatedAt());
        LocalDate isolationDate = LocalDate.ofInstant(Instant.ofEpochMilli(isolationEpoch), ZoneId.systemDefault());
        LocalDate harvestDate = resolveHarvestDate(command.harvestDate(), events, batch);

        long actualIsolationDays = Math.max(0, ChronoUnit.DAYS.between(isolationDate, harvestDate));
        int deficit = (int) Math.max(0, minIsolationDays - actualIsolationDays);
        boolean quarantinePass = deficit == 0;

        boolean systemSuggestedPassed = brixPass && weightPass && quarantinePass;

        Map<String, Object> criteriaEval = buildCriteriaEvaluation(avgBrix, brixPass, avgWeight, weightPass,
                minIsolationDays, actualIsolationDays, deficit, quarantinePass,
                sowDate, expectedHarvestDate, daysSinceSowing, systemSuggestedPassed, "ENGINEER");

        if (deficit > 0) {
            if (Boolean.TRUE.equals(command.passed())) {
                return new QcAssessment(
                        true,
                        QcRecordStatus.QC_PASSED,
                        null,
                        0,
                        actualIsolationDays,
                        minIsolationDays,
                        "Kỹ sư xác nhận QC Đạt (Thời gian cách ly thực tế: " + actualIsolationDays + "/" + minIsolationDays + " ngày; kỹ sư phê duyệt đạt chất lượng). Lô chuyển sang trạng thái QC_PASSED và ĐƯỢC PHÉP THU HOẠCH.",
                        systemSuggestedPassed,
                        expectedHarvestDate,
                        daysSinceSowing,
                        criteriaEval
                );
            }
            return new QcAssessment(
                    false,
                    QcRecordStatus.REJECTED,
                    "QUARANTINE_NOT_MET:DEFICIT_" + deficit,
                    deficit,
                    actualIsolationDays,
                    minIsolationDays,
                    "Thời gian cách ly chưa đủ (" + deficit + " ngày còn thiếu so với quy định tối thiểu " + minIsolationDays + " ngày). Lô bị hủy và không được thu hoạch.",
                    false,
                    expectedHarvestDate,
                    daysSinceSowing,
                    criteriaEval
            );
        }
        if (!Boolean.TRUE.equals(command.passed())) {
            boolean maxExceeded = currentAttempt >= 3;
            return new QcAssessment(
                    false,
                    maxExceeded ? QcRecordStatus.REJECTED : QcRecordStatus.FAILED,
                    "QUALITY_NOT_MET",
                    0,
                    actualIsolationDays,
                    minIsolationDays,
                    maxExceeded ? "Đã hết 3 lần QC vẫn không đạt chất lượng; lô bị hủy."
                            : "Kỹ sư đánh giá không đạt chất lượng (Lần " + currentAttempt + "/3). Cho phép QC lại.",
                    systemSuggestedPassed,
                    expectedHarvestDate,
                    daysSinceSowing,
                    criteriaEval
            );
        }

        return new QcAssessment(
                true,
                QcRecordStatus.QC_PASSED,
                null,
                0,
                actualIsolationDays,
                minIsolationDays,
                "QC trước thu hoạch ĐẠT (Gợi ý hệ thống: " + (systemSuggestedPassed ? "Đạt" : "Cần xem xét") + ", Kỹ sư quyết định: Đạt). Lô chuyển sang trạng thái QC_PASSED và ĐƯỢC PHÉP THU HOẠCH.",
                systemSuggestedPassed,
                expectedHarvestDate,
                daysSinceSowing,
                criteriaEval
        );
    }

    private Map<String, Object> buildCriteriaEvaluation(double avgBrix, boolean brixPass,
                                                         double avgWeight, boolean weightPass,
                                                         int requiredQuarantineDays, Long actualQuarantineDays,
                                                         Integer deficitDays, boolean quarantinePass,
                                                         LocalDate sowDate, LocalDate expectedHarvestDate,
                                                         Long daysSinceSowing, boolean systemSuggestedPassed,
                                                         String decisionRole) {
        Map<String, Object> criteria = new LinkedHashMap<>();
        criteria.put("brix", Map.of(
                "avgBrix", avgBrix,
                "standardRange", "13.0 - 15.0 °Bx",
                "passed", brixPass
        ));
        criteria.put("weight", Map.of(
                "avgWeightKg", avgWeight,
                "standardRange", "1.2 - 1.8 kg",
                "passed", weightPass
        ));
        criteria.put("quarantine", Map.of(
                "requiredDays", requiredQuarantineDays,
                "actualDays", actualQuarantineDays != null ? String.valueOf(actualQuarantineDays) : "CHƯA_CÓ_SỰ_KIỆN_NGỪNG_PHÂN",
                "deficitDays", deficitDays != null ? deficitDays : 0,
                "passed", quarantinePass
        ));
        criteria.put("harvestProjection", Map.of(
                "sowDate", sowDate != null ? sowDate.toString() : "N/A",
                "expectedHarvestDate", expectedHarvestDate != null ? expectedHarvestDate.toString() : "N/A",
                "daysSinceSowing", daysSinceSowing != null ? daysSinceSowing : 0,
                "standardGrowthDays", 80
        ));
        criteria.put("systemSuggestedPassed", systemSuggestedPassed);
        criteria.put("finalDecisionBy", decisionRole);
        return criteria;
    }

    private void validateEngineerPermission(Batch batch, User actor) {
        boolean isAdmin = actor.getRoles().stream().anyMatch(r -> r.getRoleName() == RoleEnum.ADMIN);
        boolean isEngineer = actor.getRoles().stream().anyMatch(r -> r.getRoleName() == RoleEnum.ENGINEER);

        boolean isQualityControl = actor.getRoles().stream()
                .anyMatch(r -> r.getRoleName() == RoleEnum.QUALITY_CONTROL);

        if (!isAdmin && !isEngineer && !isQualityControl) {
            throw new PermissionDeniedException(ErrorCode.PERMISSION_DENIED);
        }

        if (isAdmin || isQualityControl) {
            return;
        }

        boolean isAssigned = batchService.isAssigned(batch.getId(), actor.getId());
        boolean isCreator = Optional.ofNullable(batch.getCreatedBy())
                .map(User::getId)
                .map(id -> id.equals(actor.getId()))
                .orElse(false);

        if (!isAssigned && !isCreator) {
            throw new PermissionDeniedException(ErrorCode.BATCH_NOT_ASSIGNED);
        }
    }

    private void validateHarvestPermission(Batch batch, User actor) {
        boolean isAdmin = actor.getRoles().stream().anyMatch(r -> r.getRoleName() == RoleEnum.ADMIN);
        boolean isEngineer = actor.getRoles().stream().anyMatch(r -> r.getRoleName() == RoleEnum.ENGINEER);
        boolean isWorker = actor.getRoles().stream().anyMatch(r -> r.getRoleName() == RoleEnum.FARMER);

        if (!isAdmin && !isEngineer && !isWorker) {
            throw new PermissionDeniedException(ErrorCode.PERMISSION_DENIED);
        }

        if (isAdmin) {
            return;
        }

        boolean isAssigned = batchService.isAssigned(batch.getId(), actor.getId());
        boolean isCreator = Optional.ofNullable(batch.getCreatedBy())
                .map(User::getId)
                .map(id -> id.equals(actor.getId()))
                .orElse(false);

        if (!isAssigned && !isCreator) {
            throw new PermissionDeniedException(ErrorCode.BATCH_NOT_ASSIGNED);
        }
    }

    private void supersedePreviousQcRecordsAndEvents(List<CultivationEvent> events, Long batchId) {
        events.stream()
                .filter(ev -> ev.getEventType() == EventType.QC
                        && (ev.getStatus() == EventChainStatus.CONFIRMED || ev.getStatus() == EventChainStatus.PENDING))
                .forEach(ev -> {
                    ev.setStatus(EventChainStatus.SUPERSEDED);
                    cultivationEventService.save(ev);
                });

        qcRecordService.findByBatchId(batchId).stream()
                .filter(qr -> qr.getStatus() != QcRecordStatus.SUPERSEDED)
                .forEach(qr -> {
                    qr.applyStatus(QcRecordStatus.SUPERSEDED);
                    qcRecordService.merge(qr);
                });
    }

    private Map<String, Object> buildQcPayload(EvaluateQcParam evalParam, QcAssessment assessment,
                                               String actorRef, long now) {
        Map<String, Object> payloadMap = new LinkedHashMap<>();
        payloadMap.put("schemaVersion", "1.0");
        payloadMap.put("eventType", "QC");
        payloadMap.put("batchCode", Optional.ofNullable(evalParam.batch().getBatchCode()).orElse(""));
        payloadMap.put("occurredAt", Optional.ofNullable(evalParam.command().occurredAt()).orElse(now));
        payloadMap.put("actorRef", actorRef);

        Map<String, Object> dataMap = new LinkedHashMap<>();
        dataMap.put("brixSamples", evalParam.command().brixSamples());
        dataMap.put("weightSamples", evalParam.command().weightSamples());
        dataMap.put("avgBrix", evalParam.avgBrix());
        dataMap.put("avgWeightKg", evalParam.avgWeight());
        dataMap.put("passed", assessment.passed());
        dataMap.put("status", assessment.status());
        dataMap.put("failureReason", assessment.failureReason());
        dataMap.put("attemptNumber", evalParam.currentAttempt());
        dataMap.put("quarantineDaysActual", assessment.actualIsolationDays());
        dataMap.put("quarantineDaysRequired", assessment.requiredIsolationDays());
        dataMap.put("quarantineDaysDeficit", assessment.deficitDays());
        dataMap.put("systemSuggestedPassed", assessment.systemSuggestedPassed());
        dataMap.put("expectedHarvestDate", Optional.ofNullable(assessment.expectedHarvestDate()).map(LocalDate::toString).orElse(null));
        dataMap.put("daysSinceSowing", assessment.daysSinceSowing());
        dataMap.put("criteriaEvaluation", assessment.criteriaEvaluation());
        dataMap.put("note", Optional.ofNullable(evalParam.command().note()).orElse(""));
        payloadMap.put("data", dataMap);
        payloadMap.put("attachments", Optional.ofNullable(evalParam.command().photoHashes()).orElse(List.of()));

        return payloadMap;
    }

    private LocalDate resolveHarvestDate(String inputDate, List<CultivationEvent> events, Batch batch) {
        if (inputDate != null && !inputDate.isBlank()) {
            try {
                return LocalDate.parse(inputDate);
            } catch (Exception ignored) {
            }
        }

        return events.stream()
                .filter(e -> e.getEventType() == EventType.HARVEST && e.getOccurredAt() != null)
                .findFirst()
                .map(e -> LocalDate.ofInstant(Instant.ofEpochMilli(e.getOccurredAt()), ZoneId.systemDefault()))
                .orElseGet(() -> Optional.ofNullable(batch.getHarvestDate()).orElse(LocalDate.now()));
    }

    private static String toJson(Object obj) {
        if (obj == null) return null;
        try {
            return MAPPER.writeValueAsString(obj);
        } catch (Exception e) {
            throw new RuntimeException("Lỗi chuyển đổi dữ liệu sang JSON: " + e.getMessage(), e);
        }
    }

    private static <T> T fromJson(String json, TypeReference<T> ref) {
        if (json == null || json.isBlank()) return null;
        try {
            return MAPPER.readValue(json, ref);
        } catch (Exception e) {
            return null;
        }
    }
}