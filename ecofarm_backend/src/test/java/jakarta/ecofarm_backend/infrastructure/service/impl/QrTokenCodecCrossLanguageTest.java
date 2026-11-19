package jakarta.ecofarm_backend.infrastructure.service.impl;

import jakarta.ecofarm_backend.infrastructure.service.QrTokenCodec;
import org.junit.jupiter.api.Test;

import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Fixture dùng chung với app Flutter (xem
 * {@code qr_code_blockchain/test/cross_language_fixture_test.dart}).
 *
 * <p>Seed là RFC 8032 TEST 1, không phải khoá thật của hệ thống. Nếu test này
 * đổi giá trị, phải cập nhật fixture phía Dart tương ứng.</p>
 */
class QrTokenCodecCrossLanguageTest {

    private static final String KID = "qr-fixture-01";
    private static final String CODE = "7fK2mQ9xLp4TzR8sVn1BcY6d";
    private static final String BATCH = "BATCH-2026-001";
    private static final String ROOT =
            "0x9f2c7a1b3d4e5f60718293a4b5c6d7e8f90123456789abcdef0123456789abcd";
    private static final long IAT = 1700000000L;

    private static final String SEED_HEX =
            "9d61b19deffd5a60ba844af492ec2cc44449c5697b326919703bac031cae7f60";
    private static final String PUBLIC_KEY_HEX =
            "d75a980182b10ab7d54bfed3c964073a0ee172f3daa62325af021a68f707511a";

    private static final String EXPECTED_PAYLOAD =
            "EF1|1|qr-fixture-01|7fK2mQ9xLp4TzR8sVn1BcY6d|BATCH-2026-001|42|"
                    + "nyx6Gz1OX2BxgpOktcbX6PkBI0VniavN7wEjRWeJq80|1700000000";

    private static final String EXPECTED_SIGNATURE =
            "dDd1UfcUo_pAgiQQ0zIBnX_vI5JPTAJ3_UOAEhMmtB6rciKDpRhpSgdL4mmMkEtIcrRm49sS2QBWS16nP63iCQ";

    private static final String EXPECTED_PUBLIC_KEY =
            "11qYAYKxCrfVS_7TyWQHOg7hcvPapiMlrwIaaPcHURo";

    @Test
    void javaPayloadAndSignatureMatchTheDartFixture() throws Exception {
        QrTokenCodec codec = new QrTokenCodecImpl();
        PrivateKey privateKey = loadPrivateKey();
        PublicKey publicKey = loadPublicKey();

        String payload = codec.buildPayload(KID, CODE, BATCH, 42, ROOT, IAT);
        byte[] signature = codec.sign(privateKey, payload);

        assertEquals(EXPECTED_PAYLOAD, payload);
        assertEquals(EXPECTED_SIGNATURE, codec.base64Url(signature));
        assertEquals(EXPECTED_PUBLIC_KEY,
                codec.base64Url(HexFormat.of().parseHex(PUBLIC_KEY_HEX)));
        assertTrue(codec.verify(publicKey, payload, signature));

        QrTokenCodec.ParsedQr parsed = codec.parse(payload);
        assertEquals(KID, parsed.kid());
        assertEquals(ROOT, parsed.rootHex());
        assertEquals(IAT, parsed.iat());
    }

    private PrivateKey loadPrivateKey() throws Exception {
        byte[] seed = HexFormat.of().parseHex(SEED_HEX);
        byte[] prefix = HexFormat.of().parseHex("302e020100300506032b657004220420");
        byte[] pkcs8 = new byte[prefix.length + seed.length];
        System.arraycopy(prefix, 0, pkcs8, 0, prefix.length);
        System.arraycopy(seed, 0, pkcs8, prefix.length, seed.length);
        return KeyFactory.getInstance("Ed25519")
                .generatePrivate(new PKCS8EncodedKeySpec(pkcs8));
    }

    private PublicKey loadPublicKey() throws Exception {
        byte[] raw = HexFormat.of().parseHex(PUBLIC_KEY_HEX);
        byte[] prefix = HexFormat.of().parseHex("302a300506032b6570032100");
        byte[] spki = new byte[prefix.length + raw.length];
        System.arraycopy(prefix, 0, spki, 0, prefix.length);
        System.arraycopy(raw, 0, spki, prefix.length, raw.length);
        return KeyFactory.getInstance("Ed25519")
                .generatePublic(new X509EncodedKeySpec(spki));
    }
}
