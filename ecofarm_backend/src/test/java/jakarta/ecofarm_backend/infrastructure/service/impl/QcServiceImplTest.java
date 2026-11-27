package jakarta.ecofarm_backend.infrastructure.service.impl;

import jakarta.ecofarm_backend.common.dto.request.HarvestBatchParam;
import jakarta.ecofarm_backend.common.dto.request.HarvestRequest;
import jakarta.ecofarm_backend.common.dto.request.RecordQcRequest;
import jakarta.ecofarm_backend.common.dto.request.ReviewQcParam;
import jakarta.ecofarm_backend.common.dto.request.ReviewQcRequest;
import jakarta.ecofarm_backend.common.dto.response.HarvestResponse;
import jakarta.ecofarm_backend.common.dto.response.QcResponse;
import jakarta.ecofarm_backend.common.enums.ErrorCode;
import jakarta.ecofarm_backend.common.enums.EventChainStatus;
import jakarta.ecofarm_backend.common.enums.EventReviewStatus;
import jakarta.ecofarm_backend.common.enums.EventType;
import jakarta.ecofarm_backend.common.enums.RoleEnum;
import jakarta.ecofarm_backend.common.exception.ConflictException;
import jakarta.ecofarm_backend.common.exception.PermissionDeniedException;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Batch;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.CultivationEvent;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.QcRecord;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Role;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.User;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Variety;
import jakarta.ecofarm_backend.infrastructure.service.AuditLogService;
import jakarta.ecofarm_backend.infrastructure.service.BatchService;
import jakarta.ecofarm_backend.infrastructure.service.CultivationEventService;
import jakarta.ecofarm_backend.infrastructure.service.OutboxEventService;
import jakarta.ecofarm_backend.infrastructure.service.QcRecordService;
import jakarta.ecofarm_backend.infrastructure.service.UserService;
import jakarta.ecofarm_backend.modules.blockchain.client.BesuClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static jakarta.ecofarm_backend.support.TestDoubles.inject;
import static jakarta.ecofarm_backend.support.TestDoubles.invokePrivate;
import static jakarta.ecofarm_backend.support.TestDoubles.proxy;
import static org.junit.jupiter.api.Assertions.*;

class QcServiceImplTest {
    private QcServiceImpl service;
    private Batch batch;
    private User reviewer;
    private QcRecord pendingRecord;
    private CultivationEvent linkedEvent;
    private int merged, savedEvents, savedBatches, auditLogs;

    @BeforeEach
    void setUp() {
        batch = Batch.builder().id(1L).batchCode("DL-TEST").status("QC_PASSED").build();
        reviewer = user(9L, RoleEnum.ADMIN);
        pendingRecord = QcRecord.builder().id(5L).batch(batch).status("PENDING_REVIEW")
                .clientEventId("evt-1").build();
        linkedEvent = CultivationEvent.builder().id(7L).clientEventId("evt-1").build();
        merged = savedEvents = savedBatches = auditLogs = 0;

        service = new QcServiceImpl();
        UserService userService = proxy(UserService.class, (p, m, a) ->
                "findById".equals(m.getName()) ? Optional.of(reviewer) : unexpected(m.getName()));
        BatchService batchService = proxy(BatchService.class, (p, m, a) -> switch (m.getName()) {
            case "findById" -> batch;
            case "save" -> { savedBatches++; yield batch; }
            case "isAssigned" -> true;
            default -> unexpected(m.getName());
        });
        QcRecordService qcRecordService = proxy(QcRecordService.class, (p, m, a) -> switch (m.getName()) {
            case "findLatestByBatchId" -> pendingRecord;
            case "merge" -> { merged++; yield pendingRecord; }
            case "findByBatchId" -> List.of();
            default -> unexpected(m.getName());
        });
        CultivationEventService eventService = proxy(CultivationEventService.class, (p, m, a) -> switch (m.getName()) {
            case "findByClientEventId" -> Optional.of(linkedEvent);
            case "save" -> { savedEvents++; yield a[0]; }
            default -> unexpected(m.getName());
        });
        AuditLogService auditLogService = proxy(AuditLogService.class, (p, m, a) -> {
            auditLogs++;
            return null;
        });
        inject(service, "userService", userService);
        inject(service, "batchService", batchService);
        inject(service, "qcRecordService", qcRecordService);
        inject(service, "cultivationEventService", eventService);
        inject(service, "auditLogService", auditLogService);
        inject(service, "outboxEventService", proxy(OutboxEventService.class, (p, m, a) -> 1));
        inject(service, "besuClient", new FailingBesuClient());
    }

