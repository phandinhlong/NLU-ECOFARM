package jakarta.ecofarm_backend.common.enums;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QcRecordStatusTest {

    @Test
    void pendingReviewCanBeApprovedOrRejected() {
        assertTrue(QcRecordStatus.PENDING_REVIEW.canFire(QcEvent.APPROVE));
        assertTrue(QcRecordStatus.PENDING_REVIEW.canFire(QcEvent.REJECT));
        assertEquals(QcRecordStatus.QC_PASSED, QcRecordStatus.PENDING_REVIEW.fire(QcEvent.APPROVE));
        assertEquals(QcRecordStatus.REJECTED, QcRecordStatus.PENDING_REVIEW.fire(QcEvent.REJECT));
    }

    @Test
    void resolvedStatusesRejectEveryEvent() {
        for (QcRecordStatus status : new QcRecordStatus[]{
                QcRecordStatus.QC_PASSED, QcRecordStatus.REJECTED,
                QcRecordStatus.FAILED, QcRecordStatus.SUPERSEDED}) {
            for (QcEvent event : QcEvent.values()) {
                assertFalse(status.canFire(event), status + " should not accept " + event);
            }
        }
    }

    @Test
    void invalidTransitionThrows() {
        assertThrows(IllegalStateException.class,
                () -> QcRecordStatus.QC_PASSED.fire(QcEvent.APPROVE));
        assertThrows(IllegalStateException.class,
                () -> QcRecordStatus.SUPERSEDED.fire(QcEvent.REJECT));
    }
}
