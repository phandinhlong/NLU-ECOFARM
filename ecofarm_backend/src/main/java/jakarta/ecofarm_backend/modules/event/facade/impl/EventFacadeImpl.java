package jakarta.ecofarm_backend.modules.event.facade.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.ecofarm_backend.common.dto.request.EventPageCriteria;
import jakarta.ecofarm_backend.common.dto.request.PageCriteria;
import jakarta.ecofarm_backend.common.dto.response.BaseResponse;
import jakarta.ecofarm_backend.common.dto.response.CursorPageResponse;
import jakarta.ecofarm_backend.common.enums.BatchStatus;
import jakarta.ecofarm_backend.common.enums.ErrorCode;
import jakarta.ecofarm_backend.common.enums.EventChainStatus;
import jakarta.ecofarm_backend.common.enums.EventReviewStatus;
import jakarta.ecofarm_backend.common.enums.EventType;
import jakarta.ecofarm_backend.common.enums.OutboxTarget;
import jakarta.ecofarm_backend.common.enums.RoleEnum;
import jakarta.ecofarm_backend.common.exception.ConflictException;
import jakarta.ecofarm_backend.common.exception.EntityNotFoundException;
import jakarta.ecofarm_backend.common.exception.PermissionDeniedException;
import jakarta.ecofarm_backend.common.exception.UnprocessableEntityException;
import jakarta.ecofarm_backend.common.util.CanonicalJsonUtil;
import jakarta.ecofarm_backend.common.util.CurrentUserUtil;
import jakarta.ecofarm_backend.infrastructure.blockchain.BesuClient;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Batch;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.BatchAssignment;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.CultivationEvent;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.OutboxEvent;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.User;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Variety;
import jakarta.ecofarm_backend.infrastructure.security.UserSecurityDetailsPrincipal;
import jakarta.ecofarm_backend.infrastructure.service.BatchService;
import jakarta.ecofarm_backend.infrastructure.service.CultivationEventService;
import jakarta.ecofarm_backend.infrastructure.service.EventSchemaService;
import jakarta.ecofarm_backend.infrastructure.service.OutboxEventService;
import jakarta.ecofarm_backend.infrastructure.service.UserService;
import jakarta.ecofarm_backend.modules.event.dto.AmendEventRequest;
import jakarta.ecofarm_backend.modules.event.dto.CreateEventRequest;
import jakarta.ecofarm_backend.modules.event.dto.EventRecordCommand;
import jakarta.ecofarm_backend.modules.event.dto.EventResponse;
import jakarta.ecofarm_backend.modules.event.dto.ReassignApproverRequest;
import jakarta.ecofarm_backend.modules.event.dto.RejectEventRequest;
import jakarta.ecofarm_backend.modules.event.facade.EventFacade;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@ApplicationScoped
public class EventFacadeImpl implements EventFacade {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String GENESIS_PREV_HASH = "0x" + "0".repeat(64);
    private static final int DEFAULT_MIN_ISOLATION_DAYS = 15;

    @Inject
    private BatchService batchService;

    @Inject
    private CultivationEventService cultivationEventService;

    @Inject
    private OutboxEventService outboxEventService;

    @Inject
    private EventSchemaService eventSchemaService;

    @Inject
    private UserService userService;

    @Inject
    private CurrentUserUtil currentUser;

    @Inject
    private BesuClient besuClient;

