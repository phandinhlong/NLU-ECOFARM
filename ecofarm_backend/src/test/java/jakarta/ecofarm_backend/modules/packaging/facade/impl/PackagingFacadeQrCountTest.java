package jakarta.ecofarm_backend.modules.packaging.facade.impl;

import jakarta.ecofarm_backend.common.enums.ErrorCode;
import jakarta.ecofarm_backend.common.exception.ConflictException;
import jakarta.ecofarm_backend.infrastructure.service.impl.PackagingServiceImpl;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PackagingFacadeQrCountTest {

    @Test
    void missingCodesAreAllowedAndBackfilled() {
        assertDoesNotThrow(() -> PackagingServiceImpl.requireNoExtraQrCodes(0, 5));
        assertDoesNotThrow(() -> PackagingServiceImpl.requireNoExtraQrCodes(1, 3));
        assertDoesNotThrow(() -> PackagingServiceImpl.requireNoExtraQrCodes(0, 0));
    }

    @Test
    void matchingCountIsAllowed() {
        assertDoesNotThrow(() -> PackagingServiceImpl.requireNoExtraQrCodes(5, 5));
        assertDoesNotThrow(() -> PackagingServiceImpl.requireNoExtraQrCodes(1, 1));
    }

    @Test
    void extraCodesAreRejected() {
        ConflictException error = assertThrows(ConflictException.class,
                () -> PackagingServiceImpl.requireNoExtraQrCodes(6, 5));

        assertEquals(ErrorCode.QR_COUNT_MISMATCH.getCode(), error.getCode());
        assertEquals(1, error.getErrors().size());
    }
}
