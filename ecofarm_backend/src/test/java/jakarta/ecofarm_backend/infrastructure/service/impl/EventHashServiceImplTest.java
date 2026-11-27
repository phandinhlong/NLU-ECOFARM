package jakarta.ecofarm_backend.infrastructure.service.impl;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class EventHashServiceImplTest {
    private final EventHashServiceImpl service = new EventHashServiceImpl();

    @Test
    void canonicalJsonSortsKeysRecursively() {
        Map<String, Object> inner = new LinkedHashMap<>();
        inner.put("z", 1);
        inner.put("a", 2);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("b", inner);
        payload.put("a", "x");

        assertEquals("{\"a\":\"x\",\"b\":{\"a\":2,\"z\":1}}", service.canonicalJson(payload));
    }

    @Test
    void nullMapAndNullValuesAreHandled() {
        assertEquals("{}", service.canonicalJson(null));

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("keep", "value");
        payload.put("drop", null);
        assertEquals("{\"keep\":\"value\"}", service.canonicalJson(payload));
    }

    @Test
    void listsKeepInsertionOrder() {
        Map<String, Object> payload = Map.of("items", List.of("b", "a", "c"));
        assertEquals("{\"items\":[\"b\",\"a\",\"c\"]}", service.canonicalJson(payload));
    }

    @Test
    void hashIsSha256OfCanonicalJson() {
        Map<String, Object> payload = Map.of("b", 2, "a", 1);
        String hash = service.hash(payload);
        assertTrue(hash.startsWith("0x"));
        assertEquals(66, hash.length());
        assertEquals(hash, service.hash(new LinkedHashMap<>(Map.of("a", 1, "b", 2))));
        assertEquals(hash, service.hash(Map.of("a", 1, "b", 2)));
    }

    @Test
    void nullAndEmptyPayloadsHashTheSame() {
        assertEquals(service.hash(null), service.hash(Map.of()));
    }
}