    @Override
    @Transactional
    public CultivationEvent record(EventRecordCommand command) {
        Long batchId = command.getBatchId();
        EventType type = command.getEventType();
        Long occurredAt = command.getOccurredAt();
        Map<String, Object> data = command.getData();
        Long actorId = command.getActorId();
        Batch batch = batchService.findById(batchId);
        if (batch == null) {
            throw new EntityNotFoundException(ErrorCode.BATCH_NOT_FOUND);
        }

        BatchStatus status = batch.getStatus() == null ? BatchStatus.DRAFT : batch.getStatus();
        if (status.isLocked()) {
            throw new ConflictException(ErrorCode.BATCH_LOCKED);
        }

        long now = System.currentTimeMillis();
        long effectiveOccurredAt = occurredAt == null ? now : occurredAt;
        if (effectiveOccurredAt > now) {
            throw new UnprocessableEntityException(ErrorCode.EVENT_ORDER_INVALID);
        }

        List<String> errors = eventSchemaService.validate(type, data);
        if (!errors.isEmpty()) {
            throw new UnprocessableEntityException(ErrorCode.EVENT_SCHEMA_INVALID, errors);
        }

        String prevHash = resolvePrevHash(batchId);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("schemaVersion", command.getSchemaVersion() == null ? 1 : command.getSchemaVersion());
        payload.put("eventType", type.name());
        payload.put("batchCode", batch.getBatchCode());
        payload.put("occurredAt", effectiveOccurredAt);
        payload.put("actorRef", "U" + actorId);
        payload.put("prevHash", prevHash);
        payload.put("data", data == null ? new LinkedHashMap<>() : data);

        String json = CanonicalJsonUtil.toCanonicalJson(payload);
        String hash = CanonicalJsonUtil.hashJson(json);
        String batchIdHash = org.web3j.crypto.Hash.sha3String(batch.getBatchCode());
        int seq = outboxEventService.findNextSeqByBatchIdHash(batchIdHash);

        CultivationEvent event = CultivationEvent.builder()
                .batch(batch)
                .seq(seq)
                .eventType(type)
                .status(EventChainStatus.PENDING)
                .reviewStatus(EventReviewStatus.UNREVIEWED)
                .recordedBy(userService.findById(actorId).orElse(null))
                .recordedAt(now)
                .amendsEvent(command.getAmendsEventId() == null ? null
                        : cultivationEventService.findById(command.getAmendsEventId()).orElse(null))
                .eventData(json)
                .notes(command.getNotes())
                .prevHash(prevHash)
                .build();
        cultivationEventService.save(event);

        String outboxJson = CanonicalJsonUtil.toCanonicalJson(
                Map.of(
                        "eventHash", hash,
                        "prevHash", prevHash,
                        "payload", CanonicalJsonUtil.sortMap(payload)
                )
        );
        OutboxEvent outbox = OutboxEvent.builder()
                .batchIdHash(batchIdHash)
                .seq(seq)
                .targetChain(command.getTargetChain() == null ? OutboxTarget.BOTH : command.getTargetChain())
                .payload(outboxJson)
                .status(OutboxEvent.OutboxStatus.PENDING)
                .retryCount(0)
                .build();
        outboxEventService.persist(outbox);

        return event;
    }

    @Override
    @Transactional
    public EventResponse createEvent(Long batchId, CreateEventRequest request) {
        UserSecurityDetailsPrincipal principal = requirePrincipal();
        Batch batch = batchService.findById(batchId);
        if (batch == null) {
            throw new EntityNotFoundException(ErrorCode.BATCH_NOT_FOUND);
        }
        requireAssigned(principal, batchId);

        BatchStatus status = batch.getStatus() == null ? BatchStatus.DRAFT : batch.getStatus();
        if (status.isLocked()) {
            throw new ConflictException(ErrorCode.BATCH_LOCKED);
        }

        long now = System.currentTimeMillis();
        long occurredAt = parseOccurredAt(request.getOccurredAt(), now);
        if (occurredAt > now) {
            throw new UnprocessableEntityException(ErrorCode.EVENT_ORDER_INVALID);
        }

        EventType type = request.getEventType();
        List<String> schemaErrors = eventSchemaService.validate(type, request.getData());
        if (!schemaErrors.isEmpty()) {
            throw new UnprocessableEntityException(ErrorCode.EVENT_SCHEMA_INVALID, schemaErrors);
        }

        validateOrdering(type, request.getData(), batch, occurredAt);

        CultivationEvent event = record(EventRecordCommand.builder()
                .batchId(batchId)
                .eventType(type)
                .occurredAt(occurredAt)
                .data(request.getData())
                .notes(request.getNotes())
                .actorId(principal.getId())
                .schemaVersion(request.getSchemaVersion())
                .build());

        if (type == EventType.POLLINATION) {
            Variety variety = batch.getVariety();
            if (variety != null && variety.getGrowthCycleDays() != null) {
                long expectedHarvestMillis = Instant.ofEpochMilli(occurredAt)
                        .plus(Duration.ofDays(variety.getGrowthCycleDays()))
                        .toEpochMilli();
                batch.setExpectedHarvestDate(expectedHarvestMillis);
                batchService.save(batch);
            }
        }

        return toResponse(event);
    }