    private static User user(Long id, RoleEnum... roles) {
        return User.builder().id(id).email("u" + id + "@ecofarm.local")
                .roles(java.util.Arrays.stream(roles)
                        .<Role>map(r -> Role.builder().roleName(r).build()).toList())
                .build();
    }

    private static Object unexpected(String method) {
        throw new AssertionError("Unexpected service call: " + method);
    }

    private static final class FailingBesuClient extends BesuClient {
        @Override public String sendTransaction(String data) { throw new IllegalStateException("no chain in unit test"); }
        @Override public long getCurrentBlockNumber() throws IOException { return 0L; }
    }

    private QcServiceImpl.QcAssessment assess(boolean passed, double brix, double weight,
                                               CultivationEvent isolation, int attempt) {
        Batch varietyBatch = Batch.builder().id(2L).batchCode("DL-QC")
                .variety(Variety.builder().minIsolationDays(15).build())
                .sowDate(LocalDate.now().minusDays(60)).build();
        List<CultivationEvent> events = isolation == null ? List.of() : List.of(isolation);
        RecordQcRequest request = RecordQcRequest.builder().passed(passed)
                .harvestDate(LocalDate.now().toString()).build();
        return invokePrivate(service, "evaluateQc", QcServiceImpl.EvaluateQcParam.builder()
                .batch(varietyBatch).events(events).request(request)
                .currentAttempt(attempt).avgBrix(brix).avgWeight(weight).build());
    }

    private static CultivationEvent isolationDaysAgo(long days) {
        return CultivationEvent.builder().eventType(EventType.POLLINATION_ISOLATION)
                .occurredAt(System.currentTimeMillis() - days * 86_400_000L).build();
    }

    // ---- evaluateQc (private decision tree) ----

    @Test
    void noIsolationEventEngineerConfirmsPass() {
        QcServiceImpl.QcAssessment a = assess(true, 14.0, 1.5, null, 1);
        assertTrue(a.passed());
        assertEquals("QC_PASSED", a.status());
        assertEquals(0, a.deficitDays());
        assertFalse(a.systemSuggestedPassed());
    }

    @Test
    void noIsolationEventWithoutEngineerConfirmationWaitsForReview() {
        QcServiceImpl.QcAssessment a = assess(false, 14.0, 1.5, null, 1);
        assertFalse(a.passed());
        assertEquals("PENDING_REVIEW", a.status());
        assertEquals("WAITING_ADMIN_ISOLATION_APPROVAL", a.failureReason());
    }

    @Test
    void enoughIsolationDaysAndQualityPass() {
        QcServiceImpl.QcAssessment a = assess(true, 14.0, 1.5, isolationDaysAgo(20), 1);
        assertTrue(a.passed());
        assertEquals("QC_PASSED", a.status());
        assertEquals(0, a.deficitDays());
        assertEquals(20L, a.actualIsolationDays());
        assertTrue(a.systemSuggestedPassed());
    }

    @Test
    void isolationDeficitWithoutOverrideRejectsWithDeficit() {
        QcServiceImpl.QcAssessment a = assess(false, 14.0, 1.5, isolationDaysAgo(5), 1);
        assertFalse(a.passed());
        assertEquals("REJECTED", a.status());
        assertEquals(10, a.deficitDays());
        assertEquals("QUARANTINE_NOT_MET:DEFICIT_10", a.failureReason());
    }

    @Test
    void isolationDeficitWithEngineerOverrideStillPassesButSuggestionIsFalse() {
        QcServiceImpl.QcAssessment a = assess(true, 14.0, 1.5, isolationDaysAgo(5), 1);
        assertTrue(a.passed());
        assertEquals("QC_PASSED", a.status());
        assertFalse(a.systemSuggestedPassed());
    }

    @Test
    void thirdFailedAttemptBecomesRejected() {
        QcServiceImpl.QcAssessment a = assess(false, 12.0, 2.0, isolationDaysAgo(20), 3);
        assertEquals("REJECTED", a.status());
        assertEquals("QUALITY_NOT_MET", a.failureReason());
    }

    @Test
    void earlierFailedAttemptAllowsRetry() {
        QcServiceImpl.QcAssessment a = assess(false, 12.0, 2.0, isolationDaysAgo(20), 1);
        assertEquals("FAILED", a.status());
        assertFalse(a.systemSuggestedPassed());
    }

    // ---- reviewQc ----

    private ReviewQcParam reviewParam(String decision, String note) {
        return ReviewQcParam.builder().batchId(1L).adminId(9L)
                .request(ReviewQcRequest.builder().decision(decision).note(note).build()).build();
    }

