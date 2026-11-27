package jakarta.ecofarm_backend.common.enums;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AnchorStatusTest {

    @Test
    void legalTransitions() {
        assertEquals(AnchorStatus.SUBMITTED, AnchorStatus.PENDING.fire(AnchorEvent.SUBMIT));
        assertEquals(AnchorStatus.FAILED, AnchorStatus.PENDING.fire(AnchorEvent.FAIL));
        assertEquals(AnchorStatus.CONFIRMED, AnchorStatus.SUBMITTED.fire(AnchorEvent.CONFIRM));
        assertEquals(AnchorStatus.FAILED, AnchorStatus.SUBMITTED.fire(AnchorEvent.FAIL));
        assertEquals(AnchorStatus.PENDING, AnchorStatus.FAILED.fire(AnchorEvent.RETRY));
    }

    @Test
    void canFireMatchesTransitionTable() {
        assertTrue(AnchorStatus.PENDING.canFire(AnchorEvent.SUBMIT));
        assertTrue(AnchorStatus.CONFIRMED.canFire(AnchorEvent.CONFIRM) == false);
        assertFalse(AnchorStatus.CONFIRMED.canFire(AnchorEvent.RETRY));
        assertFalse(AnchorStatus.FAILED.canFire(AnchorEvent.CONFIRM));
    }

    @Test
    void illegalTransitionThrows() {
        assertThrows(IllegalStateException.class, () -> AnchorStatus.CONFIRMED.fire(AnchorEvent.RETRY));
        assertThrows(IllegalStateException.class, () -> AnchorStatus.PENDING.fire(AnchorEvent.CONFIRM));
    }

    @Test
    void fromStringParsesCaseInsensitively() {
        assertEquals(AnchorStatus.PENDING, AnchorStatus.fromString("pending"));
        assertEquals(AnchorStatus.CONFIRMED, AnchorStatus.fromString("  Confirmed "));
        assertEquals(AnchorStatus.FAILED, AnchorStatus.fromString("FAILED"));
    }

    @Test
    void documentsCurrentFromStringFailOpen() {
        // KNOWN BUG: null/blank/unknown input silently maps to CONFIRMED, so a
        // missing/corrupt anchor status is treated as finalized and non-retryable
        // (common/enums/AnchorStatus.java:51-60).
        assertEquals(AnchorStatus.CONFIRMED, AnchorStatus.fromString(null));
        assertEquals(AnchorStatus.CONFIRMED, AnchorStatus.fromString(""));
        assertEquals(AnchorStatus.CONFIRMED, AnchorStatus.fromString("   "));
        assertEquals(AnchorStatus.CONFIRMED, AnchorStatus.fromString("NOT_A_STATUS"));
    }

    @Test
    void terminalStatusesMapToBatchEvents() {
        assertEquals(BatchEvent.ANCHOR_CONFIRMED, AnchorStatus.CONFIRMED.toBatchEvent());
        assertEquals(BatchEvent.ANCHOR_FAILED, AnchorStatus.FAILED.toBatchEvent());
        assertNull(AnchorStatus.PENDING.toBatchEvent());
        assertNull(AnchorStatus.SUBMITTED.toBatchEvent());
    }

    @Test
    void toBatchStatusAlwaysStartsFromAnchoring() {
        assertEquals(BatchStatus.ACTIVE, AnchorStatus.CONFIRMED.toBatchStatus());
        assertEquals(BatchStatus.ANCHOR_FAILED, AnchorStatus.FAILED.toBatchStatus());
        assertEquals(BatchStatus.ANCHORING, AnchorStatus.PENDING.toBatchStatus());
        assertEquals(BatchStatus.ANCHORING, AnchorStatus.SUBMITTED.toBatchStatus());
    }
}