    @Override
    public BaseResponse<CursorPageResponse<EventResponse>> findEvents(Long batchId, Long lastIndex, EventReviewStatus reviewStatus) {
        UserSecurityDetailsPrincipal principal = requirePrincipal();
        Batch batch = batchService.findById(batchId);
        if (batch == null) {
            throw new EntityNotFoundException(ErrorCode.BATCH_NOT_FOUND);
        }
        requireAssigned(principal, batchId);

        Long cursor = lastIndex == null || lastIndex <= 0 ? null : lastIndex;
        EventPageCriteria criteria = EventPageCriteria.builder()
                .batchId(batchId)
                .lastIndex(cursor)
                .reviewStatus(reviewStatus)
                .limit(PageCriteria.LENGTH + 1)
                .build();
        List<CultivationEvent> rows = cultivationEventService.findPage(criteria);
        boolean hasMore = rows.size() > PageCriteria.LENGTH;
        List<CultivationEvent> page = hasMore ? rows.subList(0, PageCriteria.LENGTH) : rows;
        Long nextIndex = page.isEmpty() ? null : page.get(page.size() - 1).getId();
        List<EventResponse> content = page.stream().map(this::toResponse).toList();
        return BaseResponse.build(new CursorPageResponse<>(content, nextIndex, hasMore));
    }

    @Override
    public BaseResponse<CursorPageResponse<EventResponse>> findReviewQueue(Long lastIndex, Long greenhouseId, EventReviewStatus reviewStatus) {
        UserSecurityDetailsPrincipal principal = requirePrincipal();
        requireEngineer(principal);

        EventReviewStatus filter = reviewStatus == null ? EventReviewStatus.UNREVIEWED : reviewStatus;
        Long cursor = lastIndex == null || lastIndex <= 0 ? null : lastIndex;
        EventPageCriteria criteria = EventPageCriteria.builder()
                .lastIndex(cursor)
                .reviewStatus(filter)
                .excludeRecordedById(principal.getId())
                .limit(PageCriteria.LENGTH + 1)
                .build();
        List<CultivationEvent> rows = cultivationEventService.findReviewPage(greenhouseId, criteria);
        boolean hasMore = rows.size() > PageCriteria.LENGTH;
        List<CultivationEvent> page = hasMore ? rows.subList(0, PageCriteria.LENGTH) : rows;
        Long nextIndex = page.isEmpty() ? null : page.get(page.size() - 1).getId();
        List<EventResponse> content = page.stream().map(this::toResponse).toList();
        return BaseResponse.build(new CursorPageResponse<>(content, nextIndex, hasMore));
    }

    @Override
    public BaseResponse<Long> countReviewQueue(Long greenhouseId, EventReviewStatus reviewStatus) {
        UserSecurityDetailsPrincipal principal = requirePrincipal();
        requireEngineer(principal);

        EventReviewStatus filter = reviewStatus == null ? EventReviewStatus.UNREVIEWED : reviewStatus;
        return BaseResponse.build(cultivationEventService.countReviewPage(greenhouseId, filter, principal.getId()));
    }

    @Override
    public BaseResponse<EventResponse> findEvent(Long id) {
        UserSecurityDetailsPrincipal principal = requirePrincipal();
        CultivationEvent event = loadEvent(id);
        requireAssigned(principal, event.getBatch().getId());
        return BaseResponse.build(toResponse(event));
    }

