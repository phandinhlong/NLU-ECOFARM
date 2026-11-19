package jakarta.ecofarm_backend.infrastructure.service.impl;

import jakarta.annotation.PostConstruct;
import jakarta.ecofarm_backend.config.EnvConfig;
import jakarta.ecofarm_backend.infrastructure.service.QrSigningKeyRegistry;
import jakarta.ecofarm_backend.infrastructure.service.QrTokenCodec;
import jakarta.enterprise.context.ApplicationScoped;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Nạp khoá ký QR từ environment/.env.
 *
 * <p>v1 intentionally keeps keys in configuration instead of the database:
 * the private key must never be stored in the application database. Key rotation
 * is done by adding public keys to {@code QR_SIGNING_PUBLIC_KEYS} before switching
 * {@code QR_SIGNING_KID}.</p>
 */
@ApplicationScoped
public class QrSigningKeyRegistryImpl implements QrSigningKeyRegistry {

    private static final Logger log = LogManager.getLogger(QrSigningKeyRegistryImpl.class);

    private String activeKid;
    private PrivateKey activePrivateKey;
    private PublicKey activePublicKey;
    private final Map<String, PublicKey> publicKeys = new LinkedHashMap<>();

    public QrSigningKeyRegistryImpl() {
    }

    /**
     * Test/constructor injection path. Production uses {@link #init()}.
     */
    public QrSigningKeyRegistryImpl(String activeKid, PrivateKey privateKey, PublicKey publicKey,
                                    Map<String, PublicKey> oldKeys) {
        this.activeKid = activeKid;
        this.activePrivateKey = privateKey;
        this.activePublicKey = publicKey;
        if (publicKey != null) {
            this.publicKeys.put(activeKid, publicKey);
        }
        if (oldKeys != null) {
            this.publicKeys.putAll(oldKeys);
        }
    }

    @PostConstruct
    void init() {
        String kid = EnvConfig.getKey("QR_SIGNING_KID", "qr-dev-01");
        String privateB64 = EnvConfig.getKey("QR_SIGNING_PRIVATE_KEY_B64", "");
        String publicB64 = EnvConfig.getKey("QR_SIGNING_PUBLIC_KEY_B64", "");
        String oldKeys = EnvConfig.getKey("QR_SIGNING_PUBLIC_KEYS", "");

        try {
            if (!privateB64.isBlank()) {
                this.activePrivateKey = parsePrivateKey(privateB64);
            }
            if (!publicB64.isBlank()) {
                this.activePublicKey = parsePublicKey(publicB64);
                this.publicKeys.put(kid, this.activePublicKey);
            }
            this.activeKid = kid;

            if (!oldKeys.isBlank()) {
                for (String entry : oldKeys.split(",")) {
                    String[] parts = entry.split(":", 2);
                    if (parts.length == 2 && !parts[0].isBlank() && !parts[1].isBlank()) {
                        publicKeys.put(parts[0].trim(), parsePublicKey(parts[1].trim()));
                    }
                }
            }

            if (activePrivateKey == null) {
                log.warn("QR signing is disabled: QR_SIGNING_PRIVATE_KEY_B64 is not configured. " +
                        "Printing QR labels will fail until a key is configured.");
            } else if (activePublicKey == null) {
                log.warn("QR_SIGNING_PUBLIC_KEY_B64 is not configured; /public/qr/keys cannot expose " +
                        "the active key. Set it to the SPKI DER base64 of the same keypair.");
            }
        } catch (Exception e) {
            log.error("Cannot load QR signing keys; QR signing will be unavailable", e);
            this.activePrivateKey = null;
            this.activePublicKey = null;
            this.publicKeys.clear();
        }
    }

    @Override
    public SigningKey activeKey() {
        if (activePrivateKey == null || activePublicKey == null || activeKid == null) {
            throw new IllegalStateException(
                    "QR signing key is not configured. Set QR_SIGNING_KID, QR_SIGNING_PRIVATE_KEY_B64 " +
                            "(PKCS#8 DER base64) and QR_SIGNING_PUBLIC_KEY_B64 (SPKI DER base64).");
        }
        return new SigningKey(activeKid, activePrivateKey, activePublicKey);
    }

    @Override
    public Optional<PublicKey> findPublicKey(String kid) {
        if (kid == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(publicKeys.get(kid));
    }

    @Override
    public List<PublicKeyInfo> publicKeys() {
        List<PublicKeyInfo> result = new ArrayList<>();
        publicKeys.forEach((kid, key) -> result.add(new PublicKeyInfo(
                kid,
                QrTokenCodec.ALGORITHM,
                rawPublicKeyBase64Url(key),
                kid.equals(activeKid) ? "ACTIVE" : "RETIRED"
        )));
        return result;
    }

    @Override
    public String activeKid() {
        return activeKid;
    }

    private PrivateKey parsePrivateKey(String value) throws Exception {
        byte[] der = Base64.getDecoder().decode(value.trim());
        return KeyFactory.getInstance("Ed25519")
                .generatePrivate(new PKCS8EncodedKeySpec(der));
    }

    private PublicKey parsePublicKey(String value) throws Exception {
        byte[] der = Base64.getDecoder().decode(value.trim());
        return KeyFactory.getInstance("Ed25519")
                .generatePublic(new X509EncodedKeySpec(der));
    }

    /**
     * Ed25519 SubjectPublicKeyInfo is a fixed 12-byte header followed by the 32-byte key.
     * The app/JWKS format uses the raw 32-byte public key (base64url).
     */
    private String rawPublicKeyBase64Url(PublicKey key) {
        byte[] encoded = key.getEncoded();
        byte[] raw;
        if (encoded != null && encoded.length > 32) {
            raw = new byte[32];
            System.arraycopy(encoded, encoded.length - 32, raw, 0, 32);
        } else {
            raw = encoded;
        }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
    }
}
