package jakarta.ecofarm_backend.common.dto.response;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.ecofarm_backend.common.enums.AnchorStatus;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Anchor;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AnchorResponseJsonTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void jsonPropertyNamesMatchAnchorEntity() {
        Anchor anchor = Anchor.builder()
                .id(1L)
                .version(2L)
                .isActive(true)
                .createdAt(1_000L)
                .updatedAt(2_000L)
                .chainId(1337)
                .contractAddress("0xcontract")
                .txHash("0xtx")
                .blockNumber(120L)
                .confirmations(12)
                .status(AnchorStatus.CONFIRMED)
                .anchoredAt(3_000L)
                .explorerUrl("https://explorer.example/tx/0xtx")
                .build();
        AnchorResponse response = new AnchorResponse(
                1L, 2L, true, 1_000L, 2_000L, 1337, "0xcontract", "0xtx", 120L, 12,
                AnchorStatus.CONFIRMED.name(), 3_000L, "https://explorer.example/tx/0xtx");

        Set<String> entityProperties = propertyNames(mapper.valueToTree(anchor));
        Set<String> responseProperties = propertyNames(mapper.valueToTree(response));
        System.out.println("Anchor JSON properties: " + entityProperties);

        assertEquals(Set.of(
                "active", "anchoredAt", "blockNumber", "chainId", "confirmations", "contractAddress",
                "createdAt", "explorerUrl", "id", "status", "txHash", "updatedAt", "version"),
                entityProperties);
        assertEquals(entityProperties, responseProperties);
    }

    private static Set<String> propertyNames(JsonNode json) {
        Set<String> names = new TreeSet<>();
        json.fieldNames().forEachRemaining(names::add);
        return names;
    }
}