    @Override
    @Transactional
    public BaseResponse<EventResponse> approve(Long id) {
        UserSecurityDetailsPrincipal principal = requirePrincipal();
        requireEngineer(principal);
        CultivationEvent event = loadEvent(id);
        if (event.getReviewStatus() != EventReviewStatus.UNREVIEWED) {
            throw new ConflictException(ErrorCode.EVENT_ALREADY_REVIEWED);
        }
        if (event.getStatus() == EventChainStatus.SUPERSEDED) {
            throw new ConflictException(ErrorCode.EVENT_ALREADY_SUPERSEDED);
        }
        Batch batch = event.getBatch();
        ensureNotLocked(batch);
        approvalScope(event, principal, true);

        long now = System.currentTimeMillis();
        event.setReviewStatus(EventReviewStatus.APPROVED);
        event.setStatus(EventChainStatus.CONFIRMED);
        event.setReviewedBy(userService.findById(principal.getId()).orElse(null));
        event.setReviewedAt(now);
        cultivationEventService.save(event);

        String targetHash = CanonicalJsonUtil.hashJson(event.getEventData());
        createMetaEvent(batch, EventType.EVENT_APPROVED, targetHash, principal.getId(), now, OutboxTarget.BOTH);
        return BaseResponse.build(toResponse(event));
    }

    @Override
    @Transactional
    public BaseResponse<EventResponse> reject(Long id, RejectEventRequest request) {
        UserSecurityDetailsPrincipal principal = requirePrincipal();
        requireEngineer(principal);
        CultivationEvent event = loadEvent(id);
        if (event.getReviewStatus() != EventReviewStatus.UNREVIEWED) {
            throw new ConflictException(ErrorCode.EVENT_ALREADY_REVIEWED);
        }
        if (event.getStatus() == EventChainStatus.SUPERSEDED) {
            throw new ConflictException(ErrorCode.EVENT_ALREADY_SUPERSEDED);
        }
        Batch batch = event.getBatch();
        ensureNotLocked(batch);
        approvalScope(event, principal, true);

        long now = System.currentTimeMillis();
        String prevHash = resolvePrevHash(batch.getId());
        String targetHash = CanonicalJsonUtil.hashJson(event.getEventData());

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("targetEventId", event.getId());
        data.put("targetEventHash", targetHash);
        data.put("reason", request.getReason());

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("schemaVersion", 1);
        payload.put("eventType", EventType.EVENT_REJECTED.name());
        payload.put("batchCode", batch.getBatchCode());
        payload.put("occurredAt", now);
        payload.put("actorRef", "U" + principal.getId());
        payload.put("prevHash", prevHash);
        payload.put("data", data);

        String json = CanonicalJsonUtil.toCanonicalJson(payload);
        String hash = CanonicalJsonUtil.hashJson(json);
        String batchIdHash = org.web3j.crypto.Hash.sha3String(batch.getBatchCode());
        int seq = outboxEventService.findNextSeqByBatchIdHash(batchIdHash);

        event.setReviewStatus(EventReviewStatus.REJECTED);
        event.setReviewedBy(userService.findById(principal.getId()).orElse(null));
        event.setReviewedAt(now);
        event.setNotes(request.getReason());
        cultivationEventService.save(event);

        CultivationEvent meta = CultivationEvent.builder()
                .batch(batch)
                .seq(seq)
                .eventType(EventType.EVENT_REJECTED)
                .status(EventChainStatus.CONFIRMED)
                .reviewStatus(EventReviewStatus.APPROVED)
                .recordedBy(event.getRecordedBy())
                .recordedAt(now)
                .eventData(json)
                .notes(request.getReason())
                .prevHash(prevHash)
                .build();
        cultivationEventService.save(meta);

        String outboxJson = CanonicalJsonUtil.toCanonicalJson(
                Map.of(
                        "eventHash", hash,
                        "prevHash", prevHash,
                        "payload", CanonicalJsonUtil.sortMap(payload)
                )
        );
        try {
            besuClient.sendTransaction(outboxJson);
        } catch (Exception e) {
            throw new ConflictException(ErrorCode.ANCHOR_FAILED, List.of("Không thể ghi từ chối lên chuỗi riêng: " + e.getMessage()));
        }
        OutboxEvent outbox = OutboxEvent.builder()
                .batchIdHash(batchIdHash)
                .seq(seq)
                .targetChain(OutboxTarget.PRIVATE)
                .payload(outboxJson)
                .status(OutboxEvent.OutboxStatus.SUCCESS)
                .processedAt(now)
                .retryCount(0)
                .build();
        outboxEventService.persist(outbox);

        return BaseResponse.build(toResponse(event));
    }

