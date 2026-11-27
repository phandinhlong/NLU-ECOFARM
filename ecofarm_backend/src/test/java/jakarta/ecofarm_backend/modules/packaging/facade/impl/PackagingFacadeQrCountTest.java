package jakarta.ecofarm_backend.modules.packaging.facade.impl;

import jakarta.ecofarm_backend.common.enums.ErrorCode;
import jakarta.ecofarm_backend.common.exception.ConflictException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Guard chỉ chặn khi số tem đã sinh vượt quá số trái; tem thiếu được sinh bù
 * để bảo đảm mỗi trái có đúng một mã QR.
 */
class PackagingFacadeQrCountTest {

    @Test
    void missingCodesAreAllowedAndBackfilled() {
        assertDoesNotThrow(() -> PackagingFacadeImpl.requireNoExtraQrCodes(0, 5));
        assertDoesNotThrow(() -> PackagingFacadeImpl.requireNoExtraQrCodes(1, 3));
        assertDoesNotThrow(() -> PackagingFacadeImpl.requireNoExtraQrCodes(0, 0));
    }

    @Test
    void matchingCountIsAllowed() {
        assertDoesNotThrow(() -> PackagingFacadeImpl.requireNoExtraQrCodes(5, 5));
        assertDoesNotThrow(() -> PackagingFacadeImpl.requireNoExtraQrCodes(1, 1));
    }

    @Test
    void extraCodesAreRejected() {
        ConflictException error = assertThrows(ConflictException.class,
                () -> PackagingFacadeImpl.requireNoExtraQrCodes(6, 5));

        assertEquals(ErrorCode.QR_COUNT_MISMATCH.getCode(), error.getCode());
        assertEquals(1, error.getErrors().size());
    }
}
