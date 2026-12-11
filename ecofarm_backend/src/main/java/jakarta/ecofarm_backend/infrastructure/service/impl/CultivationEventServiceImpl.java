package jakarta.ecofarm_backend.infrastructure.service.impl;

import jakarta.ecofarm_backend.common.dto.request.EventPageCriteria;
import jakarta.ecofarm_backend.common.enums.EventReviewStatus;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.CultivationEvent;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.CultivationEventRepository;
import jakarta.ecofarm_backend.infrastructure.service.CultivationEventService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class CultivationEventServiceImpl implements CultivationEventService {

    private static final String GENESIS_PREV_HASH = "0x" + "0".repeat(64);

    @Inject
    private CultivationEventRepository cultivationEventRepository;

    @Override
    public List<CultivationEvent> findByBatchIdOrderBySeqAsc(Long batchId) {
        return cultivationEventRepository.findByBatchIdOrderBySeqAsc(batchId);
    }

    @Override
    public List<CultivationEvent> findUnanchoredByBatchIdOrderBySeqAsc(Long batchId) {
        return this.cultivationEventRepository.findUnanchoredByBatchIdOrderBySeqAsc(batchId);
    }

    @Override
    public List<Long> findBatchIdsWithUnanchoredEvents() {
        return this.cultivationEventRepository.findBatchIdsWithUnanchoredEvents();
    }

    @Override
    public Optional<CultivationEvent> findById(Long id) {
        return cultivationEventRepository.findById(id);
    }

    @Override
    public List<CultivationEvent> findPage(EventPageCriteria criteria) {
        return this.cultivationEventRepository.findPage(criteria);
    }

    @Override
    public List<CultivationEvent> findReviewPage(Long greenhouseId, EventPageCriteria criteria) {
        return this.cultivationEventRepository.findReviewPage(greenhouseId, criteria);
    }

    @Override
    public Long countReviewPage(Long greenhouseId, EventReviewStatus reviewStatus, Long excludeRecordedById) {
        return this.cultivationEventRepository.countReviewPage(greenhouseId, reviewStatus, excludeRecordedById);
    }

    @Override
    public CultivationEvent save(CultivationEvent event) {
        if (event.getId() == null) {
            applyPrevHash(event);
        }
        return this.cultivationEventRepository.save(event);
    }

    /**
     * Hash chain: event mới phải trỏ tới eventHash của event cuối cùng trong batch.
     * Event đầu tiên của batch dùng GENESIS_PREV_HASH (0x000...0).
     */
    private void applyPrevHash(CultivationEvent event) {
        if (event.getBatch() == null || event.getBatch().getId() == null) {
            event.setPrevHash(GENESIS_PREV_HASH);
            return;
        }
        CultivationEvent lastEvent = this.cultivationEventRepository
                .findTopByBatchIdOrderBySeqDesc(event.getBatch().getId())
                .orElse(null);
        event.setPrevHash(lastEvent != null && lastEvent.getEventHash() != null
                ? lastEvent.getEventHash()
                : GENESIS_PREV_HASH);
    }

    @Override
    public Optional<CultivationEvent> findByClientEventId(String clientEventId) {
        return this.cultivationEventRepository.findByClientEventId(clientEventId);
    }
}