    @Override
    @Transactional
    public BaseResponse<EventResponse> reassignApprover(Long id, ReassignApproverRequest request) {
        UserSecurityDetailsPrincipal principal = requirePrincipal();
        requireAdmin(principal);
        CultivationEvent event = loadEvent(id);
        if (event.getReviewStatus() != EventReviewStatus.UNREVIEWED) {
            throw new ConflictException(ErrorCode.EVENT_ALREADY_REVIEWED);
        }
        User engineer = userService.findById(request.getEngineerId())
                .orElseThrow(() -> new EntityNotFoundException(ErrorCode.USER_NOT_FOUND));
        if (engineer.getRoles() == null || engineer.getRoles().stream().noneMatch(r -> r.getRoleName() == RoleEnum.ENGINEER)) {
            throw new ConflictException(ErrorCode.WORKER_INVALID_ROLE);
        }
        event.setPendingApprover(engineer);
        cultivationEventService.save(event);
        return BaseResponse.build(toResponse(event));
    }

    @Override
    @Transactional
    public BaseResponse<EventResponse> amend(Long id, AmendEventRequest request) {
        UserSecurityDetailsPrincipal principal = requirePrincipal();
        requireEngineer(principal);
        CultivationEvent target = loadEvent(id);
        if (target.getStatus() == EventChainStatus.SUPERSEDED) {
            throw new ConflictException(ErrorCode.EVENT_ALREADY_SUPERSEDED);
        }
        Batch batch = target.getBatch();
        ensureNotLocked(batch);
        approvalScope(target, principal, true);

        long now = System.currentTimeMillis();
        long occurredAt = parseOccurredAt(request.getOccurredAt(), now);
        if (occurredAt > now) {
            throw new UnprocessableEntityException(ErrorCode.EVENT_ORDER_INVALID);
        }

        List<String> errors = eventSchemaService.validate(target.getEventType(), request.getData());
        if (!errors.isEmpty()) {
            throw new UnprocessableEntityException(ErrorCode.EVENT_SCHEMA_INVALID, errors);
        }

        validateOrdering(target.getEventType(), request.getData(), batch, occurredAt);

        CultivationEvent newEvent = record(EventRecordCommand.builder()
                .batchId(batch.getId())
                .eventType(target.getEventType())
                .occurredAt(occurredAt)
                .data(request.getData())
                .notes(request.getNotes())
                .actorId(principal.getId())
                .schemaVersion(1)
                .targetChain(OutboxTarget.BOTH)
                .amendsEventId(target.getId())
                .build());
        newEvent.setAmendReason(request.getAmendReason());
        newEvent.setNotes(request.getNotes());
        newEvent.setReviewStatus(EventReviewStatus.UNREVIEWED);
        cultivationEventService.save(newEvent);

        target.setStatus(EventChainStatus.SUPERSEDED);
        cultivationEventService.save(target);

        return BaseResponse.build(toResponse(newEvent));
    }

    private CultivationEvent loadEvent(Long id) {
        return cultivationEventService.findById(id)
                .orElseThrow(() -> new EntityNotFoundException(ErrorCode.EVENT_NOT_FOUND));
    }

    private void ensureNotLocked(Batch batch) {
        BatchStatus status = batch.getStatus() == null ? BatchStatus.DRAFT : batch.getStatus();
        if (status.isLocked()) {
            throw new ConflictException(ErrorCode.BATCH_LOCKED);
        }
    }

    private void approvalScope(CultivationEvent event, UserSecurityDetailsPrincipal principal, boolean allowAdminOverride) {
        User recorder = event.getRecordedBy();

        if (event.getPendingApprover() != null && event.getPendingApprover().getId().equals(principal.getId())) {
            return;
        }

        if (recorder != null && recorder.getId().equals(principal.getId())) {
            throw new PermissionDeniedException(ErrorCode.PERMISSION_DENIED);
        }

        boolean isEngineer = principal.hasRole(RoleEnum.ENGINEER.name());
        boolean isAdmin = principal.hasRole(RoleEnum.ADMIN.name());
        if (isEngineer || (allowAdminOverride && isAdmin)) {
            return;
        }

        throw new PermissionDeniedException(ErrorCode.EVENT_APPROVER_NOT_ASSIGNED);
    }

