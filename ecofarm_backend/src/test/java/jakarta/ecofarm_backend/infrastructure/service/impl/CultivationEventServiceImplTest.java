package jakarta.ecofarm_backend.infrastructure.service.impl;

import jakarta.ecofarm_backend.common.enums.EventChainStatus;
import jakarta.ecofarm_backend.common.enums.EventReviewStatus;
import jakarta.ecofarm_backend.common.enums.EventType;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Batch;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.CultivationEvent;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.User;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.CultivationEventRepository;
import jakarta.ecofarm_backend.common.util.CanonicalJsonUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static jakarta.ecofarm_backend.support.TestDoubles.inject;
import static jakarta.ecofarm_backend.support.TestDoubles.proxy;
import static org.junit.jupiter.api.Assertions.*;

class CultivationEventServiceImplTest {

    private CultivationEventServiceImpl service;
    private Batch batch;
    private User user;
    private AtomicInteger findTopCallCount;

    @BeforeEach
    void setUp() {
        service = new CultivationEventServiceImpl();
        findTopCallCount = new AtomicInteger(0);

        user = User.builder().id(1L).build();
        batch = Batch.builder().id(10L).build();

        CultivationEventRepository repository = proxy(CultivationEventRepository.class, (p, m, args) -> switch (m.getName()) {
            case "findTopByBatchIdOrderBySeqDesc" -> {
                findTopCallCount.incrementAndGet();
                yield Optional.empty();
            }
            case "save" -> args[0];
            default -> null;
        });
        inject(service, "cultivationEventRepository", repository);
    }

    @Test
    void save_setsPrevHashToGenesisForFirstEvent() {
        CultivationEvent event = newEvent(1, "0xaaa");

        CultivationEvent saved = service.save(event);

        assertEquals("0x" + "0".repeat(64), saved.getPrevHash());
        assertEquals(1, findTopCallCount.get());
    }

    @Test
    void save_setsPrevHashToLastEventHash() {
        CultivationEvent first = newEvent(1, "0xaaa");
        CultivationEvent second = newEvent(2, "0xbbb");
        second.setPrevHash("0xmanual"); // should be overwritten

        // Return first event as the last event for batch
        inject(service, "cultivationEventRepository", proxy(CultivationEventRepository.class, (p, m, args) -> switch (m.getName()) {
            case "findTopByBatchIdOrderBySeqDesc" -> Optional.of(first);
            case "save" -> args[0];
            default -> null;
        }));

        CultivationEvent saved = service.save(second);

        assertEquals("0xaaa", saved.getPrevHash());
    }

    @Test
    void canonicalJsonProducesSameOutputForSameInput() {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("z", 1);
        payload.put("a", "x");
        Map<String, Object> nested = new LinkedHashMap<>();
        nested.put("c", 3);
        nested.put("b", 2);
        payload.put("nested", nested);

        String first = CanonicalJsonUtil.toCanonicalJson(payload);
        for (int i = 1; i < 100; i++) {
            String next = CanonicalJsonUtil.toCanonicalJson(payload);
            assertEquals(first, next, "iteration " + i);
        }
    }

    @Test
    void canonicalJsonHashDeterministic() {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("z", 1);
        payload.put("a", "x");

        String first = CanonicalJsonUtil.hash(payload);
        for (int i = 1; i < 100; i++) {
            String next = CanonicalJsonUtil.hash(payload);
            assertEquals(first, next, "iteration " + i);
        }
        assertTrue(first.startsWith("0x"));
        assertEquals(66, first.length());
    }

    private CultivationEvent newEvent(int seq, String eventHash) {
        return CultivationEvent.builder()
                .batch(batch)
                .seq(seq)
                .eventType(EventType.SOWING)
                .payload("{}")
                .eventHash(eventHash)
                .status(EventChainStatus.PENDING)
                .occurredAt(System.currentTimeMillis())
                .reviewStatus(EventReviewStatus.UNREVIEWED)
                .recordedBy(user)
                .recordedAt(System.currentTimeMillis())
                .clientEventId("client-" + seq)
                .build();
    }
}