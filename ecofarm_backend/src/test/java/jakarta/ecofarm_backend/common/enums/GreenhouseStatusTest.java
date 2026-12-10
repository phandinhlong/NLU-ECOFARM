package jakarta.ecofarm_backend.common.enums;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class GreenhouseStatusTest {

    @Test
    void fromStringReturnsNullForNullOrBlank() {
        assertNull(GreenhouseStatus.fromString(null));
        assertNull(GreenhouseStatus.fromString(""));
        assertNull(GreenhouseStatus.fromString("   "));
    }

    @Test
    void fromStringParsesCaseInsensitivelyAndTrims() {
        assertEquals(GreenhouseStatus.ACTIVE, GreenhouseStatus.fromString("active"));
        assertEquals(GreenhouseStatus.INACTIVE, GreenhouseStatus.fromString("  InActive  "));
        assertEquals(GreenhouseStatus.MAINTENANCE, GreenhouseStatus.fromString("MAINTENANCE"));
    }

    @Test
    void fromStringReturnsNullForUnknownValue() {
        assertNull(GreenhouseStatus.fromString("NOT_A_STATUS"));
    }
}