    private void requireEngineer(UserSecurityDetailsPrincipal principal) {
        if (!principal.hasRole(RoleEnum.ENGINEER.name())) {
            throw new PermissionDeniedException(ErrorCode.PERMISSION_DENIED);
        }
    }

    private void requireAdmin(UserSecurityDetailsPrincipal principal) {
        if (!principal.hasRole(RoleEnum.ADMIN.name())) {
            throw new PermissionDeniedException(ErrorCode.PERMISSION_DENIED);
        }
    }

    private void createMetaEvent(Batch batch, EventType type, String targetHash, Long actorId, long now, OutboxTarget target) {
        String prevHash = resolvePrevHash(batch.getId());
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("targetEventHash", targetHash);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("schemaVersion", 1);
        payload.put("eventType", type.name());
        payload.put("batchCode", batch.getBatchCode());
        payload.put("occurredAt", now);
        payload.put("actorRef", "U" + actorId);
        payload.put("prevHash", prevHash);
        payload.put("data", data);

        String json = CanonicalJsonUtil.toCanonicalJson(payload);
        String hash = CanonicalJsonUtil.hashJson(json);
        String batchIdHash = org.web3j.crypto.Hash.sha3String(batch.getBatchCode());
        int seq = outboxEventService.findNextSeqByBatchIdHash(batchIdHash);

        CultivationEvent meta = CultivationEvent.builder()
                .batch(batch)
                .seq(seq)
                .eventType(type)
                .status(EventChainStatus.CONFIRMED)
                .reviewStatus(EventReviewStatus.APPROVED)
                .recordedBy(userService.findById(actorId).orElse(null))
                .recordedAt(now)
                .eventData(json)
                .prevHash(prevHash)
                .build();
        cultivationEventService.save(meta);

        String outboxJson = CanonicalJsonUtil.toCanonicalJson(
                Map.of(
                        "eventHash", hash,
                        "prevHash", prevHash,
                        "payload", CanonicalJsonUtil.sortMap(payload)
                )
        );
        OutboxEvent outbox = OutboxEvent.builder()
                .batchIdHash(batchIdHash)
                .seq(seq)
                .targetChain(target)
                .payload(outboxJson)
                .status(OutboxEvent.OutboxStatus.PENDING)
                .retryCount(0)
                .build();
        outboxEventService.persist(outbox);
    }

    private String resolvePrevHash(Long batchId) {
        if (batchId == null) {
            return GENESIS_PREV_HASH;
        }
        return cultivationEventService.findTopByBatchIdOrderBySeqDesc(batchId)
                .map(CultivationEvent::getEventData)
                .map(CanonicalJsonUtil::hashJson)
                .orElse(GENESIS_PREV_HASH);
    }

    private long parseOccurredAt(String raw, long defaultNow) {
        if (raw == null || raw.isBlank()) {
            return defaultNow;
        }
        try {
            return OffsetDateTime.parse(raw).toInstant().toEpochMilli();
        } catch (DateTimeParseException e) {
            throw new UnprocessableEntityException(ErrorCode.EVENT_SCHEMA_INVALID, List.of("occurredAt không hợp lệ"));
        }
    }

    private BatchAssignment findRecorderAssignment(CultivationEvent event) {
        if (event.getBatch() == null || event.getRecordedBy() == null) {
            return null;
        }
        return batchService.findAssignments(event.getBatch().getId()).stream()
                .filter(a -> a.getAssignee() != null && a.getAssignee().getId().equals(event.getRecordedBy().getId()))
                .findFirst().orElse(null);
    }

