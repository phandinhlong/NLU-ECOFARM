package jakarta.ecofarm_backend.common.enums;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class AllowedMimeTypeTest {

    @Test
    void fromMimeTypeHandlesParametersAndCase() {
        assertEquals(AllowedMimeType.JPEG, AllowedMimeType.fromMimeType("image/jpeg"));
        assertEquals(AllowedMimeType.PNG, AllowedMimeType.fromMimeType(" IMAGE/PNG "));
        assertEquals(AllowedMimeType.WEBP, AllowedMimeType.fromMimeType("image/webp; charset=binary"));
        assertEquals(AllowedMimeType.PDF, AllowedMimeType.fromMimeType("application/pdf"));
    }

    @Test
    void unsupportedMimeTypesReturnNull() {
        assertNull(AllowedMimeType.fromMimeType(null));
        assertNull(AllowedMimeType.fromMimeType(""));
        assertNull(AllowedMimeType.fromMimeType("text/plain"));
        assertNull(AllowedMimeType.fromMimeType("image/gif"));
    }

    @Test
    void magicBytesMatchEachType() {
        assertTrue(AllowedMimeType.JPEG.matchesMagic(new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF}));
        assertTrue(AllowedMimeType.PNG.matchesMagic(new byte[]{
                (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A}));
        assertTrue(AllowedMimeType.WEBP.matchesMagic("RIFF____WEBP".getBytes(StandardCharsets.US_ASCII)));
        assertTrue(AllowedMimeType.PDF.matchesMagic("%PDF-1.7".getBytes(StandardCharsets.US_ASCII)));
    }

    @Test
    void tooShortOrWrongMagicIsRejected() {
        assertFalse(AllowedMimeType.JPEG.matchesMagic(new byte[]{(byte) 0xFF, (byte) 0xD8}));
        assertFalse(AllowedMimeType.PNG.matchesMagic(new byte[]{(byte) 0x89, 'P', 'N', 'G'}));
        assertFalse(AllowedMimeType.WEBP.matchesMagic("RIFF____JPEG".getBytes(StandardCharsets.US_ASCII)));
        assertFalse(AllowedMimeType.PDF.matchesMagic("%PS".getBytes(StandardCharsets.US_ASCII)));
        assertFalse(AllowedMimeType.JPEG.matchesMagic(new byte[0]));
    }

    @Test
    void mimeTypeGetterIsExposed() {
        assertEquals("image/jpeg", AllowedMimeType.JPEG.getMimeType());
        assertEquals("image/png", AllowedMimeType.PNG.getMimeType());
        assertEquals("image/webp", AllowedMimeType.WEBP.getMimeType());
        assertEquals("application/pdf", AllowedMimeType.PDF.getMimeType());
    }
}
