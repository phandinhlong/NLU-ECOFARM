package jakarta.ecofarm_backend.common.enums;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BatchStatusTest {

    @Test
    void fullHappyPath() {
        assertEquals(BatchStatus.GROWING, BatchStatus.DRAFT.fire(BatchEvent.START_GROWING));
        assertEquals(BatchStatus.QC_PASSED, BatchStatus.GROWING.fire(BatchEvent.PASS_QC));
        assertEquals(BatchStatus.HARVESTED, BatchStatus.QC_PASSED.fire(BatchEvent.HARVEST));
        assertEquals(BatchStatus.ANCHORING, BatchStatus.HARVESTED.fire(BatchEvent.START_ANCHORING));
        assertEquals(BatchStatus.ACTIVE, BatchStatus.ANCHORING.fire(BatchEvent.ANCHOR_CONFIRMED));
        assertEquals(BatchStatus.SHIPPED, BatchStatus.ACTIVE.fire(BatchEvent.SHIP));
        assertEquals(BatchStatus.RECALLED, BatchStatus.SHIPPED.fire(BatchEvent.RECALL));
    }

    @Test
    void failureAndRetryBranches() {
        assertEquals(BatchStatus.REJECTED, BatchStatus.GROWING.fire(BatchEvent.REJECT));
        assertEquals(BatchStatus.REJECTED, BatchStatus.QC_PASSED.fire(BatchEvent.REJECT));
        assertEquals(BatchStatus.REJECTED, BatchStatus.HARVESTED.fire(BatchEvent.REJECT));
        assertEquals(BatchStatus.ANCHOR_FAILED, BatchStatus.ANCHORING.fire(BatchEvent.ANCHOR_FAILED));
        assertEquals(BatchStatus.ANCHORING, BatchStatus.ANCHOR_FAILED.fire(BatchEvent.RETRY_ANCHORING));
        assertEquals(BatchStatus.RECALLED, BatchStatus.ACTIVE.fire(BatchEvent.RECALL));
    }

    @Test
    void cancelShipmentReturnsToActive() {
        assertTrue(BatchStatus.SHIPPED.canFire(BatchEvent.CANCEL_SHIPMENT));
        assertEquals(BatchStatus.ACTIVE, BatchStatus.SHIPPED.fire(BatchEvent.CANCEL_SHIPMENT));
        assertFalse(BatchStatus.ACTIVE.canFire(BatchEvent.CANCEL_SHIPMENT));
        assertThrows(IllegalStateException.class,
                () -> BatchStatus.ACTIVE.fire(BatchEvent.CANCEL_SHIPMENT));
    }

    @Test
    void terminalStatesHaveNoTransitions() {
        for (BatchEvent event : BatchEvent.values()) {
            assertFalse(BatchStatus.REJECTED.canFire(event));
            assertFalse(BatchStatus.RECALLED.canFire(event));
        }
        assertEquals(0, BatchEvent.values().length > 0 ? terminalOutgoing() : 0);
    }

    private int terminalOutgoing() {
        int count = 0;
        for (BatchEvent event : BatchEvent.values()) {
            if (BatchStatus.REJECTED.canFire(event) || BatchStatus.RECALLED.canFire(event)) {
                count++;
            }
        }
        return count;
    }

    @Test
    void invalidFireThrows() {
        assertThrows(IllegalStateException.class, () -> BatchStatus.DRAFT.fire(BatchEvent.HARVEST));
        assertThrows(IllegalStateException.class, () -> BatchStatus.ACTIVE.fire(BatchEvent.START_GROWING));
    }

    @Test
    void onlyPostHarvestStatusesAreLocked() {
        assertFalse(BatchStatus.DRAFT.isLocked());
        assertFalse(BatchStatus.GROWING.isLocked());
        assertFalse(BatchStatus.QC_PASSED.isLocked());
        assertFalse(BatchStatus.HARVESTED.isLocked());
        assertFalse(BatchStatus.REJECTED.isLocked());
        assertTrue(BatchStatus.ANCHORING.isLocked());
        assertTrue(BatchStatus.ANCHOR_FAILED.isLocked());
        assertTrue(BatchStatus.ACTIVE.isLocked());
        assertTrue(BatchStatus.SHIPPED.isLocked());
        assertTrue(BatchStatus.RECALLED.isLocked());
    }
}