    @SuppressWarnings("unchecked")
    private EventResponse toResponse(CultivationEvent event) {
        Map<String, Object> payload = parsePayload(event.getEventData());
        Map<String, Object> data = payload.get("data") instanceof Map
                ? (Map<String, Object>) payload.get("data")
                : new LinkedHashMap<>();
        BatchAssignment assignment = findRecorderAssignment(event);
        User assigner = assignment == null ? null : assignment.getAssigner();
        return EventResponse.builder()
                .id(event.getId())
                .batchId(event.getBatch() == null ? null : event.getBatch().getId())
                .seq(event.getSeq())
                .eventType(event.getEventType() == null ? null : event.getEventType().name())
                .status(event.getStatus() == null ? null : event.getStatus().name())
                .reviewStatus(event.getReviewStatus() == null ? null : event.getReviewStatus().name())
                .data(data)
                .notes(event.getNotes())
                .eventHash(CanonicalJsonUtil.hashJson(event.getEventData()))
                .prevHash(event.getPrevHash())
                .merkleProof(event.getMerkleProof())
                .recordedById(event.getRecordedBy() == null ? null : event.getRecordedBy().getId())
                .recordedByName(event.getRecordedBy() == null ? null : event.getRecordedBy().getFullName())
                .recordedAt(event.getRecordedAt())
                .reviewedById(event.getReviewedBy() == null ? null : event.getReviewedBy().getId())
                .reviewedAt(event.getReviewedAt())
                .amendsEventId(event.getAmendsEvent() == null ? null : event.getAmendsEvent().getId())
                .amendReason(event.getAmendReason() == null ? null : event.getAmendReason().name())
                .batchCode(event.getBatch() == null ? null : event.getBatch().getBatchCode())
                .greenhouseId(event.getBatch() == null || event.getBatch().getGreenhouse() == null ? null : event.getBatch().getGreenhouse().getId())
                .greenhouseName(event.getBatch() == null || event.getBatch().getGreenhouse() == null ? null : event.getBatch().getGreenhouse().getName())
                .pendingApproverId(event.getPendingApprover() == null ? null : event.getPendingApprover().getId())
                .assignerId(assigner == null ? null : assigner.getId())
                .assignerActive(assigner == null ? null : assigner.isActive())
                .build();
    }

    private Map<String, Object> parsePayload(String payload) {
        if (payload == null || payload.isBlank()) {
            return new LinkedHashMap<>();
        }
        try {
            return MAPPER.readValue(payload, new TypeReference<Map<String, Object>>() {
            });
        } catch (Exception e) {
            return new LinkedHashMap<>();
        }
    }

    private void validateOrdering(EventType type, Map<String, Object> data, Batch batch, long occurredAt) {
        if (type == EventType.POLLINATION && batch.getStartDate() != null) {
            if (occurredAt < batch.getStartDate()) {
                throw new UnprocessableEntityException(ErrorCode.EVENT_ORDER_INVALID, List.of("Thụ phấn phải sau khi xuống giống"));
            }
        }
        if (type == EventType.POLLINATION_ISOLATION && data != null) {
            Object raw = data.get("isolationDays");
            if (raw instanceof Number number && number.intValue() < DEFAULT_MIN_ISOLATION_DAYS) {
                throw new UnprocessableEntityException(ErrorCode.EVENT_ORDER_INVALID,
                        List.of("Số ngày cách li nhỏ hơn tối thiểu " + DEFAULT_MIN_ISOLATION_DAYS));
            }
        }
    }

    private UserSecurityDetailsPrincipal requirePrincipal() {
        UserSecurityDetailsPrincipal principal = currentUser.get();
        if (principal == null || principal.getId() == null) {
            throw new PermissionDeniedException(ErrorCode.PERMISSION_DENIED);
        }
        return principal;
    }

    private void requireAssigned(UserSecurityDetailsPrincipal principal, Long batchId) {
        if (principal.hasRole(RoleEnum.FARMER.name()) && !principal.hasRole(RoleEnum.ENGINEER.name())
                && !Boolean.TRUE.equals(batchService.isAssigned(batchId, principal.getId()))) {
            throw new PermissionDeniedException(ErrorCode.BATCH_NOT_ASSIGNED);
        }
    }
}
