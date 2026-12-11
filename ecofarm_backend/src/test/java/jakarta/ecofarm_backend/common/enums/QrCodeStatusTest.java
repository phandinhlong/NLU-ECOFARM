package jakarta.ecofarm_backend.common.enums;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QrCodeStatusTest {

    @Test
    void legalTransitionsFollowMatrix() {
        assertTrue(QrCodeStatus.GENERATED.canFire(QrCodeEvent.PRINT));
        assertEquals(QrCodeStatus.PRINTED, QrCodeStatus.GENERATED.fire(QrCodeEvent.PRINT));
        assertTrue(QrCodeStatus.PRINTED.canFire(QrCodeEvent.SUPERSEDE));
        assertEquals(QrCodeStatus.SUPERSEDED, QrCodeStatus.PRINTED.fire(QrCodeEvent.SUPERSEDE));
    }

    @Test
    void canFireRejectsEventsOutsideMatrix() {
        assertFalse(QrCodeStatus.GENERATED.canFire(QrCodeEvent.SUPERSEDE));
        assertFalse(QrCodeStatus.PRINTED.canFire(QrCodeEvent.PRINT));
        for (QrCodeEvent event : QrCodeEvent.values()) {
            assertFalse(QrCodeStatus.SUPERSEDED.canFire(event));
        }
    }

    @Test
    void invalidTransitionThrows() {
        assertThrows(IllegalStateException.class,
                () -> QrCodeStatus.GENERATED.fire(QrCodeEvent.SUPERSEDE));
        assertThrows(IllegalStateException.class,
                () -> QrCodeStatus.SUPERSEDED.fire(QrCodeEvent.PRINT));
    }
}
