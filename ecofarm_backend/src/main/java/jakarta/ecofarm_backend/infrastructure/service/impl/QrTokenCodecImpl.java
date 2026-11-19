package jakarta.ecofarm_backend.infrastructure.service.impl;

import jakarta.ecofarm_backend.infrastructure.service.QrTokenCodec;
import jakarta.enterprise.context.ApplicationScoped;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.util.Base64;
import java.util.HexFormat;
import java.util.regex.Pattern;

/**
 * Canonical QR token v1: {@code EF1|1|{kid}|{code}|{batchCode}|{serial}|{root_b64url}|{iat}}.
 * <p>
 * The Ed25519 signature is computed over the exact UTF-8 bytes of the payload string.
 * This class is deliberately free of CDI/JPA state so it can be unit-tested in isolation.
 */
@ApplicationScoped
public class QrTokenCodecImpl implements QrTokenCodec {

    private static final Pattern KID = Pattern.compile("^[a-z0-9-]{1,32}$");
    private static final Pattern CODE = Pattern.compile("^[0-9A-Za-z]{24}$");
    /**
     * Batch codes are generated as {@code DL-<greenhouse>-yyyyMMdd[-n]}. The
     * greenhouse code is limited to 32 chars, so a real batch code can exceed
     * 32 chars. The only structural requirement for the payload is that the
     * field cannot contain the {@code |} separator or control characters;
     * the signature still binds the exact UTF-8 bytes.
     */
    private static final Pattern BATCH_CODE =
            Pattern.compile("^[^|\\x00-\\x1F\\x7F]{1,64}$");

    private static final Base64.Encoder B64_ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder B64_DECODER = Base64.getUrlDecoder();
    private static final HexFormat HEX = HexFormat.of();

    @Override
    public String buildPayload(String kid, String code, String batchCode, int serial,
                               String rootHex, long iatSeconds) {
        requireMatch(KID, kid, "kid");
        requireMatch(CODE, code, "code");
        requireMatch(BATCH_CODE, batchCode, "batchCode");
        if (serial < 1) {
            throw new IllegalArgumentException("serial must be >= 1");
        }
        if (iatSeconds <= 0) {
            throw new IllegalArgumentException("iat must be a positive epoch second");
        }
        String rootB64 = hexToBase64Url(rootHex);
        return String.join("|", PREFIX, VERSION, kid, code, batchCode,
                String.valueOf(serial), rootB64, String.valueOf(iatSeconds));
    }

    @Override
    public ParsedQr parse(String payload) {
        if (payload == null || payload.isBlank()) {
            throw new IllegalArgumentException("payload is blank");
        }
        String[] fields = payload.split("\\|", -1);
        if (fields.length != 8) {
            throw new IllegalArgumentException("payload must have exactly 8 fields");
        }
        if (!PREFIX.equals(fields[0]) || !VERSION.equals(fields[1])) {
            throw new IllegalArgumentException("unsupported QR token version");
        }
        String kid = fields[2];
        String code = fields[3];
        String batchCode = fields[4];
        requireMatch(KID, kid, "kid");
        requireMatch(CODE, code, "code");
        requireMatch(BATCH_CODE, batchCode, "batchCode");

        int serial;
        long iat;
        try {
            serial = Integer.parseInt(fields[5]);
            iat = Long.parseLong(fields[7]);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("serial/iat must be numeric", e);
        }
        if (serial < 1 || iat <= 0) {
            throw new IllegalArgumentException("serial/iat must be positive");
        }
        String rootHex = base64UrlToHex(fields[6]);
        return new ParsedQr(kid, code, batchCode, serial, rootHex, iat);
    }

    @Override
    public byte[] sign(PrivateKey key, String payload) {
        try {
            Signature signer = Signature.getInstance(ALGORITHM);
            signer.initSign(key);
            signer.update(payload.getBytes(StandardCharsets.UTF_8));
            return signer.sign();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Cannot sign QR payload with Ed25519", e);
        }
    }

    @Override
    public boolean verify(PublicKey key, String payload, byte[] signature) {
        if (key == null || payload == null || signature == null) {
            return false;
        }
        try {
            Signature verifier = Signature.getInstance(ALGORITHM);
            verifier.initVerify(key);
            verifier.update(payload.getBytes(StandardCharsets.UTF_8));
            return verifier.verify(signature);
        } catch (GeneralSecurityException e) {
            return false;
        }
    }

    @Override
    public String base64Url(byte[] bytes) {
        return B64_ENCODER.encodeToString(bytes);
    }

    @Override
    public byte[] base64UrlDecode(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("base64url value is blank");
        }
        try {
            return B64_DECODER.decode(value);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("invalid base64url value", e);
        }
    }

    @Override
    public String hexToBase64Url(String hex) {
        return base64Url(hexToBytes(hex));
    }

    @Override
    public String base64UrlToHex(String value) {
        byte[] bytes = base64UrlDecode(value);
        if (bytes.length != 32) {
            throw new IllegalArgumentException("Merkle root must be exactly 32 bytes");
        }
        return "0x" + HEX.formatHex(bytes);
    }

    @Override
    public byte[] hexToBytes(String hex) {
        if (hex == null) {
            throw new IllegalArgumentException("hex value is null");
        }
        String normalized = hex.startsWith("0x") || hex.startsWith("0X")
                ? hex.substring(2)
                : hex;
        if (!normalized.matches("^[0-9a-fA-F]{64}$")) {
            throw new IllegalArgumentException("Merkle root must be 32 bytes of hex");
        }
        return HEX.parseHex(normalized);
    }

    @Override
    public String bytesToHex(byte[] bytes) {
        return "0x" + HEX.formatHex(bytes);
    }

    private void requireMatch(Pattern pattern, String value, String field) {
        if (value == null || !pattern.matcher(value).matches()) {
            throw new IllegalArgumentException(field + " has invalid format: " + value);
        }
    }
}
