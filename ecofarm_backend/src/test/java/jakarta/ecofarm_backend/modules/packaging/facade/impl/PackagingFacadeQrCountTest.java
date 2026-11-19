package jakarta.ecofarm_backend.modules.packaging.facade.impl;

import jakarta.ecofarm_backend.common.enums.ErrorCode;
import jakarta.ecofarm_backend.common.exception.ConflictException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Test guard đảm bảo số tem QR khớp số trái (unitCount) trước khi xuất tem.
 */
class PackagingFacadeQrCountTest {

    @Test
    void zeroExistingCodesIsAllowedForFirstPrint() {
        assertDoesNotThrow(() -> PackagingFacadeImpl.requireQrCountMatches(0, 5));
        assertDoesNotThrow(() -> PackagingFacadeImpl.requireQrCountMatches(0, 0));
    }

    @Test
    void matchingCountIsAllowed() {
        assertDoesNotThrow(() -> PackagingFacadeImpl.requireQrCountMatches(5, 5));
        assertDoesNotThrow(() -> PackagingFacadeImpl.requireQrCountMatches(1, 1));
    }

    @Test
    void mismatchedCountIsRejected() {
        ConflictException error = assertThrows(ConflictException.class,
                () -> PackagingFacadeImpl.requireQrCountMatches(4, 5));

        assertEquals(ErrorCode.QR_COUNT_MISMATCH.getCode(), error.getCode());
        assertEquals(1, error.getErrors().size());
    }
}
