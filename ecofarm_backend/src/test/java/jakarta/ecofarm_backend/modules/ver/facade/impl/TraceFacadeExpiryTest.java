package jakarta.ecofarm_backend.modules.ver.facade.impl;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Test cho logic hết hạn tem QR: expiry được suy từ trường iat đã ký trong token.
 */
class TraceFacadeExpiryTest {

    private static final int SEVEN_DAYS = 7;

    @Test
    void freshlySignedQrIsNotExpired() {
        long iat = 1_700_000_000L;
        assertFalse(TraceFacadeImpl.isQrExpired(iat, iat, SEVEN_DAYS));
        assertFalse(TraceFacadeImpl.isQrExpired(iat, iat + 3600L, SEVEN_DAYS));
    }

    @Test
    void qrExpiresStrictlyAfterSevenDays() {
        long iat = 1_700_000_000L;
        long sevenDaysLater = iat + (long) SEVEN_DAYS * 86400L;

        // Đúng 7 ngày vẫn còn hạn.
        assertFalse(TraceFacadeImpl.isQrExpired(iat, sevenDaysLater, SEVEN_DAYS));
        // Hơn 7 ngày 1 giây thì hết hạn.
        assertTrue(TraceFacadeImpl.isQrExpired(iat, sevenDaysLater + 1L, SEVEN_DAYS));
    }

    @Test
    void zeroExpiryDaysMeansImmediatelyExpired() {
        long iat = 1_700_000_000L;
        assertTrue(TraceFacadeImpl.isQrExpired(iat, iat + 1L, 0));
        assertFalse(TraceFacadeImpl.isQrExpired(iat, iat, 0));
    }

    @Test
    void largeDayCountDoesNotOverflowInt() {
        long iat = 1_700_000_000L;
        // expiryDays lớn mà phép nhân vẫn dùng long → không tràn.
        assertFalse(TraceFacadeImpl.isQrExpired(iat, iat + 1_000_000L, 1_000));
    }
}