    @Test
    void approveMovesRecordAndBatchToQcPassed() {
        QcResponse response = service.reviewQc(reviewParam("approved", "  hop le  "));
        assertEquals("QC_PASSED", pendingRecord.getStatus());
        assertTrue(pendingRecord.getPassed());
        assertEquals("APPROVED", pendingRecord.getAdminDecision());
        assertEquals("hop le", pendingRecord.getAdminNote());
        assertEquals("QC_PASSED", batch.getStatus());
        assertEquals(EventReviewStatus.APPROVED, linkedEvent.getReviewStatus());
        assertEquals(EventChainStatus.CONFIRMED, linkedEvent.getStatus());
        assertEquals(1, merged);
        assertEquals(1, savedEvents);
        assertEquals(1, savedBatches);
        assertEquals(1, auditLogs);
        assertEquals("QC_PASSED", response.getStatus());
    }

    @Test
    void rejectSetsFailureReasonAndEventRejectReason() {
        service.reviewQc(reviewParam("REJECTED", "khong dat"));
        assertEquals("REJECTED", pendingRecord.getStatus());
        assertFalse(pendingRecord.getPassed());
        assertEquals("REVIEW_REJECTED: khong dat", pendingRecord.getFailureReason());
        assertEquals("REJECTED", batch.getStatus());
        assertEquals(EventReviewStatus.REJECTED, linkedEvent.getReviewStatus());
        assertEquals(EventChainStatus.SUPERSEDED, linkedEvent.getStatus());
        assertEquals("khong dat", linkedEvent.getRejectReason());
    }

    @Test
    void blankNoteIsRejectedBeforeAnyMutation() {
        ConflictException ex = assertThrows(ConflictException.class,
                () -> service.reviewQc(reviewParam("APPROVED", "   ")));
        assertEquals(ErrorCode.QC_ADMIN_NOTE_REQUIRED.getCode(), ex.getCode());
        assertEquals(0, merged);
    }

    @Test
    void nonReviewerRoleIsDenied() {
        reviewer = user(9L, RoleEnum.FARMER);
        assertThrows(PermissionDeniedException.class,
                () -> service.reviewQc(reviewParam("APPROVED", "hop le")));
        assertEquals(0, merged);
    }

    @Test
    void documentsCurrentNpeOnNullDecision() {
        // KNOWN BUG: decision is validated only by Bean Validation at the resource
        // boundary; a null value reaching the service NPEs at toUpperCase()
        // (infrastructure/service/impl/QcServiceImpl.java:269).
        assertThrows(NullPointerException.class, () -> service.reviewQc(reviewParam(null, "hop le")));
    }

    @Test
    void documentsCurrentNpeOnNullRoles() {
        // KNOWN BUG: reviewer.getRoles() is dereferenced without a null guard
        // (infrastructure/service/impl/QcServiceImpl.java:236).
        reviewer = User.builder().id(9L).roles(null).build();
        assertThrows(NullPointerException.class, () -> service.reviewQc(reviewParam("APPROVED", "hop le")));
    }

    // ---- harvestBatch guards ----

    @Test
    void harvestRequiresQcPassedStatus() {
        batch.setStatus("GROWING");
        ConflictException ex = assertThrows(ConflictException.class,
                () -> service.harvestBatch(HarvestBatchParam.builder().batchId(1L).actorId(9L)
                        .request(HarvestRequest.builder().clientEventId("h-1").build()).build()));
        assertEquals(ErrorCode.PRE_HARVEST_QC_REQUIRED.getCode(), ex.getCode());
    }

    @Test
    void harvestIsIdempotentByClientEventId() {
        // Arrange an existing harvest event via the injected event service handler.
        CultivationEvent existing = CultivationEvent.builder().eventHash("0xHARVEST").build();
        inject(service, "cultivationEventService", proxy(CultivationEventService.class, (p, m, a) ->
                "findByClientEventId".equals(m.getName()) ? Optional.of(existing) : unexpected(m.getName())));

        HarvestResponse response = service.harvestBatch(HarvestBatchParam.builder()
                .batchId(1L).actorId(9L)
                .request(HarvestRequest.builder().clientEventId("h-1").estimatedQuantity(100).build()).build());

        assertEquals("0xHARVEST", response.getEventHash());
        assertTrue(response.getMessage().contains("da duoc ghi nhan truoc") || response.getMessage().contains("trước đó"));
        assertEquals("QC_PASSED", batch.getStatus()); // replay must not mutate status
    }
}
